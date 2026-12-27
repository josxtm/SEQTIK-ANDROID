#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
(cd out/r2; zip -q ui.zip assets/catalog.json)
cp="out/r2/classes:$DEPS/*:$ROBO_SDK/android-all-16-robolectric-13921718.jar"
javac --release 21 -cp "$cp" -d out/r2/tests PilotTest.java
java --add-opens=java.base/java.io=ALL-UNNAMED -XX:TieredStopAtLevel=1 -Drobolectric.offline=true -Drobolectric.usePreinstrumentedJars=false -Drobolectric.dependency.dir="$ROBO_SDK" -cp "out/r2/tests:$cp" org.junit.runner.JUnitCore org.mwave.seqtik.nativeprobe.PilotTest
