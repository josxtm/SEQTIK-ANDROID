#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-only
set -euo pipefail
cd "$(dirname "$0")"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
python3 -B plan.py
python3 -B tests/offline.py
if python3 -B performance.py performance-template.csv >"$tmp/status" 2>&1; then exit 1; fi
grep -Fx 'HOLD: missing, invalid or unmeasured field' "$tmp/status"
compiler=(java -m jdk.compiler/com.sun.tools.javac.Main -proc:none -source 8 -target 8 -Xlint:-options)
"${compiler[@]}" -version
"${compiler[@]}" -d "$tmp/syntax" ../dsp-lab-002/src/NativeSynth.java art/ArtControls.java
echo 'F04 Java signatures: source check only'
# Deliberately separate classpath. Never run the F04 class.
for f in tests/fake/*.java.in; do cp "$f" "$tmp/$(basename "$f" .in)"; done
"${compiler[@]}" -d "$tmp/fake" "$tmp"/*.java art/ArtControls.java
java -cp "$tmp/fake" Rehearse
java -cp "$tmp/fake" Rehearse inject
