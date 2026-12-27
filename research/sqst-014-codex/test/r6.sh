#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
# Run Gradle -p test deps first. Set ROBO_SDK to local android-all directory.
for f in test/out/deps/*.aar; do if [[ ! -s "${f%.aar}.jar" ]];then unzip -p "$f" classes.jar >"${f%.aar}.jar";fi; done
cp="out/classes:test/out/deps/*:$ROBO_SDK/android-all-16-robolectric-13921718.jar"
javac --release 21 -cp "$cp" -d out/tests test/{R4Test,R6Test,ScreenTest,BatchTest}.java
java --add-opens=java.base/java.io=ALL-UNNAMED -XX:TieredStopAtLevel=1 -Drobolectric.offline=true -Drobolectric.usePreinstrumentedJars=false -Drobolectric.dependency.dir="$ROBO_SDK" -cp "out/tests:$cp" org.junit.runner.JUnitCore org.mwave.seqtik.soundlab.BatchTest org.mwave.seqtik.soundlab.R6Test org.mwave.seqtik.soundlab.ScreenTest
