# SEQTIK STUDIO 1.0 · Matriz M01–M30
Referencia MASTER ROADMAP R1 #8148976204 y directiva #8166050560. **Estado de desarrollo, no porcentajes ni aceptación física inferida.** V = validado virtual; I = implementado con validación pendiente; P = parcial; B = bloqueado/diferido. Los históricos se conservan, no se contabilizan como pruebas nuevas.
| ID | Fase | Estado | Evidencia / límite real |
|---|---|---|---|
| M01 | 00 | V | R7 comprobación física rápida Jose; R13 GO virtual, no nueva aceptación física. |
| M02 | 00 | P | Firmante definitivo custodiado; Jose decidió QA independiente R7/R8/etc. No actualización firmada ni APK nueva; decisión definitiva pendiente. |
| M03 | 00 | V | R10 copias, SAF y recuperación, R12.1 recuperación repetida confirmada físicamente; nuevos formatos locales con pruebas de proveedor simulado. |
| M04 | 00 | V | Arquitectura, Score v2, TIK960, Runtime y pins preservados. |
| M05 | 01 | V | Note Ownership R11, cuatro P0 4/4 revalidados. |
| M06 | 01 | P | Transporte, Panic y reloj lógico 24PPQN; reloj MIDI físico y audio externo pendientes. |
| M07 | 01 | V | Project Manager R12, recientes y guardado local; sin migración del propietario. |
| M08 | 01 | V | Autosave R12.1, recuperación repetida confirmada y regresión virtual. |
| M09 | 02 | V | XCHORD R13, escalas y acordes. Regresión de cinco pruebas R13. |
| M10 | 02 | V | Progresión extremos/intermedios/AUTO y Music Theory parcial de referencia, no certificación subjetiva. |
| M11 | 02 | V | PLAY cinco modos, rate/gate/octavas, patrón editable, no arp live MIDI reactivo. |
| M12 | 02 | V | Swing exacto, rechazo de colisiones/orden y Undo. |
| M13 | 02 | V | Humanizer determinista, Generative diatónico original, límites y propuesta editable. |
| M14 | 03 | V | Captura patrones multitrack y banco privado de hasta cuatro revisiones, reutilizable por revisión/fijación SHA. Materialización Score v2; no editor no destructivo de clips persistente en .seq. |
| M15 | 03 | P | Escenas nombradas, repeticiones, silencios intermedios, revisión/Undo; estructura en vivo y silencio final explícito sin notas pendientes. |
| M16 | 03 | P | Puntos discretos volumen/PAN/FX y parámetros originales; owner antes del bloque, reset/rewind, guardado opcional, sin interpolación ni render físico. |
| M17 | 04 | P | Cuatro candidatos FX independientes ARM64, UB CRUSH corregida, controles escalares; no render/latencia/estabilidad acústica admitidos. |
| M18 | 04 | P | 9/9 fuentes fijadas, análisis de duplicidad CHORUS, DELAY, DRIVE, FREEVERB y TRIO; no activar duplicados. |
| M19 | 05 | P | 39 candidatos documentados, SCINTILLA enlace ARM64, KEYS/CS1 objetos, OBERVAVE/FM106 bloqueados hardware ISA. |
| M20 | 05 | P | Biblioteca read-only 39 filas, 10/62 operativos originales; candidatos no seleccionables. |
| M21 | 05 | B | Ampliación partes/voces no acreditada; presupuesto y benchmarks exclusivamente tablet. Límites 4/8/24 intactos. |
| M22 | 06 | B | WAV offline: separar AudioTrack del render owner, validar exclusivamente tablet y almacenamiento local; no audio generado. |
| M23 | 06 | V | MIDI SMF0/1 subset exacto TIK960; previsualización, importación protegida, export local verificado en provider de QA; no CC/tempo variable/pitchbend. |
| M24 | 06 | B | Stems/Freeze: buses compartidos y render offline aún no admitido; no fingir stems aislados. |
| M25 | 06 | P | Plantillas e instrumentos .seq sin notas; parámetros originales, no nuevo editor destructivo de samples ni bancos externos. |
| M26 | 07 | P | Parser MIDI y descubrimiento Android; servicio MIDI no publicado en framework virtual, no abrir puertos/TX real. |
| M27 | 07 | P | Learn borrador local, CC y clock lógico exactos; asignación activa, protocolo de dispositivo y sincronía externa pendientes. |
| M28 | 07 | P | BIG SCREEN V2 decoder RGB565/coverage/SYNC, F03.02 histórica; handshake TX, bancos y Bluetooth pendientes. |
| M29 | 08 | P | Score v2 local perfil nativo estricto, Live Performance transporte/mute/solo/panic; RP05 real y conexiones entre módulos/despliegue físico pendientes. |
| M30 | 09 | B | Fuera de alcance; H06 y DOCK F06 aparcada. No abrir. |
