"""Preserve original R6 checks; route captures to new evidence directory."""
from pathlib import Path
import subprocess
subprocess.run(['python3','regression-r6.py'],check=True)
out=Path('out/regression-r7');out.mkdir(parents=True,exist_ok=True)
for path in (*Path('out/regression-r6').glob('*.java'),*Path('.').glob('Test*R6.java')):
    (out/path.name).write_text(path.read_text().replace('evidence/gui-r6','evidence/gui-r7'))
# G53 adds a fourth action without removing the three existing routes;
# the R7 display test verifies its new action independently. Retain all
# existing menu assertions, adapting only count and version label.
p=out/'TestMenusR6.java'
s=p.read_text().replace('assertEquals(3,dialog().choices.size());click(2)','assertEquals(4,dialog().choices.size());click(2)').replace('contains("R6")','contains("R7")')
p.write_text(s)
