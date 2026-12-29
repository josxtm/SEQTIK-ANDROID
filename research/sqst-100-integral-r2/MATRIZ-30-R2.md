# Matriz original M01–M30 · SQST 1.0 integral R2
Mapeo explícito 1:1: ID original del roadmap maestro → ID de matriz integral R1 → ID vigente. V = validado virtual; I = implementado sin validación física/funcional completa; P = parcial; B = bloqueado/diferido. Los históricos no se cuentan como pruebas R2.
| ID original | ID R1 | ID R2 | Fase | Mejora original | Estado R1→R2 | Evidencia y límite |
|---|---|---|---|---|---|---|
| M01 | M01 | M01 | 00 | Auditar R7, G01–54, APK y dependencias; aceptar físicamente placa/tablet exactas | V → V | R7 comprobación física rápida Jose; R13 GO virtual, no nueva aceptación física. (heredado R1; no nueva auditoría). |
| M02 | M02 | M02 | 00 | Identidad, certificado QA persistente, prueba de actualización real | P → P | Firmante definitivo custodiado; Jose decidió QA independiente R7/R8/etc. No actualización firmada ni APK nueva; decisión definitiva pendiente. (heredado R1; no nueva auditoría). |
| M03 | M03 | M03 | 00 | Proteger .seq, muestras locales, import/export/migración/recuperación | V → V | R10 copias, SAF y recuperación, R12.1 recuperación repetida confirmada físicamente; nuevos formatos locales con pruebas de proveedor simulado. (heredado R1; no nueva auditoría). |
| M04 | M04 | M04 | 00 | Inventario de arquitectura y contratos preservados | V → V | Arquitectura, Score v2, TIK960, Runtime y pins preservados. (heredado R1; no nueva auditoría). |
| M05 | M05 | M05 | 01 | Note Ownership, colisiones y liberación segura | V → V | Note Ownership R11, cuatro P0 4/4 revalidados. (heredado R1; no nueva auditoría). |
| M06 | M06 | M06 | 01 | Transporte unificado, Clock START/STOP/CONTINUE/Panic | P → P | Transporte, Panic y reloj lógico 24PPQN; reloj MIDI físico y audio externo pendientes. (heredado R1; no nueva auditoría). |
| M07 | M07 | M07 | 01 | Project Manager, IDs/revisiones y gestión local | V → V | Project Manager R12, recientes y guardado local; sin migración del propietario. (heredado R1; no nueva auditoría). |
| M08 | M08 | M08 | 01 | Autosave, recuperación de cierre inesperado | V → V | Autosave R12.1, recuperación repetida confirmada y regresión virtual. (heredado R1; no nueva auditoría). |
| M09 | M09 | M09 | 02 | XCHORD, escalas/acordes y reutilización FM1 CHORDS | V → V | XCHORD R13, escalas y acordes. Regresión de cinco pruebas R13. (heredado R1; no nueva auditoría). |
| M10 | M10 | M10 | 02 | Progresión con inicial/final y 0–8 intermedios; Music Assistant / FM1 MUSIC THEORY | V → V | Progresión extremos/intermedios/AUTO y Music Theory parcial de referencia, no certificación subjetiva. (heredado R1; no nueva auditoría). |
| M11 | M11 | M11 | 02 | PLAY Arpeggiator UP/DOWN/UP-DOWN/ORDER/RANDOM, octavas, Rate y Gate | V → V | PLAY cinco modos, rate/gate/octavas, patrón editable, no arp live MIDI reactivo. (heredado R1; no nueva auditoría). |
| M12 | M12 | M12 | 02 | Swing en rejilla musical sin destruir eventos | V → V | Swing exacto, rechazo de colisiones/orden y Undo. (heredado R1; no nueva auditoría). |
| M13 | M13 | M13 | 02 | Humanizer y generación determinista; semillas y Undo | V → V | Humanizer determinista, Generative diatónico original, límites y propuesta editable. (heredado R1; no nueva auditoría). |
| M14 | M14 | M14 | 03 | Patrones reutilizables; conserva Piano Roll/Drum Grid | V → V | A: clips/patrones persistentes opcionales .seq, proyección no destructiva, guardado/Undo, bancos R1. Edición base preservada. |
| M15 | M15 | M15 | 03 | Escenas, repeticiones e intro/desarrollo/break/clímax/final | P → V | A: escenas/repeticiones persistentes, silencios finales en duración. Cambios en vivo quedan para M29. |
| M16 | M16 | M16 | 03 | Automatización de parámetros, volumen, PAN y FX | P → V | A: curvas lineales opcionales, owner por bloque, límites; solo parámetros admitidos. Escucha física pendiente. |
| M17 | M17 | M17 | 04 | CRUSH/PHASER/TREMOLO/FLANGER: uno a uno, pruebas numéricas y de coste | P → P | B: cuatro FX candidatos JNI ARM64 aislados, 9/9 controles fake; no selección ni render acústico. |
| M18 | M18 | M18 | 04 | CHORUS/DELAY/DRIVE/FREEVERB/TRIO: contrastar y no duplicar | P → P | B: comparación R1/F08; conservar FX originales y evitar duplicar CHORUS, DELAY, DRIVE, FREEVERB y TRIO. |
| M19 | M19 | M19 | 05 | Evaluar 39 candidatos: SCINTILLA, CS-1, KEYS, OBERVAVE, FM-106 primero | P → P | C: SCINTILLA/KEYS ARM64 enlazados con estados separados, 2/2 control-only; CS-1 global; OBERVAVE/FM106 JieLi. No nuevos motores admitidos. |
| M20 | M20 | M20 | 05 | Biblioteca unificada de motores/presets, derechos y metadatos | P → P | C/E: catálogo 39 documentado, estados de candidatos actualizados; 10/62 originales y no seleccionables. |
| M21 | M21 | M21 | 05 | Partes/voces progresivas, sin cifras prometidas, benchmarks tablet | B → B | Ampliación partes/voces no acreditada; presupuesto y benchmarks exclusivamente tablet. Límites 4/8/24 intactos. (heredado R1; no nueva auditoría). |
| M22 | M22 | M22 | 06 | Exportar WAV exclusivamente local, derivaciones conservadas en tablet | B → I | D: ruta local offline PCM16 transaccional, controles neutrales y gate tablet; nunca render ejecutado, validar SAF real. |
| M23 | M23 | M23 | 06 | MIDI import/export exacto TIK960, datos originales aportados | V → V | MIDI SMF0/1 subset exacto TIK960; previsualización, importación protegida, export local verificado en provider de QA; no CC/tempo variable/pitchbend. (heredado R1; no nueva auditoría). |
| M24 | M24 | M24 | 06 | Stem Export y Freeze Track con límites reales de bus/FX | B → B | D: STEMS/FREEZE pendientes de buses aislados, equivalencia y restauración real; no activar. |
| M25 | M25 | M25 | 06 | Editores de muestras propias/presets, bancos y plantillas | P → P | D: trim por frames no destructivo y SHA original, metadata/rollback; editor/bancos avanzados pendientes. |
| M26 | M26 | M26 | 07 | USB MIDI IN/OUT, control externo, admisión y cero TX hasta autorización | P → P | E: sesión lógica injectable y RX parser; USB físico y servicio real no disponibles. No puertos abiertos. |
| M27 | M27 | M27 | 07 | Clock/MIDI Learn; matriz de entrada/salida sin bucles | P → P | E: Learn activo local, CC y clock lógico bidireccional separado; 24 pulsos/negra; sin sincronización física. |
| M28 | M28 | M28 | 07 | DOCK/BIG SCREEN Connect y presets/bancos compatibles; Bluetooth separado | P → P | E: HELLO full, heartbeat, INFO, RECT/SYNC, timeout y reconexión lógica; sin USB/Bluetooth y bancos bloqueados. |
| M29 | M29 | M29 | 08 | Universe Connect (Analyzer, Track, Chords, Theory, Studio, Optimization, Synoptik, Emulator) y Live Performance | P → P | E: contratos R1 y adaptador lógico, Live Performance sin dispositivo; RP05 real y servicios externos siguen bloqueados. |
| M30 | M30 | M30 | 09 | Firmware Sound Lab experimental; sonidos locales, H06 | B → B | Fuera de alcance; H06 y DOCK F06 aparcada. No abrir. (heredado R1; no nueva auditoría). |

Estados R2: V=15, I=1, P=11, B=3. No equivalen a aceptación de producto ni porcentajes.
