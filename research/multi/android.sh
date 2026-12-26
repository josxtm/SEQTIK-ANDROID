#!/usr/bin/env bash
# Run in a clean checkout with an existing Android SDK and JDK 21.
set -euo pipefail
cd "$(dirname "$0")/../.."
: "${ANDROID_HOME:?SDK 35 required}" "${JAVA_HOME:?JDK 21 required}"
"$JAVA_HOME/bin/javac" -version
tools="$ANDROID_HOME/build-tools/35.0.0"
test -f "$ANDROID_HOME/platforms/android-35/android.jar"
bash gradlew --console=plain --max-workers=2 "$@" :app:assembleDebug
apk=app/build/outputs/apk/debug/app-debug.apk
"$tools/apksigner" verify --verbose "$apk"
sha256sum "$apk"
bash gradlew --console=plain --max-workers=2 "$@" :probe-core:test :tik-core:test :router-core:test :app:lintDebug :app:assembleDebugAndroidTest
