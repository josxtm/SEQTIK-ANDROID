#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
jars=$(printf '%s:' "$PWD"/robo/deps/*.jar); mkdir -p tests/android-classes
cp="$PWD/tests/android-classes:$PWD/out/classes:$PWD/out/stdlib.jar:${jars}$PWD/robo/sdk/android-all-16-robolectric-13921718.jar"
java -m jdk.compiler/com.sun.tools.javac.Main -cp "$cp" -d tests/android-classes base/research/sqst-100-f01c/tests/TestProjectManagerAndroidR12.java base/research/sqst-100-f02a/tests/TestCompositionAndroidR13.java base/research/sqst-100-f01c-hotfix/tests/TestRepeatRecoveryR121.java tests/TestRhythmAndroid.java tests/TestArrangerAndroid.java tests/TestArrangerStoreAndroid.java tests/TestProductionAndroid.java tests/TestConnectAndroid.java tests/TestUniverseAndroid.java base/research/sqst-100-f00e/tests/TestProjectAndroidR10.java tests/TestSymbolicSaf.java base/research/sqst-100-f01b/tests/TestCoreAndroidR11.java
gcc -shared -fPIC -o tests/deny-link.so base/research/sqst-100-f00d/tests/deny-link.c -ldl
LD_PRELOAD="$PWD/tests/deny-link.so" java --add-opens=java.base/java.io=ALL-UNNAMED -XX:TieredStopAtLevel=1 -Drobolectric.offline=true -Drobolectric.usePreinstrumentedJars=false -Drobolectric.dependency.dir="$PWD/robo/sdk" -cp "$cp" org.junit.runner.JUnitCore "$@"
