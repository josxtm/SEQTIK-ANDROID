#!/bin/bash
set -eu
export PATH="$SDK/build-tools/35.0.0:$PATH"
jar=$SDK/platforms/android-36/android.jar
mkdir -p out/{classes,dex}
case "${MANIFEST:-packaging/AndroidManifest.r7.xml}" in packaging/AndroidManifest.r7.xml|packaging/AndroidManifest.r7-update.xml) ;; *) echo "Manifest not admitted"; exit 1;; esac
base=SEQTIK-STUDIO-GUI-R6-arm64.apk
echo "0003914530fbb0069d63e0f5a662268a70cbd914ba57662dd46e5b712cd353e1  $base"|sha256sum -c -
apksigner verify "$base"
echo "e8d5f66b839d545a3a3b46f0f444366659cd95a81de627bdaabe84f618b0646a  SEQTIK-STUDIO-GUI-R1-arm64.apk"|sha256sum -c -
echo "9cd6105ae58ec5fa89cdbaf5b73035824feab5756adae36701e2574a6dc49e9c  SEQTIK-STUDIO-GUI-R2-arm64.apk"|sha256sum -c -
unzip -oq "$base" 'lib/*' 'assets/*' -d out
# GUI-only R7: preserve the exact previously audited native library.
cp out/lib/arm64-v8a/libns.so out/libns.so
echo "09dbf845e6fb1992d6916d14c78383d036479c5350d38998dbde9aebf6fac469  out/libns.so"|sha256sum -c -
if [[ ${1:-} != --package-tested ]]; then
if [[ ! -f ../sqst-ns-pilot/out/source/build/gen/felucca_tables.h ]]; then (cd ../sqst-ns-pilot && bash generate.sh); fi
if [[ ! -s out/Factory.java || defaults.c -nt out/Factory.java ]]; then bash defaults.sh; fi
cp KOTLIN-LICENSE out/assets/
sed '/private NativeSynth()/a\    public static native int mixPart(int part,int volume,int pan,boolean mute);\n    public static native int partPeak(int part);\n    public static native int liveControl(int part,int param,int value);\n    public static native int control(int part,int slot,int value);\n    public static native int voices();\n    public static native String parameter(int part,int index);' ../sqst-ns-001/src/NativeSynth.java >out/NativeSynth.java
if [[ ! -f out/classes/org/mwave/seqtik/soundlab/Score.class || -n $(find music -newer out/classes/org/mwave/seqtik/soundlab/Score.class) ]];then bash music.sh; fi
echo "package org.mwave.seqtik.soundlab; class Pin {static final String DSP=\"$(sha256sum out/libns.so|cut -d' ' -f1)\";static final String R1=\"$(unzip -p SEQTIK-STUDIO-GUI-R1-arm64.apk lib/arm64-v8a/libns.so|sha256sum|cut -d' ' -f1)\";static final String PCM=\"$(sha256sum src/Sampler.java|cut -d' ' -f1)\";}" >out/Pin.java
javac --release 17 -cp "$jar:out/classes:out/stdlib.jar" -d out/classes src/*.java out/{NativeSynth,Pin,Factory}.java
if [[ ${1:-} == --classes ]];then exit;fi
else
  sha256sum -c out/tested-classes.sha256
fi
d8 --min-api 31 --release --lib "$jar" --output out/dex out/stdlib.jar $(find out/classes -name '*.class'|sort)
python3 verify-icon-r5.py
aapt2 compile --dir res -o out/theme.zip
aapt2 link -I "$jar" --manifest "${MANIFEST:-packaging/AndroidManifest.r7.xml}" -A out/assets -o out/base.apk out/theme.zip
(cd out; zip -q base.apk lib/arm64-v8a/libns.so; cd dex; zip -q ../base.apk classes.dex)
zipalign -f -P 16 4 out/base.apk out/aligned.apk
apk=SEQTIK-STUDIO-GUI-R7-arm64.apk
apksigner sign --ks "$KEYSTORE" --ks-pass env:STOREPASS --v4-signing-enabled false --out out/signed.apk out/aligned.apk
apksigner verify --verbose --print-certs out/signed.apk >out/signature.log
cat out/signature.log
expected=38bd9de6dc56b6be4f3280f090f18256c99b743aa3fe61e8a101e835099a6e88
if [[ "${MANIFEST:-packaging/AndroidManifest.r7.xml}" != packaging/AndroidManifest.r7.xml ]];then
    grep -Fx "Signer #1 certificate SHA-256 digest: $expected" out/signature.log >/dev/null ||
        { echo "R6 certificate mismatch; refuse in-place update"; exit 1; }
fi
zipalign -c -P 16 4 out/signed.apk
mv out/signed.apk "$apk"
sha256sum "$apk" > "$apk.sha256"
