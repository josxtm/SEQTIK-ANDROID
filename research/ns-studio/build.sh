#!/bin/bash
set -eu
export PATH="$SDK/build-tools/35.0.0:$PATH"
jar=$SDK/platforms/android-36/android.jar
mkdir -p out/{classes,dex}
base=../sqst-ns-pilot/SEQTIK-NATIVE-SYNTH-PILOT-R2-arm64.apk
echo "5b9cd4e1e20254db95c55fce68443d010c15ac3357157073d03db22ea7e37031  $base"|sha256sum -c -
apksigner verify "$base"
unzip -oq "$base" 'lib/*' 'assets/*' -d out
if [[ ! -f out/libns.so || controls.c -nt out/libns.so ]]; then bash native-gui.sh; fi
cp out/libns.so out/lib/arm64-v8a/
if [[ ! -s out/Factory.java || defaults.c -nt out/Factory.java || out/libns.so -nt out/Factory.java ]]; then bash defaults.sh; fi
cp KOTLIN-LICENSE out/assets/
sed '/private NativeSynth()/a\    public static native int control(int part,int slot,int value);\n    public static native int voices();\n    public static native String parameter(int part,int index);' ../sqst-ns-001/src/NativeSynth.java >out/NativeSynth.java
if [[ ! -f out/classes/org/mwave/seqtik/soundlab/Score.class || -n $(find music -newer out/classes/org/mwave/seqtik/soundlab/Score.class) ]];then bash music.sh; fi
echo "package org.mwave.seqtik.soundlab; class Pin {static final String DSP=\"$(sha256sum out/libns.so|cut -d' ' -f1)\";static final String PCM=\"$(sha256sum src/Sampler.java|cut -d' ' -f1)\";}" >out/Pin.java
javac --release 17 -cp "$jar:out/classes:out/stdlib.jar" -d out/classes src/*.java out/{NativeSynth,Pin,Factory}.java
if [[ ${1:-} == --classes ]];then exit;fi
d8 --min-api 31 --release --lib "$jar" --output out/dex out/stdlib.jar $(find out/classes -name '*.class'|sort)
aapt2 link -I "$jar" --manifest AndroidManifest.xml -A out/assets -o out/base.apk
(cd out; zip -q base.apk lib/arm64-v8a/libns.so; cd dex; zip -q ../base.apk classes.dex)
zipalign -f -P 16 4 out/base.apk out/aligned.apk
apk=SEQTIK-STUDIO-GUI-R1-arm64.apk
apksigner sign --ks "$KEYSTORE" --ks-pass env:STOREPASS --v4-signing-enabled false --out "$apk" out/aligned.apk
apksigner verify --verbose --print-certs "$apk"
zipalign -c -P 16 4 "$apk"
sha256sum "$apk" > "$apk.sha256"
