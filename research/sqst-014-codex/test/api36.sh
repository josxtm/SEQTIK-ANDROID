#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
# Run Gradle -p test deps first. Set ROBO_SDK to local android-all directory.
: "${FWSC:?Ruta local del FWSC original para verificar bytes sin arrancar el motor}"
for f in test/out/deps/*.aar; do unzip -p "$f" classes.jar >"${f%.aar}.jar"; done
cp="out/classes:test/out/deps/*:$ROBO_SDK/android-all-16-robolectric-13921718.jar"
javac --release 21 -cp "$cp" -d out/tests test/Api36Test.java
java -Drobolectric.offline=true -Drobolectric.usePreinstrumentedJars=false -Drobolectric.dependency.dir="$ROBO_SDK" -cp "out/tests:$cp" org.junit.runner.JUnitCore org.mwave.seqtik.soundlab.Api36Test
