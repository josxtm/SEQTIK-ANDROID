#!/bin/sh
set -eu
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
# Host JVM compiler module, not Android compile; no firmware or audio.
java -m jdk.compiler/com.sun.tools.javac.Main -source 17 -target 17 -d "$out" src/SoundContract.java src/CommitIndex.java src/test/ContractTest.java
java -cp "$out" org.mwave.seqtik.soundlab.ContractTest
