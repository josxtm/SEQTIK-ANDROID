#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
if [[ ${1:-} != --classes ]]; then echo "SQST-017B · sin empaquetado hasta R8" >&2; exit 1; fi
export PATH="$SDK/build-tools/35.0.0:$PATH"
jar=$SDK/platforms/android-36/android.jar
if [[ ${1:-} != --package ]]; then
base=SEQTIK-SOUND-LAB-R1-arm64.apk
echo "d8ce75886e086b69696837462edbc0a5ce3bacb5039cb8b01e1c10d2c2c306b0  $base" | sha256sum -c -
apksigner verify "$base"
lib=lib/arm64-v8a/liblab.so
mkdir -p out/lib/arm64-v8a
prev=SEQTIK-SOUND-LAB-R5-arm64.apk
echo "6a9e222dd1b40138a3d6ada29325b4e3b3f421d25a1ed7ed1eecde846a8ba1ad  $prev" | sha256sum -c -
unzip -p "$prev" lib/arm64-v8a/libtimed.so >out/lib/arm64-v8a/libtimed.so
readelf -W -hdl --dyn-syms out/lib/arm64-v8a/libtimed.so >out/timed.txt
echo "package org.mwave.seqtik.soundlab; final class TimedPin { static final String LIB=\"$(sha256sum out/lib/arm64-v8a/libtimed.so|cut -d' ' -f1)\"; }" >out/TimedPin.java
unzip -p "$base" "$lib" >"out/$lib"
readelf -W -hdl --dyn-syms "out/$lib" >out/elf.txt
echo "package org.mwave.seqtik.soundlab; final class Pin { static final String LIB=\"$(sha256sum "out/$lib"|cut -d' ' -f1)\"; }" >out/Pin.java
rm -rf out/classes out/dex out/assets
mkdir -p out/{classes,dex,assets}
unzip -p "$base" assets/FM1-LICENSE >out/assets/FM1-LICENSE
# Keep the original DJOS contract and previous builds immutable.
cp ../sqst-013b-djos/src/SoundContract.java out/SoundContract.java
patch --fuzz=0 out/SoundContract.java <r4-storage.patch
bash music.sh
cp KOTLIN-LICENSE discovery/felucca-1.8.4.json out/assets/
java -m jdk.compiler/com.sun.tools.javac.Main -source 17 -target 17 -encoding UTF-8 -cp "$jar:out/classes:out/stdlib.jar" -d out/classes \
 ../sqst-013b-djos/src/CommitIndex.java out/SoundContract.java src/*.java out/Pin.java out/TimedPin.java out/DiscoveryPin.java out/RoutePin.java out/CodePin.java
if [[ ${1:-} == --classes ]]; then exit 0; fi
fi
d8 --release --min-api 31 --lib "$jar" --output out/dex out/stdlib.jar $(find out/classes -name '*.class'|sort)
aapt2 compile --dir res -o out/res.zip
aapt2 link -I "$jar" --manifest AndroidManifest.xml -A out/assets -o out/base.apk out/res.zip
(cd out; zip -q base.apk lib/arm64-v8a/{liblab,libtimed,librouted,libdiscovery}.so; cd dex; zip -q ../base.apk classes.dex)
zipalign -f -P 16 4 out/base.apk out/aligned.apk
apk=SEQTIK-STUDIO-R7-arm64.apk
apksigner sign --ks "$KEYSTORE" --ks-pass env:STOREPASS --v4-signing-enabled false --out "$apk" out/aligned.apk
apksigner verify --verbose --print-certs "$apk"
aapt dump badging "$apk"
sha256sum "$apk" > "$apk.sha256"
