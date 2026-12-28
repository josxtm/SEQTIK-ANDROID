#!/bin/bash
set -eu
cd "$(dirname "$0")"
src=../ns-studio/src
# Locally use the same path via environment when rehearsing without a checkout.
src="${SOURCE_DIR:-$src}"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
compiler=(java -m jdk.compiler/com.sun.tools.javac.Main)
if command -v javac >/dev/null;then compiler=(javac --release 17);else compiler+=(-source 17 -target 17);fi
"${compiler[@]}" -d "$out" "$src"/{BackupJson,ProjectBackup,ZipBoundary,BackupTransfer}.java tests/{TestProjectBackup,TestBackupTransfer,TestCrashRecovery}.java
java -cp "$out" org.mwave.seqtik.soundlab.TestProjectBackup
java -cp "$out" org.mwave.seqtik.soundlab.TestBackupTransfer
java -cp "$out" org.mwave.seqtik.soundlab.TestCrashRecovery
"${compiler[@]}" -d "$out" p0/{OwnershipCandidate,TestOwnershipCandidate}.java
java -cp "$out" org.mwave.seqtik.qa.TestOwnershipCandidate
PYTHONDONTWRITEBYTECODE=1 python3 signing/test-signing-policy.py
