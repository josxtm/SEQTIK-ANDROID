#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p evidence/gui-r6 out/tests-r6
(cd out; zip -q ui.zip assets/catalog.json)
python3 regression-r6.py
cp="out/classes:out/stdlib.jar:$DEPS/*:$ROBO_SDK/android-all-16-robolectric-13921718.jar"
javac --release 21 -cp "$cp" -d out/tests-r6 out/regression-r6/*.java Test*R6.java
tests=(TestStudioR4 TestViewportTouchR3 TestTransportR3 TestRollR4 TestMixerR4 TestHelpR4 TestFullscreenR5 TestDisplayR5 TestSelectionR5 TestMenusR5 TestSelectionMenuR5)
for f in Test*R6.java;do tests+=("${f%.java}");done
if [ "$#" -gt 0 ];then tests=("$@");fi
java --add-opens=java.base/java.io=ALL-UNNAMED -XX:TieredStopAtLevel=1 -Drobolectric.offline=true -Drobolectric.usePreinstrumentedJars=false -Drobolectric.dependency.dir="$ROBO_SDK" -cp "out/tests-r6:$cp" org.junit.runner.JUnitCore "${tests[@]/#/org.mwave.seqtik.soundlab.}"
