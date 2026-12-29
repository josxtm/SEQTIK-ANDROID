# L6 STUDIO / SEQTIK STUDIO — contrato propuesto de reutilización 1.0.0
Alcance documental: el código existente de L6 STUDIO se mantiene como APK independiente. No se integra código ni se introduce nueva dependencia en SEQTIK STUDIO. El consumo futuro requiere autorización y prueba compartida de USB.

## Puntos reales de acoplamiento
| Componente existente | Entrada | Salida / estado | Dependencias |
|---|---|---|---|
| core/L6.java, Decoder | byte[], offset, longitud; Listener/Program/Note | CC, PC, Note; parser incremental, running status | Java estándar |
| core/Studio.java | Sender.send(byte[]), receive(ch,cc,v), load(Snapshot), tick(monótono), set(slot,v) | 66 slots, cc(), get(), received(), requested(), origin(), confirmed(), history; LFO | Java estándar; un dueño/hilo |
| android/MidiEngine.java | Context, Events, selección de endpoint, send, editor(), sysex(), close | state(label,connected,writable), cc, note, scene, frame, refresh, log | Android MidiManager, MidiDevice, puertos y Handler del main; clase package-private (adaptador necesario) |
| core/Snapshot.java | SysEx validado | mapa, valores y metadatos de configuración | Java estándar |
| core/EditorLink.java | Host.transmit, Host.loaded, Host.finish; start/tick/accept/cancel | transacción de lectura o cambio individual confirmado con relectura | USB2 exclusivo; identidad/versión y plazo |
| core/PadGate.java | Sender; Snapshot, pad, puntero, archivo, tiempo | Note On/Off, último evento, liberación | estado de pad real; no determina reproducción |
| core/TapTime.java | pulso local monótono | intervalo local | no envía MIDI Clock |

Reutilizar estos contratos, no compilar APKs una dentro de otra, no portar Surface ni Activity al DAW. Adapter future: Java/Kotlin pequeño en mismo namespace o fachada pública revisada; sin duplicar mappings, parser, lógica de exclusión ni transporte. Mantener independencia de producto y fuente original fijada.

## Propiedad del dispositivo y estados
- Detectar exclusivamente producto L6 reconocible (normalización exacta en MidiEngine.original), seis puertos / tres pares; si ambiguo, seleccionar explícitamente. Puertos indexados desde cero: control USB1 RX OUT1 / TX IN1; SysEx USB2 índice 2, reservado a EDITOR; no utilizar USB0 como sustituto. Perfil acreditado L6 original firmware 1.20; otros perfiles solo diagnóstico hasta validación.
- Un propietario exclusivo del enlace por sesión. No abrir simultáneamente los mismos puertos desde L6 STUDIO y SEQTIK. Al cambiar sesión, dispositivo, puertos o desconectar: cancelar EditorLink, detener LFO, releaseAll para pads, close/limpiar generación, descartar callbacks obsoletos. No reenviar estado persistido ni generar eco.
- UI refleja valor recibido RX, solicitado TX o desconocido. El recibo local de envío no demuestra efecto físico, una petición no sustituye lectura posterior. No simular estados de hardware, vúmetros, PAD/MASTER/monitor/48 V, ni extender funciones no soportadas. Diagnóstico pasivo no habilita TX.
- Los nueve bancos reales admitidos (6 CC cada uno) HIGH 1–6, MID FREQ 11–16, MID 21–26, LOW 33–38, AUX1 43–48, AUX2 53–58, EFX 63–68, PAN 73–78, LEVEL 83–88; MUTE 93–95/102–104, MONO 109/110, USB 113/114, FX 117, COMP119. Mapa puede cambiar tras lectura válida; no hardcodear por fuera. Canal configurable 1–16. PC 0–2 recuperan escenas y disparan relectura; no asumir escritura de escena. PAD Note On/Off sólo con asignación y archivo válidos, sin afirmar sonido.
- Secuenciar envío y procesamiento en dueño único; clock monótono, acciones de UI mediante cola segura. No atribuir sincronización musical/clock a TAP LOCAL ni a LFO. No insertar en tiempo real una ruta desconocida del audio DSP de SEQTIK; L6 es dispositivo de mezcla externo.

## Experimento futuro propuesto (NO AUTORIZADO EN ESTA MISIÓN)
1. Reusar las ocho suites JVM e inputs R08 contra fachada de prueba sin hardware; comprobar 108 rutas RX/TX, mapa ambiguo, eco, port occupancy, callback tardío, cancelación, SysEx fragmentado, scene/PadGate, estados desconocidos.
2. Ensayo Android aislado en SEQTIK, con servicios virtuales si disponibles. Validar propiedad y no interferencia del dispatcher musical, identidad de puerto, parada y reconexión. Rechazar cualquier cambio de firmware o control no acreditado.
3. Solo previa autorización específica: L6 real a nivel de monitorización bajo, una aplicación dueña del puerto, verificar RX/TX, estados y recuperación de enlace. Conservar aceptación física separada y compatibilidad por versión.
4. Integración por PR separada, sin modificar L6 STUDIO 1.0.0 ni borrar su historial. Actualmente `DOCUMENTAL / NOT_INTEGRATED`.
