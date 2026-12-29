# Matriz funcional FINAL · 30 mejoras originales
Fuente vinculante: Dirección #8168708370. Los IDs de R2 eran **técnicos** y no coincidían con los IDs funcionales originales. Se corrige el mapeo explícito, muchos-a-muchos donde corresponde. V=validación virtual del alcance descrito; I=implementado, sin validación real; P=parcial; B=bloqueado. Ninguna V implica certificación acústica/física.
| ID funcional original | Mejora | Referencias técnicas R2 (no equivalencia numérica) | FINAL | Resultado / límite |
|---|---|---|---|---|
| M01 | Arranger | M14,M15 | V | Clips persistentes/repeticiones/silencio; escenas live pendientes. |
| M02 | Automation | M16 | V | Curvas acotadas owner, Undo y compatibilidad; física pendiente. |
| M03 | Arpeggiator | M11,M06 | P | PLAY patrón editable validado virtual; arpegiador live reactivo no admitido. |
| M04 | Music Assistant | M09,M10 | V | XCHORD escalas/acordes/progresiones, método heurístico; no garantía musical subjetiva. |
| M05 | Humanizer | M13 | V | Transformación determinista y Undo virtual R1. |
| M06 | Swing | M12 | V | Desplazamiento exacto controlado/colisiones R1. |
| M07 | Generative | M13 | V | Generación determinista editable R1; no nuevos repertorios R3. |
| M08 | Preset Editor | M25,M20 | P | Parámetros/presets Felucca y plantilla; 12/3/8/0 parámetros DSP008 acotados; editor de banco avanzado pendiente. |
| M09 | Project Manager | M03,M07 | V | Guardado/recientes/copias y transacción mejorada R3. |
| M10 | Autosave | M08 | V | R12.1 recuperación repetida física reportada; regresiones focalizadas. |
| M11 | Audio Export | M22 | I | Offline WAV solo tablet; VerifiedPublish y fake bytes; audio no ejecutado. |
| M12 | MIDI Import/Export | M23 | V | SMF subset TIK960, notas/tempo fijo, SAF; no CC/tempo variable/FX. |
| M13 | Sample Editor | M25,M03 | P | Trim no destructivo, identidad de pista y SHA releídos; no edición avanzada ni sonido probado. |
| M14 | MIDI Learn | M27 | P | Learn local activo R2, MIDI Link R3 conserva origen; hardware no admitido. |
| M15 | FM1 Connect | M26,M27,M28 | P | MIDI IN/OUT adaptador Android fake, discovery real pendiente. |
| M16 | Native Synth Expansion | M19,M20 | P | Cuatro proveedores DSP008 seleccionables sin audio; identidad, parámetros y rutas verificadas. KEYS/CS1/SCINTILLA previos no admitidos. |
| M17 | Polyphony Expansion | M21 | B | Límites 4/8/24 intactos; falta benchmark real. |
| M18 | Freeze Track | M24 | B | Contrato de receipt/restore fake, gate cerrado por buses y timing. |
| M19 | Stem Export | M24 | B | Topology dry/coverage fake; aislamiento shared bus no demostrado. |
| M20 | Live Performance | M29,M06 | P | Controles internos transporte/mute/solo/panic; MIDI físico/live externo pendiente. |
| M21 | Firmware Sound Lab | M30 | B | H06/F09 aparcados; no extracción ni emulador. |
| M22 | DOCK Native Lab | M19 | P | CS1/KEYS código y JNI control aislados; no ejecución acústica, fuentes SCINTILLA no admitidas. |
| M23 | DOCK FX Library | M17,M18 | P | Cuatro FX candidatos, gate acústico cerrado, comparativa deduplicada. |
| M24 | Instrument Library | M20,M25 | P | 10 motores / 62 presets Felucca intactos, cuatro INIT candidatos separados y seleccionables en modo sellado; no son presets fábrica. |
| M25 | DOCK Connect | M28,M26 | P | Adaptadores/protocolos candidatos, sin transferencia hardware ni bancos compatibles. |
| M26 | Sound Bank Manager | M20,M25,M03 | P | Plantillas propias y referencias locales; no importación masiva ni bancos de firmware. |
| M27 | Music Analyzer Connect | M29 | B | RP05 real y contrato de admisión pendientes; no conectar. |
| M28 | QA & Compatibility | M01,M02,M03,M04 | P | Regresiones focalizadas y controles de diagnóstico; staging y certificado público acreditados. Firma APK, ART real y prueba física pendientes. |
| M29 | Note Ownership | M05,M06 | V | P0 y origen MIDI; cuatro contextos lógicos DSP008, identidad y liberación verificadas sin audio. |
| M30 | BIG SCREEN Connect | M28 | P | HELLO/INFO/RECT/SYNC/timeout fake R2; USB RX/TX real pendiente. |

Estados: V=10, I=1, P=14, B=5. No comparar directamente con 15V/1I/11P/3B de la matriz técnica R2.

No se cambia un estado P/B sin evidencia adicional. V virtual = 10, I = 1, P = 14, B = 5; no representan 30/30 ni una certificación.
