#!/usr/bin/env bash
# Laboratory only: use a fresh root with verified V0.3 wire and original engine.
set -euo pipefail
if [ "$#" -ne 4 ]; then echo "usage: rehearsal.sh LAB_ROOT V04_HTML CHROMIUM OUTPUT_NEW"; exit 2; fi
LAB="$(realpath "$1")"; HTML="$(realpath "$2")"; CHROME="$(realpath "$3")"; OUT="$(realpath -m "$4")"
HERE="$(cd "$(dirname "$0")" && pwd)"
test ! -e "$OUT"; mkdir -p "$OUT"
CLI="$HERE/../transfer-v4/cli.py"
args=(--lab "$LAB/transfer-lab-v4" --previous-lab "$LAB/transfer-lab-v3" --jiant "$LAB/jiant/web/emu" --target "$OUT/target-felucca")
python "$HERE/init_seed.py" "$LAB" "$OUT" >"$OUT/seed.log" 2>&1 &
seedpid=$!
node "$HERE/gui.cjs" compose "$HTML" "$OUT" "$CHROME" >"$OUT/gui-compose.log" 2>&1
wait "$seedpid"
python "$CLI" "${args[@]}" prepare "$OUT/GUI-PLAN.json" >"$OUT/prepare.log" 2>&1
ticket="$(find "$OUT/target-felucca/transactions" -name ticket.json -type f)"
test "$(printf '%s\n' "$ticket" | wc -l)" = 1
python "$CLI" "${args[@]}" commit "$ticket" >"$OUT/commit.log" 2>&1
python - "$OUT" <<'PY'
import json,pathlib,sys
q=pathlib.Path(sys.argv[1]);d=next((q/'target-felucca/transactions').iterdir())
j=json.loads((d/'journal.json').read_text());r=json.loads((d/'stage-receipt.json').read_text())
assert j['state']=='COMMITTED' and r['status']=='PASS' and r['verifiedReopen'] and r['notes']==28 and r['cells']==64
assert (d/'plan.json').read_bytes()==(q/'GUI-PLAN.json').read_bytes()
PY
node "$HERE/gui.cjs" verify "$HTML" "$OUT" "$CHROME" >"$OUT/gui-verify.log" 2>&1
python "$HERE/playback.py" "$LAB" "$OUT" >"$OUT/playback.log" 2>&1
echo 'Rehearsal PASS. Virtual target only. Review receipt and audio. No rollback automatically.'
