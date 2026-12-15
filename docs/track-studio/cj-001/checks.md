# Comprobación de las láminas V0.2

Ejecutado desde este directorio con Python 3 e Inkscape 1.4. Las expectativas corresponden a los intervalos de inicio y alturas leídos en el fixture de #47, blob `641b41c805763ffa13cceebce06a3775e45b5501`. Se verifica el dibujo, sin ejecutar el oracle ni una aplicación.

```sh
python3 - <<'PY'
from pathlib import Path
from xml.etree import ElementTree as ET

for view in ('arrange', 'piano', 'steps', 'mixer', 'fm1'):
    root = ET.parse(Path(view + '.svg')).getroot()
    labels = set(root.itertext())
    assert {'002 . 03 . 000', '141 BPM', 'ACID BASS', 'DISCONNECTED'} <= labels
    assert all(e.tag.split('}')[-1] in {'svg','title','rect','text','path'} for e in root.iter())
    rects = [e.attrib for e in root.findall('{*}rect')]
    def positions(w, h):
        return sorted((float(r['x']), float(r['y'])) for r in rects
                      if float(r['width']) == w and float(r['height']) == h)
    if view == 'arrange':
        expected = []
        for j, stride in enumerate([960,480,1920,480,1920,3840]):
            for i, tick in enumerate(range(0, 15360, stride)):
                expected.append((304 + 68*tick/960, 329 + 64*j - (7*(i%4) if j>=3 else 0)))
        assert positions(17,10) == sorted(expected)
        assert positions(639.2,46) == [(304,686),(576,750)]
    if view == 'piano':
        assert positions(19,40) == [(176+38*i,305+64*(7-i%4)) for i in range(32)]
    if view == 'steps':
        assert len(positions(44,44)) == 96
        assert positions(10,10) == sorted((225+48*i,321+54*j)
            for j, step in enumerate([4,2,8,2,8,16]) for i in range(0,16,step))
    if view == 'mixer':
        assert len(positions(56,16)) == 8
    if view == 'fm1':
        assert list(root.itertext()).count('Sin asignar') == 8
    print(view, 'OK')
PY
for file in *.svg; do
    inkscape "$file" -o "/tmp/${file%.svg}.png" || exit 1
done
```

Salida del control XML y geometría

```text
arrange OK
piano OK
steps OK
mixer OK
fm1 OK
```

Se inspeccionó una hoja de contacto de los cinco PNG. Arrange, Piano, Mixer y FM1 renderizaron a 1440 × 900 y Steps a 1024 × 768. Inkscape avisó sobre PangoFT2FontMap y GtkRecentManager y produjo los cinco archivos. Los PNG son auxiliares locales. Las láminas SVG son el original versionado.
