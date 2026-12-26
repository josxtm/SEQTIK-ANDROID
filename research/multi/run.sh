#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
lib=${LIB:-$(mktemp -d)}
if [[ -z ${LIB:-} ]]; then (cd "$lib"; bash "$OLDPWD/../sqst/deps.sh"); fi
cp=$(printf '%s:' "$lib"/*.jar)
out=$(mktemp -d)
src=../../tik-core/src
java -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -jvm-target 21 -no-stdlib -no-reflect -classpath "$cp" "$src/main" "$src/test" ../sqst/*.kt ./*.kt -d "$out"
tests=$(find "$src/test/kotlin" -name '*Test.kt' -printf '%P\n' | sed 's/\.kt$//;s|/|.|g')
export TS02=$(mktemp)
git show b65a6e702845014ca455ca89df6a1b015e0be561:track-studio/evidence/track-studio.html | python3 -c 'import sys,re;sys.stdout.write(re.search(r" id=\"snapshot\"[^>]*>(.*?)</script>",sys.stdin.read()).group(1))' > "$TS02"
trap 'rm -f "$TS02"' EXIT
cd ../sqst
java -cp "$out:$cp" org.junit.runner.JUnitCore $tests BridgeTest MultiTest
