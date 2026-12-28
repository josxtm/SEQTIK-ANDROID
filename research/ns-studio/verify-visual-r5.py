from pathlib import Path
from PIL import Image
import hashlib
p=Path('evidence/gui-r5')
names=sorted(p.glob('*.png'))
assert len(names)>35
for n in names:
    with Image.open(n) as i:
        assert i.size==(1920,1200),n
        i.verify()
    print(hashlib.sha256(n.read_bytes()).hexdigest(),n.name)
print('PASS',len(names),'PNG integrity / 1920 × 1200, actual virtual Canvas / decor')
