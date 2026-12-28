"""Check original L6 fixtures against the Java state decoder without downloading anything."""
import json
from pathlib import Path
import subprocess
import sys

repo = Path(sys.argv[1]).resolve()
rev = subprocess.check_output(["git","-C",str(repo),"rev-parse","HEAD"],text=True).strip()
assert rev == "d97fb1498df50ac80d9c4fb1ae49f73d513a94c7"
fixtures = repo/"src/midi/sysex/zoomL6/__tests__/fixtures"
data = json.loads((fixtures/"editor-captures.json").read_text())
frames = [msg for msgs in data.values() for msg in msgs if msg.startswith("F0 52 00 00 2A 03 ")]
probes = [json.loads(line) for line in (fixtures/"probe-l6-snapshot-diff.jsonl").read_text().splitlines()]
assert len(frames)==9 and len(probes)==29
payloads = frames + ["F0 52 00 00 2A "+p["payload"]+" F7" for p in probes]
subprocess.run(["java","-ea","-cp","build/test","studio.l6.Captures"],input="\n".join(payloads)+"\n",text=True,check=True)
