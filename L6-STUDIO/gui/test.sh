#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
bt=${BT:-${ANDROID_HOME}/build-tools/35.0.0}
api=${API:-${ANDROID_HOME}/platforms/android-35/android.jar}
mkdir -p build/gui/{classes,dex}
java -m jdk.compiler/com.sun.tools.javac.Main -source 8 -target 8 -Xlint:-options -bootclasspath "$api:$bt/core-lambda-stubs.jar" -cp build/classes -d build/gui/classes gui/*.java
"$bt/d8" --min-api 23 --lib "$api" --classpath build/classes --output build/gui/dex build/gui/classes/studio/l6/*.class
"$bt/aapt" package -f -M gui/AndroidManifest.xml -I "$api" -F build/gui/raw.apk
(cd build/gui/dex && zip -q ../raw.apk classes.dex)
if [[ ${1:-} == compile ]]; then exit; fi
: "${L6_KEYSTORE:?Recovered production signer required for local instrumentation}"
: "${L6_PASSWORD_FILE:?Private password file required}"
"$bt/apksigner" sign --ks "$L6_KEYSTORE" --ks-key-alias l6-studio-release --ks-pass "file:$L6_PASSWORD_FILE" --out build/gui/test.apk build/gui/raw.apk
adb install -r build/L6-STUDIO-1.0.0.apk
adb install -r build/gui/test.apk
adb shell am instrument -w org.mwave.l6studio.check/studio.l6.GuiBench | tee build/gui/result
grep -q 'result=PASS' build/gui/result
