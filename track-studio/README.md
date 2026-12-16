# SEQTIK TRACK STUDIO · V0.3

**Candidata sintética en revisión** · [Directiva](https://github.com/josxtm/SEQTIK-ANDROID/issues/5#issuecomment-7783854154) · [HTML autónomo](evidence/track-studio.html) · [Ejecución en navegador](evidence/run.txt) · [Ingreso](evidence/ingress.txt) · [Inventario](INVENTORY.md) · [SHA-256](evidence/SHA256SUMS)

Esta rama parte de la [V0.2 fijada](https://github.com/josxtm/SEQTIK-ANDROID/commit/1b8395b22e7fc1b328a999a2a9ec91bfc4c5e7ad). Reúne en un HTML el proyecto sintético #47, la geometría adaptada de #54 y el [módulo de DOTJAV #58](https://github.com/josxtm/SEQTIK-ANDROID/tree/070733fc898a97bc032d83c71b1bc0ada8d38ff8/docs/track-studio/ts-dj-003). El GO permite desarrollar y probar esta candidata mientras sigue pendiente la aceptación formal de V0.2. No es una release.

![Comparar con tres observaciones admitidas y datos de origen desconocidos conservados](evidence/1440-admitted.png)

## Recorrido de la candidata

Descarga el [archivo HTML](evidence/track-studio.html) con **Download raw file** en GitHub. Usa un navegador moderno que permita HTML local y Web Crypto. La aplicación no requiere instalaciones ni conexiones. No hay acceso a ficheros del usuario, reproducción, audio, MIDI, hardware ni permisos.

1. Abre **Piano**. Todas las vistas parten del tick 5760 en ACID BASS. Toca una nota para identificarla por pista e ID. Cambiar de vista, ampliar o desplazar conserva la selección. Buscar un tick, activar una celda o cambiar de pista la limpia. Si varias notas coinciden sin selección explícita, se indica cuántas hay.
2. Usa la rueda, los botones de semitono o el control inferior de altura para recorrer 0–127. Elige entre 8 y 24 filas. Las flechas muestran cuántas notas en la ventana de tiempo quedan por encima y por debajo. **Centrar nota** vuelve a mostrar la selección o el rango inicial. La posición temporal no cambia.
3. En **Arrange**, **Piano** y **Comparar**, usa la regla para situar el cursor. Los botones a los lados de **Centrar** desplazan la ventana por compases. El zoom abarca de 1 a 16 compases. Los extremos blancos marcan una nota que continúa fuera de la ventana. La duración original se conserva.
4. En **Comparar**, alterna **Picos sintéticos** y elige un stem. Los trazos son patrones matemáticos de prueba sobre la misma regla. Original y stems carecen de PCM, y la reconstrucción está ausente. Pulsa **Cargar lote sintético** para verificar y visualizar las tres observaciones del único lote incluido. **Revalidar** conserva el lote existente.
5. Elige **unknown** para ver frames 882–1764, muestras 1480–2440, velocidad y confianza `null`. **cross-tempo → Ir** sitúa el cursor en 245640, antes del cambio de 141 a 138,5 BPM en 245760. **120 BPM** calcula una segunda proyección de lectura para el inspector. Conserva la regla, las muestras y el tempo del proyecto. **tiny** conserva una muestra sin inventar una duración en ticks. Las observaciones no se insertan en las pistas ni se pueden exportar.
6. En **Steps** se ven inicios y desplazamientos sin cuantización. En **Mixer**, M prevalece sobre S, los niveles son visuales y se guardan por pista solo durante la sesión. Al recargar se reinician los controles y el lote. **FM1** permanece DISCONNECTED.

Con teclado, Tab recorre los controles y las flechas cambian de pestaña. En la regla y el cursor global, las flechas mueven 240 ticks, Re Pág y Av Pág un compás, e Inicio y Fin llevan a los extremos. En 491520 se muestra FIN. En el deslizador de altura, Inicio y Fin llevan al registro más grave y al más agudo. Usa las flechas entre notas de una misma fila o celdas y confirma con Intro o espacio.

## Verificación

Desde la raíz del checkout, con las herramientas preexistentes del [inventario](INVENTORY.md). Solo se requiere Node para el build. Las pruebas de navegador requieren Playwright resoluble por Node y Chromium en `/usr/bin/chromium` o en la ruta indicada por `CHROMIUM`. No instalar paquetes. Comprobar las sumas antes de repetir la suite, ya que las pruebas reescriben los PNG y su aspecto depende del navegador y las fuentes.

```sh
cd track-studio
export npm_config_offline=true npm_config_update_notifier=false
sha256sum -c evidence/SHA256SUMS
npm ls --offline --all
npm run build
cmp dist/track-studio.html evidence/track-studio.html
npm test
```

El [registro del módulo](evidence/ingress.txt) recoge la ejecución de `node --test tests/ingress.test.mjs` dentro de `npm test` con los tres archivos de #58 verificados. Las 42 pruebas pasaron, incluidos enteros léxicos, esquema cerrado, procedencia inmutable, rechazo atómico, idempotencia, conflicto y digest previo a la deduplicación. Tras ampliar el recorrido de alturas y el zoom se repitió solo `node tests/browser.cjs` con el [build final](evidence/run.txt). Las suites de navegador usan la misma página y el mismo control de red.

| Grupo | Resultado en 1440 × 900 y 1024 × 768 |
| --- | --- |
| CJ01–CJ07 | 14/14. Proyecto congelado de 128 compases, 8 pistas y 3200 notas, identidad compuesta, cursor, tempo, FIN, stems, mezcla por ID, recarga, foco, teclado y tacto emulado. |
| V03-01 | 128 alturas, extremos visibles en Arrange, desplazamiento, cambio de filas, indicadores, pista vacía y recuperación de la selección. |
| V03-02 | Nota de 4200 ticks que atraviesa ambos bordes de [3840, 7680), intersección semiabierta, tiempo original intacto. |
| V03-03 | Alteración de un byte simulada solo en el arnés antes y después de admitir. Doble activación, lote único, repetición y rechazo sin mutación. |
| V03-04 | Anclas de 44,1 a 48 kHz, valores desconocidos, proyección alternativa sin cambiar el proyecto, cruce de tempo y colapso en ticks. |
| V03-05 | Etiquetas con comillas, cierre de script y fragmentos HTML/SVG permanecen como texto en las seis vistas. |
| V03-06 | Cuatro capas alineadas, picos sintéticos conmutables, zoom a 16 compases y desplazamiento del segundo stem. |
| V03-07 | Identidad por pista y nota al recorrer alturas y volver a Comparar. Proyecto intacto y contexto sin conexión. |

Se cumplieron los siete casos V03 en ambos tamaños (14/14). Playwright entregó el HTML en memoria con Chromium sin conexión. Por tamaño hubo diez cargas controladas del documento, cero solicitudes adicionales y cero eventos de consola, diálogos o llamadas a las API instrumentadas. Las copias de borde, identidad e inyección solo se usan en pruebas. La navegación directa a file:// quedó sin probar por la restricción del navegador gestionado. Sin tableta física, otras familias de navegador, lector de pantalla ni mediciones de rendimiento. La verificación de integridad no acredita autenticidad del productor. Quedan fuera el análisis real, PCM, persistencia de producción, CI, Android, emulación y conexiones.

## Capturas

| Vista o escenario | Escritorio | Tableta emulada |
| --- | --- | --- |
| Arrange | [1440 × 900](evidence/1440-Arrange.png) | [1024 × 768](evidence/1024-Arrange.png) |
| Piano | [1440 × 900](evidence/1440-Piano.png) | [1024 × 768](evidence/1024-Piano.png) |
| Steps | [1440 × 900](evidence/1440-Steps.png) | [1024 × 768](evidence/1024-Steps.png) |
| Mixer | [1440 × 900](evidence/1440-Mixer.png) | [1024 × 768](evidence/1024-Mixer.png) |
| FM1 | [1440 × 900](evidence/1440-FM1.png) | [1024 × 768](evidence/1024-FM1.png) |
| Comparar | [1440 × 900](evidence/1440-Comparar.png) | [1024 × 768](evidence/1024-Comparar.png) |
| Lote admitido | [1440 × 900](evidence/1440-admitted.png) | [1024 × 768](evidence/1024-admitted.png) |
| Cruce de tempo | [1440 × 900](evidence/1440-tempo.png) | [1024 × 768](evidence/1024-tempo.png) |
| Copia de prueba · altura 127 | [1440 × 900](evidence/1440-127.png) | [1024 × 768](evidence/1024-127.png) |
| Copia de prueba · pista vacía | [1440 × 900](evidence/1440-empty.png) | [1024 × 768](evidence/1024-empty.png) |
| Copia de prueba · inicio simultáneo | [1440 × 900](evidence/1440-audit-same-tick.png) | [1024 × 768](evidence/1024-audit-same-tick.png) |
| Copia de prueba · solapamiento | [1440 × 900](evidence/1440-audit-5761.png) | [1024 × 768](evidence/1024-audit-5761.png) |
