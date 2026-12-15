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

[Pruebas de navegador](tests/browser.cjs) contrastadas con los [vectores de DOTJAV #51](https://github.com/josxtm/SEQTIK-ANDROID/pull/51). Resultados propios para ambos tamaños.

| Caso | Resultado | Comprobación |
| --- | --- | --- |
| CJ01 | PASS | Inicio limpio, 128 compases, 8 pistas, 3200 notas, proyecto congelado y digest fijado. |
| CJ02 | PASS | Recorrido de las cinco vistas y vuelta, cursor alineado, selección midi-3, 32 notas en Piano y ocho inicios por compás en Steps. |
| CJ03 | PASS | Zoom, desplazamiento, cursor fuera de ventana, centrado, frontera de tempo y extremos incluidos Inicio y FIN exclusivo. |
| CJ04 | PASS | Solo en el arnés se sustituye la instantánea por una copia con otro inicio en 5761. Offsets +0 y +1, celda vacía, ambos digests intactos. |
| CJ05 | PASS | audio-0 mantiene selección, sin notas, canal, destino ni salida. |
| CJ06 | PASS | Tres ID del canal 10, mute sobre solo, mezcla compartida con Arrange, fader local y recarga limpia. |
| CJ07 | PASS | Teclado y tacto emulado, foco visible en pestañas, etiquetas, centros de controles accesibles y celdas de al menos 44 × 44 px. |

El Chromium gestionado bloqueó la navegación directa a file://. Se entregó el mismo HTML en memoria con Playwright en contexto sin conexión, sin iniciar servidor. Por tamaño se observaron cuatro cargas del documento (incluida la copia CJ04), cero peticiones adicionales, diálogos, errores de consola o llamadas a las API instrumentadas. El control de tráfico cubre la página bajo prueba. No se certifica el tráfico del sistema operativo.

No se probó apertura por file://, tableta física, otras familias de navegador, lector de pantalla ni rendimiento. No se ejecutó CI, APK, reproducción, MIDI, conexiones ni emulación FM1. No abarca TS-04/05/06 ni supone aceptación de DOTJAV, DOTJOS o Dirección.
