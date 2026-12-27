"""Assemble corresponding source only, from unpacked official v1.8.4 release."""
import hashlib, json, os, pathlib, zipfile, subprocess, tempfile
from pathlib import Path
src=Path(os.environ['F'])
pins=json.loads(Path('../sqst-ns-001/evidence/source-sha256.json').read_text())
for name,digest in pins.items():
    assert hashlib.sha256((src/name).read_bytes()).hexdigest()==digest,name
engine=src/'firmware/engines'
with tempfile.TemporaryDirectory() as d:
    env=dict(os.environ,GIT_DIR=d,GIT_WORK_TREE=str(engine))
    def git(*args):return subprocess.check_output(['git',*args],cwd=engine,env=env).strip()
    git('init','-q')
    git('add','-f','.')
    assert git('write-tree')==b'acc643d1fb6b868666d737f7249a78ba954732e3'
files=set(pins)|{'tests/regress.c','tests/golden.txt','tests/cpu_baseline.txt','firmware/bsp/NOTICE','firmware/bsp/LICENSE','firmware/bsp/LICENSING.md'}
for root in ('firmware/engines','LICENSES','firmware/bsp/LICENSES'):
    files.update(str(p.relative_to(src)) for p in (src/root).rglob('*') if p.is_file())
with zipfile.ZipFile('upstream.zip','w',zipfile.ZIP_DEFLATED) as z:
    for name in sorted(files):
        z.write(src/name,name)
print(len(files),'unmodified upstream files')
