#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
export PATH="$SDK/android-15:$PATH"
jar=$SDK/android-35/android.jar
bash native.sh
rm -rf out/classes out/dex out/assets
mkdir -p out/{classes,dex,assets}
cp out/native/LICENSE out/assets/FM1-LICENSE
java -m jdk.compiler/com.sun.tools.javac.Main -source 17 -target 17 -encoding UTF-8 -cp "$jar" -d out/classes \
 ../sqst-013b-djos/src/*.java src/*.java out/Pin.java
d8 --release --min-api 31 --lib "$jar" --output out/dex $(find out/classes -name '*.class'|sort)
aapt2 compile --dir res -o out/res.zip
aapt2 link -I "$jar" --manifest AndroidManifest.xml -A out/assets -o out/base.apk out/res.zip
(cd out; zip -q base.apk lib/arm64-v8a/liblab.so; cd dex; zip -q ../base.apk classes.dex)
zipalign -f -p 4 out/base.apk out/aligned.apk
apk=SEQTIK-SOUND-LAB-R1-arm64.apk
apksigner sign --ks "$KEYSTORE" --ks-pass env:STOREPASS --v4-signing-enabled false --out "$apk" out/aligned.apk
apksigner verify --verbose --print-certs "$apk"
aapt dump badging "$apk"
sha256sum "$apk" > "$apk.sha256"
