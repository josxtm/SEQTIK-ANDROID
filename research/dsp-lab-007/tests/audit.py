# SPDX-License-Identifier: GPL-3.0-only
import csv, json, itertools, xml.etree.ElementTree as ET
from pathlib import Path
src = Path("app/src/main/java/org/mwave/seqtik/lab007")
manifest = ET.parse("app/src/main/AndroidManifest.xml").getroot()
android = "{http://schemas.android.com/apk/res/android}"
assert not manifest.findall("uses-permission")
app = manifest.find("application")
assert app.get(android+"allowBackup") == "false"
assert app.find("activity").get(android+"exported") == "false"
assert app.find("activity-alias").get(android+"targetActivity")==".MainActivity"
assert not manifest.findall(".//data")
gradle = Path("app/build.gradle").read_text()
assert "abiFilters 'arm64-v8a'" in gradle and "keepDebugSymbols" in gradle and "useLegacyPackaging = true" in gradle
for ext in ("*.apk","*.dex","*.aab","*.so"):
    assert not list(Path("app").rglob(ext))
code = {f.stem:f.read_text() for f in src.glob("*.java")}
all_java = "".join(code.values())
assert all_java.count("LabBridge.render(")==1 and "LabBridge.render(" in code["Session"]
assert all_java.count("System.load(")==1 and "System.loadLibrary" not in all_java
assert not any(k in all_java for k in ["NativeSynth","AudioRecord","FileOutputStream","MediaRecorder","lab005","getIntent("])
a=code["MainActivity"]
assert a.index("Admission.verify(file)")<a.index("System.load(")<a.index("Admission.exercise()")
for hook in ("onWindowFocusChanged","onPause","onStop","onDestroy"):
    assert "halt(" in a.split("void "+hook+"(")[1].split("}")[0]
s=code["Session"]
assert s.index("if (rc!=0)")<s.index("if (!deliver(data))")
assert "if (mode==CHECK) finishOk" in s and "else stream(rack,block,plan)" in s
assert "mode==RUN ? 0" in s and "WRITE_NON_BLOCKING" in s
assert all(x in s for x in ["LabBridge.stop()","output.pause()","output.flush()","output.release()"])
print("PASS static checks: manifest, ABI, single load and render sites, lifecycle and stop calls")
prior=Path("../dsp-lab-006/campaign")
rows=list(csv.DictReader((prior/"performance.csv").open()))
expected=set(itertools.product(("BASS303","SLOOP","PROPHET","CZ1","MIX4"),("128","256"),("1","2","3")))
assert len(rows)==30 and {(r["profile"],r["frames"],r["repeat"]) for r in rows}==expected
assert all(r["status"]=="NOT_RUN" for r in rows)
assert json.loads((prior/"receipt.json").read_text())["status"]=="NOT_RUN"
print("PASS 30 distinct physical rows and receipt NOT_RUN; no package produced")
