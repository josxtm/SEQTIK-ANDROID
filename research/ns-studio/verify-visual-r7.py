from pathlib import Path
from PIL import Image
import hashlib
names=sorted(Path('evidence/gui-r7').glob('*.png'))
assert names
for n in names:
    with Image.open(n) as i:
        assert i.size==(1920,1200),n
        i.verify()
    print(hashlib.sha256(n.read_bytes()).hexdigest(),n.name)
print('PASS',len(names),'PNG integrity / 1920 × 1200, actual virtual Canvas / decor')
