#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
lib=${LIB:-$(mktemp -d)}
if [[ -z ${LIB:-} ]]; then (cd "$lib"; bash "$OLDPWD/deps.sh"); fi
cp=$(printf '%s:' "$lib"/*.jar)
out=$(mktemp -d)
src=../../tik-core/src
java -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -classpath "$cp" "$src/main" "$src/test" ./*.kt -d "$out"
tests=$(find "$src/test/kotlin" -name '*Test.kt' -printf '%P\n' | sed 's/\.kt$//;s|/|.|g')
java -cp "$out:$cp" org.junit.runner.JUnitCore $tests BridgeTest
