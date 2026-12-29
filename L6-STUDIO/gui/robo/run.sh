#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
: "${ROBO_DIR:?Robolectric deps/, sdkjars/ and classes/ parent}"
: "${API:?android.jar}"
R=$(realpath "$ROBO_DIR")
CP=$(find "$R/deps" -name '*.jar' | sort | paste -sd:)
mkdir -p "$R/classes"
java -m jdk.compiler/com.sun.tools.javac.Main -cp "$CP:$API:build/classes:build/gui/classes" -d "$R/classes" gui/robo/R08Test.java
java -Xmx2g -Drobolectric.offline=true -Drobolectric.dependency.dir="$R/sdkjars" -Dr08.shots="${L6_GUI_SHOTS:-$PWD/docs/v1.0.0/captures}" -cp "$R/classes:build/classes:build/gui/classes:$CP:$API" org.junit.runner.JUnitCore studio.l6.R08Test
