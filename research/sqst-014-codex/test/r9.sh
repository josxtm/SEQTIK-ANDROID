#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
# Run Gradle -p test deps first. Set ROBO_SDK to local android-all directory.
for f in test/out/deps/*.aar; do if [[ ! -s "${f%.aar}.jar" ]];then unzip -p "$f" classes.jar >"${f%.aar}.jar";fi; done
cp="${CLASSES:-out/classes}:out/stdlib.jar:test/out/deps/*:$ROBO_SDK/android-all-16-robolectric-13921718.jar"
javac --release 21 -cp "out/classes:$cp" -d out/tests discovery/DiscoveryTest.java test/{R4Test,R6Test,ScreenTest,BatchTest,R9Test}.java
java -Dr8=${R8:-false} --add-opens=java.base/java.io=ALL-UNNAMED -XX:TieredStopAtLevel=1 -Drobolectric.offline=true -Drobolectric.usePreinstrumentedJars=false -Drobolectric.dependency.dir="$ROBO_SDK" -cp "out/tests:$cp" org.junit.runner.JUnitCore org.mwave.seqtik.soundlab.R9Test
