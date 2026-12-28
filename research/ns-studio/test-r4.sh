#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p evidence/gui-r4 out/tests-r4
(cd out; zip -q ui.zip assets/catalog.json)
cp="out/classes:out/stdlib.jar:$DEPS/*:$ROBO_SDK/android-all-16-robolectric-13921718.jar"
javac --release 21 -cp "$cp" -d out/tests-r4 TestStudioR4.java TestViewportTouchR3.java TestTransportR3.java TestRollR4.java TestMixerR4.java TestHelpR4.java
java --add-opens=java.base/java.io=ALL-UNNAMED -XX:TieredStopAtLevel=1 -Drobolectric.offline=true -Drobolectric.usePreinstrumentedJars=false -Drobolectric.dependency.dir="$ROBO_SDK" -cp "out/tests-r4:$cp" org.junit.runner.JUnitCore org.mwave.seqtik.soundlab.TestStudioR4 org.mwave.seqtik.soundlab.TestViewportTouchR3 org.mwave.seqtik.soundlab.TestTransportR3 org.mwave.seqtik.soundlab.TestRollR4 org.mwave.seqtik.soundlab.TestMixerR4 org.mwave.seqtik.soundlab.TestHelpR4
