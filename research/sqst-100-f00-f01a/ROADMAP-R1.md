# SEQTIK STUDIO 1.0 — MASTER ROADMAP R1
Referencia del propietario, 28/12/2026; Dirección, SYNC #5 [8148976204](https://github.com/josxtm/SEQTIK-ANDROID/issues/5#issuecomment-8148976204). DOTJOS único ejecutor. Coste adicional 0 €. Base: GUI R7 2789b3b4cc5640c642d416082ce8f88ab63bbb9c.

## Matriz de 30 mejoras (agrupación operativa de la directiva, no 30 funciones ya implementadas)
| ID | Fase | Entrega y puerta propia | Estado al cierre F00-F01A |
|---|---|---|---|
| M01 | 00 | Auditar R7, G01–54, APK y dependencias; aceptar físicamente placa/tablet exactas | Integridad GO; físico pendiente |
| M02 | 00 | Identidad, certificado QA persistente, prueba de actualización real | Diseño; bloqueo clave R7 efímera |
| M03 | 00 | Proteger .seq, muestras locales, import/export/migración/recuperación | Diseño; banco físico pendiente |
| M04 | 00 | Inventario de arquitectura y contratos preservados | GO documental |
| M05 | 01 | Note Ownership, colisiones y liberación segura | Diseño + diagnóstico, ejecución bloqueada |
| M06 | 01 | Transporte unificado, Clock START/STOP/CONTINUE/Panic | Diseño + diagnóstico, ejecución bloqueada |
| M07 | 01 | Project Manager, IDs/revisiones y gestión local | Diseño, implementación posterior |
| M08 | 01 | Autosave, recuperación de cierre inesperado | Diseño, implementación posterior |
| M09 | 02 | XCHORD, escalas/acordes y reutilización FM1 CHORDS | Pendiente 01 |
| M10 | 02 | Progresión con inicial/final y 0–8 intermedios; Music Assistant / FM1 MUSIC THEORY | Pendiente 01 |
| M11 | 02 | PLAY Arpeggiator UP/DOWN/UP-DOWN/ORDER/RANDOM, octavas, Rate y Gate | Pendiente 01 |
| M12 | 02 | Swing en rejilla musical sin destruir eventos | Pendiente 01 |
| M13 | 02 | Humanizer y generación determinista; semillas y Undo | Pendiente 01 |
| M14 | 03 | Patrones reutilizables; conserva Piano Roll/Drum Grid | Pendiente 02 |
| M15 | 03 | Escenas, repeticiones e intro/desarrollo/break/clímax/final | Pendiente 02 |
| M16 | 03 | Automatización de parámetros, volumen, PAN y FX | Pendiente 02 |
| M17 | 04 | CRUSH/PHASER/TREMOLO/FLANGER: uno a uno, pruebas numéricas y de coste | Pendiente admisión de código/licencia/DSP |
| M18 | 04 | CHORUS/DELAY/DRIVE/FREEVERB/TRIO: contrastar y no duplicar | Pendiente M17 |
| M19 | 05 | Evaluar 39 candidatos: SCINTILLA, CS-1, KEYS, OBERVAVE, FM-106 primero | Inventario F08, no admitidos en ARM64 |
| M20 | 05 | Biblioteca unificada de motores/presets, derechos y metadatos | Pendiente admisión individual |
| M21 | 05 | Partes/voces progresivas, sin cifras prometidas, benchmarks tablet | Pendiente M19/20 |
| M22 | 06 | Exportar WAV exclusivamente local, derivaciones conservadas en tablet | Pendiente core y autorización prueba |
| M23 | 06 | MIDI import/export exacto TIK960, datos originales aportados | Pendiente core |
| M24 | 06 | Stem Export y Freeze Track con límites reales de bus/FX | Pendiente aislamiento y medición |
| M25 | 06 | Editores de muestras propias/presets, bancos y plantillas | Pendiente protección de datos |
| M26 | 07 | USB MIDI IN/OUT, control externo, admisión y cero TX hasta autorización | Pendiente validación específica |
| M27 | 07 | Clock/MIDI Learn; matriz de entrada/salida sin bucles | Pendiente M06/M26 |
| M28 | 07 | DOCK/BIG SCREEN Connect y presets/bancos compatibles; Bluetooth separado | Pendiente M26; evidencia virtual BIG SCREEN no física |
| M29 | 08 | Universe Connect (Analyzer, Track, Chords, Theory, Studio, Optimization, Synoptik, Emulator) y Live Performance | Pendiente contratos por capacidad |
| M30 | 09 | Firmware Sound Lab experimental; sonidos locales, H06 | BLOCKED H06, F06 aparcada; no condiciona 1.0 estable |

## Orden y reglas de avance
00 → 01 (puerta física y custodia de proyectos + bloqueos críticos resueltos/documentados + autorización Dirección) → 02 → 03. 04 y 05 solo después, por candidatos y sin comprometer el núcleo; 06–08 por interfaces admitidas; 09 línea experimental independiente. Cada bloque: base, reutilización, cambios, pruebas propias y regresiones, hashes/evidencias, restricciones, commit, GO/NO-GO y siguiente bloque. Agrupar compilación por hito; jamás compilar por informe. No salto de fases sobre dependencia bloqueada.

Preservar G01–G54, icono, ambos temas, fullscreen, Piano/Drum/Grid, teclado/mixer, multiselección, traslado colectivo, clipboard, scroll y zoom, Undo/Redo, bucle inteligente, FX y VEL, 10 motores/62 presets, 4 partes/8 voces nativas compartidas y PCM24, Score v2/TIK960/Runtime y compatibilidad. Ningún cambio injustificado a DSP original; no SAMPLE/GRAIN/SLICE nativos sin autorización. Originales APK y datos intactos. Prohibido CODEXJOS, coste adicional, audio fuera de la tablet o nube, claves publicadas, flasheo, fusiones. Licencias GPL-3.0 y por fichero/recurso. Solo firmware/archivos autorizados; no motores redundantes ni .dock JieLi como .so ARM64. Referencia BIG SCREEN: [F03.02 GO virtual, no USB físico](https://github.com/josxtm/FM1-USB-MULTIBOOT-/issues/264#issuecomment-8138693470).
