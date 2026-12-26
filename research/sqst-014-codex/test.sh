#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
export PATH="$SDK/build-tools/35.0.0:$PATH"
apk=SEQTIK-SOUND-LAB-R2-arm64.apk
java -m jdk.compiler/com.sun.tools.javac.Main -source 17 -target 17 -cp out/classes -d out/tests test/PilotTest.java
java -cp out/classes:out/tests org.mwave.seqtik.soundlab.PilotTest
python3 test/apk.py
sha256sum -c "$apk.sha256"
zipalign -c -P 16 4 "$apk"
apksigner verify --verbose --print-certs "$apk"
python3 - <<'PY'
from pathlib import Path
p=bytearray(Path("SEQTIK-SOUND-LAB-R2-arm64.apk").read_bytes())
p[len(p)//2]^=1
Path("out/changed.apk").write_bytes(p)
PY
if apksigner verify out/changed.apk >out/tamper.log 2>&1; then exit 1;fi
grep -q 'DOES NOT VERIFY' out/tamper.log
echo 'PASS APK alterada rechazada'
