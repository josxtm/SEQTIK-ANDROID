# L6 STUDIO R07 · Auditoría de controles

[APK 0.7.0](../../entrega/L6-STUDIO-R07.apk) · [SHA-256](../../SHA256SUMS) · [Base R06.1](../r061/README.md) · [Fuentes y licencias](../FUENTES.md)

ZOOM LiveTrak L6 original 1.20. Rama feat/l6-studio-r06 sobre 1e67716, cambios confinados a L6-STUDIO. APK experimental studio.l6.r06, versionCode 9. Mantiene el motor Android MidiManager, USB directo, funcionamiento offline y ausencia de permisos declarados. Sin firmware, servicios externos, gastos ni fusión de ramas.

## Alcance de las evidencias

- **Físico previo**. El operador acreditó tres pares de puertos, RX OUT1 y TX IN1 con índice desde cero, canal 1, recepción de CC y LEVEL CC83. CC93 con 127 activó MUTE CH1 y el LED rojo. La grabación de R06.1 muestra cambios de banco asociados a RX CC sin una traza que separe pulsación y giro. No se atribuye esa evidencia a la nueva APK.
- **Manual oficial cotejado directamente**. [ZOOM LiveTrak L6, manual de instrucciones en español](https://zoomcorp.com/media/documents/S_L6.pdf), ©2024 ZOOM CORPORATION, edición Z2I-5361-01, 108 páginas. Las referencias siguientes usan la paginación impresa. El alcance de las pruebas físicas se mantiene.
- **Companion d97fb14**, MIT, [SoundPads.vue](https://github.com/philmillman/zoom-l6-companion/blob/d97fb14/src/components/SoundPads.vue), [mensajes de nota](https://github.com/philmillman/zoom-l6-companion/blob/d97fb14/src/services/midiService.ts), [mapeos](https://github.com/philmillman/zoom-l6-companion/blob/d97fb14/src/config/midiConfig.ts), [protocolo y capturas del editor](https://github.com/philmillman/zoom-l6-companion/blob/d97fb14/docs/PROTOCOL.md). Parte de las capturas procede de firmware 1.00. R07 comprueba identidad 1.20 antes de escribir.
- **L6 Hacks 53140b6**, solo referencia. [Entradas de panel y potenciómetros](https://github.com/derekstavis/zoom-l6-hacks/blob/53140b6/docs/emulator/controls.md), [puertos](https://github.com/derekstavis/zoom-l6-hacks/blob/53140b6/docs/emulator/usb.md), [editor](https://github.com/derekstavis/zoom-l6-hacks/blob/53140b6/docs/firmware/protocols/editor-midi.md), [cambios 1.20](https://github.com/derekstavis/zoom-l6-hacks/blob/53140b6/docs/firmware/changelog.md). La tabla detallada del editor describe L6max salvo indicación expresa. Sus mensajes 31 08 y 45 03, las posiciones de estado de reproducción y los controles internos del emulador no se habilitan para esta L6. Sin código GPL incorporado, parches ni comandos de sondeo no acreditados.

## Contraste con el manual de la L6 original

- **Puertos y control MIDI** (pp. 81–87). El primer puerto USB enlaza las tomas MIDI físicas. El segundo, Mixer Control, transporta CC, notas de pads y sincronización del retardo. Corresponde a RX OUT1 y TX IN1 con la numeración desde cero observada en Android. El ajuste «Mixer Control via MIDI» de la p. 83 describe las tomas físicas. Su valor por sí solo no indica si hay actividad USB.
- **Editor** (pp. 82 y 104). ZOOM reserva el tercer puerto a su editor y pide evitar que otras aplicaciones lo ocupen. La tabla MIDI marca SysEx como ausente en transmisión y recepción. Las tramas específicas de editor citadas en R07 proceden de investigaciones externas y su uso es experimental. Evitar el uso simultáneo con ZOOM L6 Editor.
- **Selectores y mandos globales** (pp. 11–17, 86–87 y 104). El manual explica los mandos y permite reasignar CC. No identifica mensajes para pulsar los nueve selectores, leer sus LED o mover PAD global, EFX RTN, MASTER y MONITOR. Un CC de encoder permite inferir el parámetro utilizado. Para acreditar la pulsación aislada hace falta una captura separada del giro.
- **P1–P4** (pp. 65–67, 82 y 104). Cada parche admite una nota asignada o «Not Mapped». La tabla recoge notas 0–127 en ambos sentidos y no admite velocidad. One-shot reproduce una vez, Loop alterna reproducción y parada, Hold mantiene el bucle durante la pulsación. Comprobar la liberación MIDI en Hold y el retorno real de cada modo. Una nota recibida no acredita que el audio siga sonando.
- **Escenas, tempo y transporte** (pp. 53, 61, 82 y 104). Program Change 0–2 corresponde a A–C. La L6 recibe reloj MIDI para sincronizar Delay y Echo. La tabla descarta las órdenes MIDI de tiempo real. Esto deja sin acreditar la pulsación remota de TAP y el transporte del grabador. R07 conserva TAP local sin emitir reloj.

## Matriz de capacidad

Cada intervalo decimal muestra el mapa predeterminado para CH1–6. Un mapa válido leído de USB 2 tiene prioridad. Las direcciones ambiguas se bloquean. RX y TX designan mensajes, no la prueba de su efecto acústico.

| Control | Capacidad y ruta R07 | Evidencia y límite |
|---|---|---|
| HIGH | CC 1–6 | RX/TX simulado |
| MID FREQ | CC 11–16 | RX/TX simulado |
| MID | CC 21–26 | RX/TX simulado |
| LOW | CC 33–38 | RX/TX simulado |
| AUX 1 | CC 43–48 | RX/TX simulado |
| AUX 2 | CC 53–58 | RX/TX simulado |
| EFX | CC 63–68, envío por tira | RX/TX simulado |
| PAN | CC 73–78 | RX/TX simulado |
| LEVEL | CC 83–88 | RX/TX simulado y RX previo CH1 |
| Nueve botones y sus LED | Selección local y seguimiento por CC de encoder | Sin evento independiente ni orden remota de selección acreditados. No se envían CC al elegir banco |
| MUTE | CC 93–95 y 102–104 | RX/TX simulado y prueba física previa CH1 |
| MONO CH3/4, USB CH5/6 | CC 109/110, 113/114 | RX/TX simulado. Inversión directa con dato |
| FX y COMP | CC 117 y 119 | Hall, Room, Spring, Delay, Echo y compresor. Simulado |
| Escenas A/B/C | PC 0/1/2, confirmación y relectura | Simulado. No guarda escenas |
| P1, P2, P3, P4 | Nota individual del mapa, canal configurado, pulsación y liberación | TX y RX simulados. Falta confirmar respuesta física en cada modo |
| Modo, nota y nivel de cada pad | Editor 31 06, 31 0F y 31 07 | Lectura, confirmación, ACK y verificación simulados |
| WAV de pad | Consulta del nombre por 46 02 | Solo lectura. La asignación o sustitución del archivo se realiza en la mesa o el editor oficial |
| PAD global | Físico, ADC 5 según emulador | Alternativa parcial en EDITOR → PADS, nivel individual 0–59. No equivale al bus global |
| FX RTN | Físico, ADC 6 | Envío EFX por tira y parámetros FX disponibles. Sin retorno remoto acreditado |
| MASTER | Físico, ADC 4 | Sin CC/SysEx acreditado. No se mueven los seis faders en bloque |
| MONITOR | Físico, ADC 3 inferido | Sin ajuste remoto acreditado. Monitor Point es de L6max |
| TAP | Botón del equipo físico. TAP LOCAL independiente | Medición local y tiempo de Delay/Echo confirmado por 31 13. Sin emisión de Clock o pulsación remota |
| REC, Play, Stop | Texto informativo en HARDWARE | Sin transporte remoto acreditado. El ajuste 31 04 cambia el modo de grabación. No inicia una toma |
| Entradas, conectores, 48 V, alimentación | Referencia física | Sin acción remota ni medidores inventados |
| Efectos y AUX pre/post | Ajustes individuales 31 13 y 31 14 | Editor simulado. 10–2000 ms para Delay y Echo |
| Sistema, tarjeta, archivos y transferencia | Identidad, mapa, configuración y nombres de pads | Sin escritura general de mapa, Clock de pads, acceso a archivos, prueba de velocidad o transferencia |
| LFO y diagnóstico | Herramientas locales, CC limitados y monitor USB | LFO apagado al inicio. Sin uso de los comandos de firmware modificado |

## Correcciones funcionales

**Pulsación.** R06.1 disparaba al soltar y programaba la liberación tras 180 ms. PadGate conserva canal, nota y propietario por contacto. Las tres vistas envían Note On con velocidad 100 al tocar y Note Off con velocidad 0 al levantar. Se admiten cuatro contactos distintos. El movimiento no cambia de destino. Cancelar, pausar, cambiar de vista o escena libera las notas propias mientras exista conexión. Una retirada USB limpia el estado sin reenviar notas al reconectar. Una desconexión física puede impedir entregar el último Note Off.

**Modos y señal.** El modo se configura por pad en la L6. One Shot solicita un disparo, Loop se vuelve a pulsar para alternar y Hold conserva el contacto. La aplicación no repite notas periódicamente. El dispositivo determina el resultado. RX distingue Note On, Note Off y Note On de velocidad cero, con canal, nota, running status y fragmentación. El indicador temporal y el último evento del editor muestran TX o RX. Ninguno representa la duración del WAV. Un eco puede producir RX. La ausencia de RX no prueba que el disparo fallara.

**Asignaciones.** En el bloque 03, los índices 6–9, 10–13, 87–90 y 91–94 representan modos, niveles, notas y marcas de desasignación. La nota 0 es válida cuando la marca vale 0. Se rechazan notas repetidas al editar y de nuevo al releer antes de la escritura. Un pad sin mapa, nota única, modo reconocido o TX queda inhabilitado. La marca de archivo ausente bloquea el disparo. Un archivo sin verificar se identifica como tal y permite probar la nota. El nombre no cambia al reasignar una nota. Una consulta sin respuesta ya no cancela las siguientes.

**Selectores.** MIDI → Selectores cuenta por separado los CC de los nueve grupos en USB 1. USB 2 se escucha pasivamente si está disponible. Se muestran tiempo, puerto y bytes, hasta 24 por paquete y 64 entradas recientes. El contador mide tráfico que también puede proceder de automatización. SEGUIR CC conserva exclusiones de canal, LFO, eco y dirección ambigua. El gesto gráfico transmite el CC del parámetro. No se atribuye al botón aislado un mensaje que no esté demostrado.

**TAP LOCAL.** Dos pulsaciones o más calculan el intervalo en ms. Se descartan rebotes inferiores a 100 ms y se reinicia tras más de dos segundos. El valor se comparte con EDITOR → EFECTOS. Solo Aplicar intervalo a Delay o Echo con confirmación usa el ajuste de tiempo acreditado. No cambia el tipo de FX ni transmite al marcar el pulso.

## Regresión y entrega

[Resultados JVM y firma](build.txt) · [Puertos simulados](ports.txt) · [Instrumentación Android](gui.txt) · [Panel](panel07.png) · [Pads](pads07.png) · [TAP](tap07.png)

**PASS de software**. La instalación de R07 sobre R06.1 en el emulador Android 9 conservó el paquete y el certificado experimental. La APK extraída coincide con la entrega. SHA-256 `88e6ede21ae732d78abbb4d707d8401ea91be7c6a2f97d49ba8b43e55bf07523`. No se ha actualizado la aplicación SEQTIK.

- [Pruebas de pads y TAP](../../test/PadBench.java). En memoria, 192 pares de nota (4 pads × 16 canales × 3 modos), contactos simultáneos, extremos 0/127, liberación en orden inverso, asignación duplicada, nota desactivada, ausencia de WAV y pérdida de conexión. TX sin eco ante RX. Validación de intervalo y límites Delay/Echo.
- [Transporte](../../test/EngineBench.java) y [reconexión](../../test/ReconnectBench.java). RX de notas fragmentado en USB 1 mientras USB 2 procesa tramas. Si P1 no responde, se conserva como desconocido y se consulta P2–P4. Las respuestas tardías de otro pad no se aplican.
- [GUI](../../gui/GuiBench.java). Nueve selectores en ventana de 960 × 528. Superficies de 1200 × 720 con gestos sintéticos, modelo y salida de pads en memoria. P1–P4 en las tres vistas, arrastre sin cambiar de nota, soltar, cancelar, liberación al cambiar de escena y retorno RX. Regresión de 54 mandos sin RX, 48 knobs MIXER, teclado, escenas, botones, fader 117 y editor. Las imágenes contienen datos de prueba, incluidos puerto, firmware y WAV.
- 108 rutas MIDI en dos mapas, 35 ajustes individuales y 38 capturas de referencia de Companion. [Cómo reproducir](../../README.md#construcción-y-pruebas). La verificación adicional usa `python3 test/compare_companion.py /ruta/zoom-l6-companion` en d97fb14.

## Una sesión física pendiente · L6 1.20

1. Cierra otros editores, baja la monitorización y abre la aplicación. Espera la consulta USB 2. Registra el canal, las notas, archivos, modos y niveles existentes. Utiliza WAV ya asignados. No se requiere sustituir archivos ni guardar escenas.
2. En MIDI → Selectores, con LFO y automatización detenidos, pulsa cada uno de los nueve selectores sin girar. Espera dos segundos, mueve un encoder un paso y vuelve al origen. Anota por separado USB 1 y USB 2. Para atribuir una trama al botón aislado, repite sin girar y conserva puerto, bytes y tiempo. Comprueba también si la selección local sin editar afecta al panel.
3. En EDITOR → PADS usa P1–P4 con notas distintas y WAV conocidos. Comprueba una pulsación de One Shot, dos pulsaciones separadas de Loop y una pulsación de dos segundos de Hold. Registra por separado TX, RX, LED físico y sonido. Verifica una pulsación desde HARDWARE y otra desde MIXER. Si falta un modo, cambia solo ese ajuste con confirmación y restaura el valor previo. Detén cualquier bucle desde la mesa si fuera necesario.
4. Marca dos pulsos en TAP LOCAL. Confirma que el tiempo solo cambia en la aplicación. Para comprobar la escritura opcional anota el Delay inicial, aplica el intervalo al Delay, relee USB 2 y restáuralo. No se espera cambio remoto en MASTER, MONITOR, retorno, PAD global o transporte.

R07 no tiene validación física nueva. La equivalencia de una nota recibida con un estado de reproducción, el retorno de los pads físicos y la existencia de un mensaje para el selector aislado quedan abiertos.
