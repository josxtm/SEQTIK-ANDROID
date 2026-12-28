"""Rebind preserved tests to the R6 controls and keep prior artifacts immutable."""
from pathlib import Path
import subprocess
subprocess.run(['python3','regression-r5.py'],check=True)
out=Path('out/regression-r6');out.mkdir(parents=True,exist_ok=True)
for path in Path('out/regression-r5').glob('*.java'):
    (out/path.name).write_text(path.read_text().replace('evidence/gui-r5','evidence/gui-r6'))
for name in ('TestFullscreenR5.java','TestDisplayR5.java','TestSelectionR5.java','TestMenusR5.java','TestSelectionMenuR5.java'):
    (out/name).write_text(Path(name).read_text().replace('evidence/gui-r5','evidence/gui-r6'))
subprocess.run(['python3','regression-g43.py',str(out)],check=True)
p=out/'TestMenusR5.java'
s=p.read_text()
# R6 groups menus by project, edit, system. Preserve same action assertions.
s=s.replace('click(5)','click(0)').replace('click(7)','click(2)').replace('click(6)','click(1)').replace('GUI R5','GUI R6')
p.write_text(s)
# PAN centre now requires a double tap; the equivalent action is exercised.
p=out/'TestMixerR4.java'
s=p.read_text().replace('f.tap(94,251);assertEquals(0','f.tap(94,251);f.tap(94,251);assertEquals(0')
p.write_text(s)
