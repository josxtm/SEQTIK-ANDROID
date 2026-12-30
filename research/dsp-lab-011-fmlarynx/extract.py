from pathlib import Path
import subprocess
p=Path('upstream/app.c')
assert subprocess.check_output(['git','hash-object',str(p)],text=True).strip()=='64ccdfe5763ed1e31b2abeffb40e76e4d0a5461e'
s=p.read_text().splitlines(keepends=True)
# Exact contiguous DSP and note sections; UI/MIDI queues intentionally excluded.
out='#include <stdint.h>\n#include "larynx_mul.h"\n#define APP_BLOCK 256u\n'+''.join(s[18:439])+''.join(s[468:500])
Path('build/core.inc').write_text(out)
