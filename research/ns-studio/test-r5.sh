#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p evidence/gui-r5 out/tests-r5
(cd out; zip -q ui.zip assets/catalog.json)
python3 regression-r5.py
cp="out/classes:out/stdlib.jar:$DEPS/*:$ROBO_SDK/android-all-16-robolectric-13921718.jar"
javac --release 21 -cp "$cp" -d out/tests-r5 out/regression-r5/*.java TestFullscreenR5.java TestDisplayR5.java TestSelectionR5.java TestMenusR5.java TestSelectionMenuR5.java
tests=(TestStudioR4 TestViewportTouchR3 TestTransportR3 TestRollR4 TestMixerR4 TestHelpR4 TestFullscreenR5 TestDisplayR5 TestSelectionR5 TestMenusR5 TestSelectionMenuR5)
if [ "$#" -gt 0 ];then tests=("$@");fi
java --add-opens=java.base/java.io=ALL-UNNAMED -XX:TieredStopAtLevel=1 -Drobolectric.offline=true -Drobolectric.usePreinstrumentedJars=false -Drobolectric.dependency.dir="$ROBO_SDK" -cp "out/tests-r5:$cp" org.junit.runner.JUnitCore "${tests[@]/#/org.mwave.seqtik.soundlab.}"
