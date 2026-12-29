#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
out=build
mkdir -p "$out"
rm -rf build/classes build/dex build/test
mkdir build/{classes,dex,test}
java -m jdk.compiler/com.sun.tools.javac.Main -d build/test core/*.java android/MidiEngine.java test/*.java test/fakes/*.java
java -ea -cp build/test studio.l6.Bench
java -ea -cp build/test studio.l6.EngineBench
java -ea -cp build/test studio.l6.StudioBench
java -ea -cp build/test studio.l6.ReconnectBench
java -ea -cp build/test studio.l6.BankBench
java -ea -cp build/test studio.l6.RevisionBench
java -ea -cp build/test studio.l6.RefineBench
java -ea -cp build/test studio.l6.PadBench
if [[ ${1:-} == test ]]; then exit; fi
bt=${BT:-${ANDROID_HOME}/build-tools/35.0.0}
api=${API:-${ANDROID_HOME}/platforms/android-35/android.jar}
java -m jdk.compiler/com.sun.tools.javac.Main -source 8 -target 8 -Xlint:-options -bootclasspath "$api:$bt/core-lambda-stubs.jar" -d build/classes core/*.java android/*.java
"$bt/d8" --min-api 23 --lib "$api" --output build/dex build/classes/studio/l6/*.class
"$bt/aapt" package -f -M AndroidManifest.xml -I "$api" -A assets -S res -F build/raw.apk
(cd build/dex && zip -q ../raw.apk classes.dex)
"$bt/zipalign" -f 4 build/raw.apk build/aligned.apk
key=build/debug.p12
if [[ ! -f $key ]]; then
    keytool -genkeypair -keystore "$key" -storepass android -alias debug -dname "CN=L6 Studio Debug" -keyalg RSA -validity 3650
fi
apk=build/L6-STUDIO-R08.1.apk
"$bt/apksigner" sign --ks "$key" --ks-pass pass:android --out "$apk" build/aligned.apk
"$bt/apksigner" verify --verbose "$apk"
"$bt/aapt" dump permissions "$apk"
sha256sum "$apk"
