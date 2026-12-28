#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p evidence/gui-r7 out/tests-r7
(cd out; zip -q ui.zip assets/catalog.json)
python3 regression-r7.py
cp="out/classes:out/stdlib.jar:$DEPS/*:$ROBO_SDK/android-all-16-robolectric-13921718.jar"
javac --release 21 -cp "$cp" -d out/tests-r7 out/regression-r7/*.java TestG49Reproduction.java Test*R7.java
tests=(TestAdaptiveR6 TestMenusR6 TestMixerR6 TestToolbarR6 TestG49Reproduction)
for f in Test*R7.java;do tests+=("${f%.java}");done
if [ "$#" -gt 0 ];then tests=("$@");fi
java --add-opens=java.base/java.io=ALL-UNNAMED -XX:TieredStopAtLevel=1 -Drobolectric.offline=true -Drobolectric.usePreinstrumentedJars=false -Drobolectric.dependency.dir="$ROBO_SDK" -cp "out/tests-r7:$cp" org.junit.runner.JUnitCore "${tests[@]/#/org.mwave.seqtik.soundlab.}"
