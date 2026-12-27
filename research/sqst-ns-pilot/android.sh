#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
export PATH="$SDK/build-tools/35.0.0:$PATH"
jar="$SDK/platforms/android-36/android.jar"
mkdir -p out/r2/{classes,dex}
# Carry the signed pilot's native library, catalog and notices across unchanged.
base=SEQTIK-NATIVE-SYNTH-PILOT-R1-arm64.apk
sha256sum -c "$base.sha256"
apksigner verify "$base"
unzip -oq "$base" 'lib/*' 'assets/*' -d out/r2
sed -e 's/public final class NativeSynth/final class NativeSynth/' -e '/private NativeSynth()/a\    static native int voices();\n    static native String parameter(int part,int index);' -e 's/Source-only: no static loader or runtime admission. One render thread./NS-004. Library loaded on the admitted owner thread./' ../sqst-ns-001/src/NativeSynth.java >out/r2/NativeSynth.java
javac --release 17 -cp "$jar" -d out/r2/classes java/*.java out/r2/NativeSynth.java
javap -private -classpath out/r2/classes -s org.mwave.seqtik.nativeprobe.NativeSynth >out/r2/jni.txt
if [[ ${1:-} == --classes ]];then exit;fi
d8 --min-api 31 --release --lib "$jar" --output out/r2/dex $(find out/r2/classes -name '*.class'|sort)
aapt2 link -I "$jar" --manifest AndroidManifest.xml -A out/r2/assets -o out/r2/base.apk
(cd out/r2; zip -q base.apk lib/arm64-v8a/libns.so; cd dex; zip -q ../base.apk classes.dex)
zipalign -f -P 16 4 out/r2/base.apk out/r2/aligned.apk
apk=SEQTIK-NATIVE-SYNTH-PILOT-R2-arm64.apk
apksigner sign --ks "$KEYSTORE" --ks-pass env:STOREPASS --v4-signing-enabled false --out "$apk" out/r2/aligned.apk
apksigner verify --verbose --print-certs "$apk"
zipalign -c -P 16 4 "$apk"
sha256sum "$apk" > "$apk.sha256"
