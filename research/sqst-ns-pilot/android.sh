#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
export PATH="$SDK/build-tools/35.0.0:$PATH"
jar="$SDK/platforms/android-36/android.jar"
mkdir -p out/{classes,dex,lib/arm64-v8a,assets/licenses}
cp out/libns.so out/lib/arm64-v8a/
cp out/catalog.json out/assets/catalog.json
cp out/source/{LICENSE,LICENSING.md,LICENSES/*.txt,firmware/bsp/NOTICE} out/assets/licenses/
cp out/source/firmware/engines/LICENSE out/assets/licenses/engines-MIT.txt
cp out/source/firmware/bsp/LICENSING.md out/assets/licenses/bsp.md
sed -e 's/public final class NativeSynth/final class NativeSynth/' -e '/private NativeSynth()/a\    static native int voices();\n    static native String parameter(int part,int index);' -e 's/Source-only: no static loader or runtime admission. One render thread./NS-004. Library loaded on the admitted owner thread./' ../sqst-ns-001/src/NativeSynth.java >out/NativeSynth.java
javac --release 17 -cp "$jar" -d out/classes java/*.java out/NativeSynth.java
javap -private -classpath out/classes -s org.mwave.seqtik.nativeprobe.NativeSynth >out/jni.txt
if [[ ${1:-} == --classes ]];then exit;fi
d8 --min-api 31 --release --lib "$jar" --output out/dex $(find out/classes -name '*.class'|sort)
aapt2 link -I "$jar" --manifest AndroidManifest.xml -A out/assets -o out/base.apk
(cd out; zip -q base.apk lib/arm64-v8a/libns.so; cd dex; zip -q ../base.apk classes.dex)
zipalign -f -P 16 4 out/base.apk out/aligned.apk
apk=SEQTIK-NATIVE-SYNTH-PILOT-R1-arm64.apk
apksigner sign --ks "$KEYSTORE" --ks-pass env:STOREPASS --v4-signing-enabled false --out "$apk" out/aligned.apk
apksigner verify --verbose --print-certs "$apk"
zipalign -c -P 16 4 "$apk"
sha256sum "$apk" > "$apk.sha256"
