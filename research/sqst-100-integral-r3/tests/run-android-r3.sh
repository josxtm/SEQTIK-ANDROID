#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
jars=$(printf '%s:' "$PWD"/robo/deps/*.jar); mkdir -p tests/android-classes
cp="$PWD/tests/android-classes:$PWD/out/final-classes:$PWD/tools/stdlib.jar:${jars}$PWD/robo/sdk/android-all-16-robolectric-13921718.jar"
java -m jdk.compiler/com.sun.tools.javac.Main -cp "$cp" -d tests/android-classes \
 base/research/sqst-100-f00d/tests/TestBackupAndroidR9.java \
 base/research/sqst-100-f01c/tests/TestProjectManagerAndroidR12.java \
 base/research/sqst-100-f02a/tests/TestCompositionAndroidR13.java \
 base/research/sqst-100-integral-r2/tests/{TestOfflineR2Android,TestConnectR2Android,TestClipR2Android}.java tests/TestR3Android.java
gcc -shared -fPIC -o tests/deny-link.so base/research/sqst-100-f00d/tests/deny-link.c -ldl
LD_PRELOAD="$PWD/tests/deny-link.so" java --add-opens=java.base/java.io=ALL-UNNAMED -XX:TieredStopAtLevel=1 -Drobolectric.offline=true -Drobolectric.usePreinstrumentedJars=false -Drobolectric.dependency.dir="$PWD/robo/sdk" -cp "$cp" org.junit.runner.JUnitCore "$@"
