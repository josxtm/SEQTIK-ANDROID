# L6 STUDIO R04 · Interacción directa

Base R03 b2bd2bc. APK independiente 0.4.0 (5), firmada con el certificado de desarrollo de R03. [Descarga](../../entrega/L6-STUDIO-R04.apk) · [Hashes](../../SHA256SUMS) · [Recuperación R03](../../entrega/L6-STUDIO-R03.apk).

## Auditoría y criterio de interacción

R03 ya invertía valores actuales en Surface y duplicaba la lógica en MIXER para MONO y USB. El editor abría siempre el selector de valores y dos pulsaciones antes del siguiente envío podían calcular el mismo destino. La lectura de configuración USB 2 proporciona el mapa, sin garantizar valores de mezcla en vivo. Al reconectar pueden quedar controles desconocidos.

| Control | Acción y señal |
|---|---|
| MUTE CH1–6, MONO CH3/4, USB 1/2 y 3/4, COMP | Un toque invierte el destino en HARDWARE, MIXER y la cuadrícula MIDI CC. Umbral 64, salida 0 o 127. MUTE activo rojo, demás activos verdes. |
| Estado | … indica destino en cola. TX indica envío local sin confirmación. RX indica el último CC recibido por el canal y dirección correspondientes, incluso si corrige el valor enviado. Un eco MIDI puede producir RX. El color representa el estado mostrado y por sí solo no acredita el cambio físico. |
| Desconocido | ? permite elegir explícitamente OFF u ON. ~ indica referencia anterior. Si llega el estado durante la elección se cancela el envío obsoleto. × indica CC ausente o ambiguo. |
| Encoders y faders | Arrastre vertical. Toque en encoder para valor exacto. Se separaron las áreas contiguas de HARDWARE y se eliminó la segunda zona superpuesta de los knobs de MIXER. Los knobs pequeños marcan TX local. |
| Bancos y seguimiento | Nueve selectores locales y SEGUIR CC conservados. Se mantiene la [limitación de la pulsación física aislada](../r03/README.md). |
| FX, LFO y pads | Cinco tipos por selección directa. STOP LFO inmediato durante modulación. Pad habilitado según mapa. |
| Escenas y editor | Se conserva la confirmación al cargar escenas o cambiar configuración SysEx. Los botones de navegación, USB MIDI y consola conservan sus paneles. |
| Controles físicos | TAP, grabación, transporte, PAD LEVEL, FX RTN, MASTER y MONITOR conservan el tratamiento informativo. |

Studio.flip utiliza la última intención de la cola por dirección. Dos toques opuestos antes del turno de envío cancelan el cambio si se conoce el valor inicial. Tras TX se puede volver a pulsar incluso sin retorno. Se conserva el límite de 40 mensajes CC por segundo, el motor MidiManager y el reinicio del estado al desconectar. Sin escritura de inicialización.

## Verificación sin mesa

[Compilación y pruebas JVM](build.txt). Ejecutar `bash build.sh` y después `bash gui/test.sh` en emulador dedicado sin USB, según el [README](../../README.md). SwitchBench prueba los once interruptores con historial, umbral, doble toque, envío en ambos sentidos, corrección por RX, canal incorrecto y desconexión. Se mantienen los bancos de regresión de MIDI, USB 2, LFO, editor y reconexión.

**PASS en Android 9, API 28**. Actualización instalada sobre R03 (versionCode 4 → 5) después de reintentar por tiempos de espera del servicio de paquetes del emulador. Se verificaron los nueve bancos por ventana Android de 960 × 528. Sobre superficies de 1200 × 720 con salida MIDI en memoria se probaron en cada vista 11 interruptores en ambos sentidos, colores activos, 54 arrastres y 5 FX. El primer muestreo de MID FREQ cayó en la tipografía. Se trasladó al fondo de la tecla y se repitió la prueba completa con la misma APK. Las capturas son simulaciones. Escenas, pads y escrituras SysEx quedan fuera del ensayo táctil de interruptores.

[Registro Android](gui.txt) · [HARDWARE](hardware04.png) · [MIXER](mixer04.png) · [Cambios y APK](https://github.com/josxtm/SEQTIK-ANDROID/commit/7c29b23489742acaf321e2cf25f66e9c1e3054bb)

La descarga pública coincide con la APK probada. SHA-256 `50dee49bb885104eb1be443198f195a63039e3bee5117beebc87f54afcfe64f4`.

## Validación física pendiente · L6 original 1.20

1. Con monitorización baja y fuera de una toma, actualizar R03, conectar USB y esperar la lectura de mapa. Registrar ajustes iniciales. Para un control con ? cancelar la elección y verificar que no se envía CC.
2. Cambiar MUTE CH1 en la mesa. Comprobar RX y pulsar una vez en HARDWARE. Verificar CC93 en mapa de fábrica, LED físico y TX o retorno RX. Restaurar desde MIXER. Repetir con MONO, USB y COMP cuando sea seguro cambiar el enrutamiento. Si falta retorno, comprobar que TX se mantiene hasta recibir el CC.
3. Girar un encoder en cada banco, comprobar SEGUIR CC y el valor compartido. Desconectar y reconectar. Verificar que el historial no aparece confirmado y que no se reenvían ajustes.

No se han realizado pruebas físicas de esta versión. Sin cambios en SEQTIK, permisos, firmware ni servicios de red.
