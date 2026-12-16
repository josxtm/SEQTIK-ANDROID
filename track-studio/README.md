# SEQTIK TRACK STUDIO · V0.2

**TS-CJ-002 · Prototipo local sintético en revisión.** [Directiva GO](https://github.com/josxtm/SEQTIK-ANDROID/issues/5#issuecomment-7750384185) · [Diseño #49](../docs/track-studio/cj-001/README.md) · [Inventario](INVENTORY.md) · [Registro de ejecución](evidence/run.txt)

[Descargar el HTML autónomo](evidence/track-studio.html) desde GitHub con **Download raw file**. Abrir la copia local en un navegador moderno que permita archivos locales. No necesita instalación ni acceso a Internet. Para reconstruirlo, usar la rama completa con el oracle fijado.

![Arrange sobre la instantánea #47, en el tick 5760](evidence/1440-Arrange.png)

## Recorrido

1. La sesión abre en ACID BASS, tick 5760, posición 002 . 03 . 000. Usa el selector de pista, su nombre o una nota. En Piano, la nota n3-5760 muestra altura 36, duración 240 y velocidad 90. Steps presenta los inicios del paso 09 sin cuantizar. Las celdas vacías solo mueven el cursor.
2. En Arrange y Piano toca la regla para cambiar el tick. Los botones a los lados de **Centrar** desplazan la ventana por compases. **−** y **+** ajustan de 1 a 16 compases. El cursor no cambia con esas operaciones. La barra inferior sitúa el cursor global y muestra la ventana de la línea temporal.
3. En **Tick**, confirma 245759 y luego 245760 para ver el paso de 141 a 138,5 BPM. En 491520 se muestra FIN sin compás ni paso nuevo. La ventana conserva el último compás como referencia.
4. En Mixer, M silencia y S selecciona solo. M prevalece. Los ajustes y niveles son visuales, se guardan por ID de pista en memoria y se reinician al recargar. FM1 solo muestra canales del fixture y permanece DISCONNECTED. Los stems representan intervalos sin PCM. No hay ondas ni niveles de señal inventados.

Con teclado, Tab recorre los controles. En las pestañas, las flechas cambian de vista. En regla y cursor global, las flechas mueven 240 ticks, Re Pág y Av Pág un compás e Inicio y Fin llevan a los extremos. Entre notas de la misma fila usa izquierda y derecha. En Steps usa las cuatro flechas y confirma con Intro o espacio. Las notas dibujadas a escala pueden ser pequeñas. El selector, los botones de paso y la matriz ofrecen alternativas táctiles.

## Selección de notas en Piano y Arrange

Al activar una nota, la selección guarda su pista y su identificador. El cursor sigue indicando el tick. Así se distinguen notas que empiezan juntas o se solapan y se evita confundir el mismo ID en dos pistas. La nota seleccionada tiene un borde interior y la marca de accesibilidad `aria-current`.

Cambiar de vista, ampliar o desplazar la ventana conserva la selección. Una búsqueda libre, un cambio de pista o la activación de una celda de Steps la borra. Si varias notas coinciden bajo el cursor sin selección explícita, Piano indica cuántas hay. Al llegar al final de una nota, deja de contarla.

## Reproducción local

Desde la raíz del checkout, con las herramientas del inventario disponibles. No ejecutar instalaciones. El arnés usa el Playwright externo resoluble por Node (en esta máquina mediante NODE_PATH) y Chromium en `/usr/bin/chromium`, configurable mediante `CHROMIUM`. La compilación por sí sola solo requiere Node.

```sh
cd track-studio
sha256sum -c evidence/SHA256SUMS
npm run build
cmp dist/track-studio.html evidence/track-studio.html
npm test
```

El lock vacío se generó con `npm install --package-lock-only --offline --ignore-scripts --no-audit --no-fund`. Se comprobó el árbol vacío con `npm ls --offline --all`. Para la evidencia se ejecutó el build dos veces y se cotejó el SHA-256. Las pruebas regeneran los PNG en evidence. Verificar las sumas antes de repetirlas, pues fuentes o navegador distintos pueden cambiar los píxeles.

## Evidencia del candidato

| Vista | Escritorio | Tableta emulada |
| --- | --- | --- |
| Arrange | [1440 × 900](evidence/1440-Arrange.png) | [1024 × 768](evidence/1024-Arrange.png) |
| Piano | [1440 × 900](evidence/1440-Piano.png) | [1024 × 768](evidence/1024-Piano.png) |
| Steps | [1440 × 900](evidence/1440-Steps.png) | [1024 × 768](evidence/1024-Steps.png) |
| Mixer | [1440 × 900](evidence/1440-Mixer.png) | [1024 × 768](evidence/1024-Mixer.png) |
| FM1 | [1440 × 900](evidence/1440-FM1.png) | [1024 × 768](evidence/1024-FM1.png) |

### Regresión NOTE-ID

Se incorporó el [parche de CODEXJOS](https://github.com/josxtm/SEQTIK-ANDROID/blob/238eb0d68926998ecbd246ca0c495d1d60c43beb/docs/track-studio/ts-cjos-001/NOTE-ID.patch) sobre `00d076dfa2a9acb6d23bab35940f3afed63c6229` siguiendo la [directiva de incorporación](https://github.com/josxtm/SEQTIK-ANDROID/issues/5#issuecomment-7774877781). Antes de actualizar este documento y las evidencias, el árbol Git coincidió con el [auditado por DOTJOS](https://github.com/josxtm/SEQTIK-ANDROID/issues/5#issuecomment-7774715409), `933bc4fc9305e0defb23d3710336cd503e87392e`.

El registro incluye las comprobaciones de [#53](https://github.com/josxtm/SEQTIK-ANDROID/tree/238eb0d68926998ecbd246ca0c495d1d60c43beb/docs/track-studio/ts-cjos-001) con `patched.sha256`, `check.cjs` y `screens.sha256`. El verificador se ejecutó antes de reemplazar el HTML histórico, pues compara ambas versiones. El HTML nuevo tiene SHA-256 `646e4b00e74d929f129f5cede667845a56f1f75602066ad0514c3c7d293b4b38`. Las 14 capturas coinciden byte a byte con las referencias de #53.

Las cuatro capturas siguientes usan copias sintéticas de 3202 notas en memoria. El archivo descargable mantiene las 3200 notas originales. Las dos copias prueban inicio simultáneo y solapamiento, alternando Intro y toque en cada tamaño. Las ocho activaciones mostraron el ID, la pista, el tick, la altura, la duración y la velocidad esperados.

| Selección con teclado | Escritorio | Tableta emulada |
| --- | --- | --- |
| A · Inicio simultáneo, tick 5760, altura 43 | [1440 × 900](evidence/1440-audit-same-tick.png) | [1024 × 768](evidence/1024-audit-same-tick.png) |
| B · Solapamiento, tick 5761, altura 38 | [1440 × 900](evidence/1440-audit-5761.png) | [1024 × 768](evidence/1024-audit-5761.png) |

### Pruebas de aceptación

[Pruebas de navegador](tests/browser.cjs) contrastadas con los [vectores de DOTJAV #51](https://github.com/josxtm/SEQTIK-ANDROID/pull/51). Resultados propios para ambos tamaños.

| Caso | Resultado | Comprobación |
| --- | --- | --- |
| CJ01 | PASS | Inicio limpio, 128 compases, 8 pistas, 3200 notas, proyecto congelado y digest fijado. |
| CJ02 | PASS | Recorrido de las cinco vistas y vuelta, cursor alineado, selección midi-3, 32 notas en Piano y ocho inicios por compás en Steps. |
| CJ03 | PASS | Zoom, desplazamiento, cursor fuera de ventana, centrado, frontera de tempo y extremos incluidos Inicio y FIN exclusivo. |
| CJ04 | PASS | Desplazamientos +0 y +1, celda vacía, solapamiento, ID repetido entre pistas, foco, persistencia y limpieza de la selección, límites exclusivos y huellas intactas. |
| CJ05 | PASS | audio-0 mantiene selección, sin notas, canal, destino ni salida. |
| CJ06 | PASS | Tres ID del canal 10, mute sobre solo, mezcla compartida con Arrange, fader local y recarga limpia. |
| CJ07 | PASS | Teclado y tacto emulado, foco visible en pestañas, etiquetas, centros de controles accesibles y celdas de al menos 44 × 44 px. |

En la prueba de la versión original, Chromium gestionado bloqueó la navegación directa a file://. Se entregó el mismo HTML en memoria con Playwright en contexto sin conexión, sin iniciar servidor. Por tamaño se observaron seis cargas del documento (incluidas las tres copias de CJ04), cero peticiones adicionales, diálogos, errores de consola o llamadas a las API instrumentadas. El control de tráfico cubre la página bajo prueba. No se certifica el tráfico del sistema operativo.

Quedan fuera de esta corrección la navegación por las 128 alturas, la visualización de notas fuera de carril y las pistas MIDI vacías. No se probó apertura del candidato por file://, tableta física, otras familias de navegador, lector de pantalla ni rendimiento. No se ejecutó CI, APK, reproducción, MIDI, conexiones ni emulación FM1. No abarca TS-04/05/06 ni supone aceptación de DOTJAV, DOTJOS o Dirección.
