#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
(cd out; zip -q ui.zip assets/catalog.json)
cp="out/classes:out/stdlib.jar:$DEPS/*:$ROBO_SDK/android-all-16-robolectric-13921718.jar"
javac --release 21 -cp "$cp" -d out/tests TestStudio.java
java --add-opens=java.base/java.io=ALL-UNNAMED -XX:TieredStopAtLevel=1 -Drobolectric.offline=true -Drobolectric.usePreinstrumentedJars=false -Drobolectric.dependency.dir="$ROBO_SDK" -cp "out/tests:$cp" org.junit.runner.JUnitCore org.mwave.seqtik.soundlab.TestStudio
