from pathlib import Path
import hashlib

EXPECTED = "45167b3d8c45a91771ed60886ee14b7071b961ff680fd32f0abab2fd7f620ebd"
for name in (
    "assets/SEQTIK-icono-original.png",
    "app/src/main/res/drawable-nodpi/seqtik_original.png",
    "app/src/main/res/mipmap-xxxhdpi/ic_launcher.png",
):
    actual = hashlib.sha256(Path(name).read_bytes()).hexdigest()
    assert actual == EXPECTED, f"Icon identity mismatch: {name}"
    print(f"PASS {name} {actual}")
