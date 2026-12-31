# SQST-CORE-EXPANSION-001 — DOTJOS
Base exacta HYBRID GUI R2: 0866d11461fb6d2829b4efe70c96db2f1a6a9b86. Directiva SYNC #8240413952. Dictamen **GO experimental parcial de capacidad lógica; NO-GO ampliación acústica multiinstancia**. No constituye aceptación de 128 voces o del proyecto musical real NEON CIRCUIT.
 
| Requisito | Resultado y alcance |
|---|---|
| 128 pistas, 2048 compases, 1 millón de alturas de nota | PASS host: 128/2048/1.000.000; .seq v3 14.703.959 bytes; ZIP 3.318.645 bytes, restauración byte a byte; v2 histórico conserva serialización. |
| 1024 patrones, 512 escenas, 256 repeticiones | PASS host, combinaciones sujetas al horizonte y límite de eventos; no promesa de todos los máximos a la vez. |
| Score v2 / TIK960 | Contrato legado intacto; ruta extendida exacta entero, diferencial 30/31/96/120/126/137/299/300 BPM. .seq v3 almacena chunks base64 acotados, sin alterar notas; versiones anteriores no abren v3, usar v2 para formatos compatibles. |
| >5 minutos | PASS virtual 168 compases a 126 BPM = 320 s, 110.940 bloques recorridos con transporte/ownership y sink sin audio. Proyecto sintético de 12 pistas (8 rutas audibles, otras cuatro silenciadas explícitamente). Todas 12 requeridas simultáneamente: rechazo explícito, no reducción oculta. NEON CIRCUIT original no entregado ni ejecutado. |
| Rendimiento | Host Linux: recorrido de eventos 72,362 ms, operación millón de notas 6,529 s, proceso completo 7,520 s, RSS pico 758.544 KiB (JVM Xmx1200m, no tablet); no equivale a rendimiento Android. Índice de intervalo para dibujo/selección, resumen visual acotado y selector paginado; historial acotado. |
| Felucca multiinstancia / 64 rutas / 128 voces / 64 DSP | NO-GO: JNI estática original sin handles, DSP008 nativo MAX_TRACKS=4. Ruta física actual 4 partes/8 voces compartidas, 4 contextos DSP008 (cuotas 1/6/5/8), PCM24. Preservadas; no se falsean capacidades. |
| 1 millón de notas durante PLAY | NO-GO como capacidad acústica: límite planificador 100.000 alturas admitidas y 512 eventos/bloque, además de cuotas físicas. Almacenamiento y edición lógica distintos de reproducción. |
| GUI HYBRID y compatibilidad | Pruebas JVM/controles de geometría, sin ART ni MotionEvent; verificación física pendiente. 14 motores/66 sonidos y biblioteca DSP byte idéntica. |
| MIDI | Rutas internas separadas 1–128; MIDI externo/SMF histórico conserva límite. Importador MIDI multipista y mejoras 2.0 fuera del alcance. |

## Regresiones
RED original: horizonte antiguo falla. 34 controles nuevos y 941 de regresión host (975 total, no contar repeticiones), incluyendo ajuste de prueba histórica de Pad: índice 99 antes inválido, ahora permitido, 128 inválido; se conserva log de fallo original y se añade caso positivo. Verificación DEX/firma aparte. No se generó audio ni WAV. No se intervinieron proyectos del propietario.

## Siguiente puerta técnica (no admitida)
Stock `NativeSynth` exporta boot/select/ready/noteOn/noteOff/render0/release/close sin handle de instancia, `voices` es global. No basta elevar constantes ni llamar dos veces boot. DSP008 `track_bridge.h` fija MAX_TRACKS=4; DLL/ELF y rutas Java deben acordar capacidad efectiva. Hace falta recuperar/compilar la revisión exacta de síntesis con contexto opaco de propiedad aislada por instancia, validación de parámetros y estado global (tablas, efectos, allocadores, callbacks), una sola generación de transporte y mezcla por bloque. Mantener STOP/Panic por contexto y refcounts por (generación,origen,ruta,nota); admisión atómica del acorde y de proyecto. Los perfiles 4/8 → 8/16 → 16/32 → 32/64 → 64/128 y DSP 4→64 solo se habilitarán tras evidencia real de T60: p99 < plazo 128/44100 s con margen, underruns, RSS/PSS, clipping y presión/rechazos, estabilidad >5 minutos, sin voces colgadas. Si un perfil falla conservar el inmediatamente acreditado. No hay NDK admitido ni ejecución ARM64/ART para esa campaña en este entorno. No modificar bibliotecas originales ni samples.

## Prueba física breve
Instalar APK experimental independiente sin desinstalar HYBRID R2. Crear/probar pista alta, navegar y editar a partir de compás 33, guardar/reabrir proyecto v3, verificar recuperación/Undo, probar proyecto de >5 minutos con rutas admitidas. Probar límite con 5+ rutas Felucca audibles verificando mensaje, Mute/Solo explícito, STOP/Panic. Observar Recursos. No realizar prueba acústica masiva ni afirmar rendimiento real hasta validación en T60 Pro.

## APK experimental única
SEQTIK-STUDIO-CORE-EXPANSION-QA1-arm64.apk, 2.137.492 bytes, SHA256 72b010bc9d12236ccd013b93ceae4b9d61063bd499a98965c7e4212878b9aca4. DEX 2de916b4ea26f37ae6723cd2bf00b0d4d3891cdd07df00db16d058babcae8a02. Certificado experimental 396ff47af14129125fbc352b20b9425150e5ad0aed46fd9520b1dc986ddc2a08, v3; org.mwave.seqtik.studio.coreqa1 / 10012 / 1.0-core.qa1, ARM64 SDK31–36, alineación 16 KiB, sin permisos/backup, CRC 43/43; 15 controles adicionales del diagnóstico instalado por host (990 en total). Comparación APK: únicamente DEX, manifiesto, resources.arsc y metadatos de firma cambiaron; las dos bibliotecas originales y todos los recursos restantes exactos. No es firmado F00C, no requiere Termux ni desinstalar R2.
