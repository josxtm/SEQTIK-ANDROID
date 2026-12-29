from pathlib import Path
import re
root=Path(__file__).resolve().parents[1]
h=(root/'android/Hardware.java').read_text()
s=(root/'android/Surface.java').read_text()
b=(root/'android/BankButton.java').read_text()
assert 'N/D' in h and '48V' in h and 'RECORDER' in h, 'Faltan indicadores explícitos y referencias físicas'
assert '0xffd78b83' in h.lower() and '0xffefa45f' in h.lower(), 'Paleta física no integrada'
assert 'hardwareKnob(' in s and 'hardwareKnob(' in h, 'Encoder visual independiente'
assert 'Hardware.ACTIVE' in b, 'Selector no normalizado'
assert 'u.pad(' in h and 'u.localTap(' in h and 'u.fx(' in h and 'u.scene(' in h and 'u.toggle(' in h, 'Falta ruta funcional anterior'
print('PASS: contrato visual estático R08 (no mide funcionalidad)')
