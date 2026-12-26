# Informe técnico · SQST-CJ-001

## F01 · selección

R1 980eac4 y plan #7 en main 0ac3259. SYNC #5 ACK 8082285660 y H01 8082313028. inventory.txt fija las referencias observadas, incluidas las ramas que divergen.

- Android #6 a1a034d, TIK #9 histórico 4069d9e8c2891c870e197dcf307b801999ab51c8 y router #12 son antecedentes. Recomiendo integration/gui2-prealpha2 8186d2151d834e1224e1138d2af5b98001383902. Desciende de I06C y del almacén Android. Incluye shell Compose, Piano Roll táctil (mismo archivo que 1fa69c9, historial divergente), SmartScale, ProjectJson, ProjectStore y núcleo de captura. CI 48780664643 success según auditoría DOTJOS en #5. Es una candidata en borrador. #45 añade navegación, herramientas y pruebas en siete archivos, con QA pendiente. No incorporar automáticamente la rama RX f918eb1 ni SMF 442ed06. SmfExport consume intervalos finitos RenderedNote y tempo en microsegundos por negra. Requiere renderizar playheads y resolver cambios de tempo, rutas, fracciones y pérdidas explícitas antes de exportar.
- Kotlin/Compose minSdk 31, target/compile 35. Mantener PianoRollScreen y EditorViewModel con edición de altura sin cuantización temporal implícita. SmartScale.nearest como edición con previsualización y undo. ProjectFilesViewModel documenta tempo fijo 120, insuficiente para restaurar mapas. ProjectStore ofrece save/load/loadBackup e inspección acotada. Router.attach, alias y rearm pertenecen a la sesión, nunca al fichero.
- HTML recomendado #59 b65a6e7 V0.3. Inspección de evidence/track-studio.html, src/studio.js, admission.js y tests/v03.cjs. Snapshot congelado, selección inicial midi-3 y cursor 5760, IDs de nota locales a pista, mezcla aparte. #60 y #61 siguen en borrador. El piloto añade escenario y preflight de procedencia, sin autorización RP05. No se cargaron observaciones reales.
- RP01 7366ca8ea87b704603ef0763cb8ad879f2b0a073. V0.4 205dd3b, directorio transfer-v4, añade diario y recibo ligados al plan de siete perfiles. Invalidar al editar. Separar TRANSFER de MIDI en vivo. E2E e330213 transfer-e2e documenta el mismo SHA HTML 691d0b4d4a21ee6de1ff217de883ef3acec82ecc5afce9fb005d1b871a4ae449 y Felucca 1.8.4. Evidencia histórica de laboratorio, sin inferir streaming Android.

## F02 · contrato y compatibilidad

Proyecto v1 a 960 PPQN. Tick racional exacto TIK, negras = tick / 960. BPM decimal como cadena, mapas indexados por tick. Nota identificada por patrón e ID. Los clips vinculan pista y patrón. Playheads conservan fase, velocidad relativa, dirección y puerta. InstrumentRef separa instancia y preset de versión/hash de firmware. SnapshotRef vincula estado con instancia, formato y hash. Core.kt reserva percusión, automatización, arreglo y referencias. El perfil ejecutable no serializa extensiones que ProjectJson v1 no puede recuperar.

1. ProjectJson.decode y encode originales validan v1. Solo laboratorio sqst-synthetic-, frase única de 1 a 8 compases 4/4, un canal común, 1 a 4 cabezales, hasta ocho rutas lógicas. Se proyecta el patrón crudo sin aplicar transposición ni disparos de los cabezales. Pista y nombre toman el ID de frase.
2. Vista seqtik.track-studio v1 MIDI de una pista, 48000 como metadato sintético, sin audio. El original acompaña siempre a la vista. analysis.revision liga el JSON nativo canónico por SHA-256. Detecta desfase, no autentica al remitente. Mantener el original inmutable para rollback byte a byte. La reexportación normaliza formato JSON.
3. Volver solo con cambios de notas. Se reconstruye y compara el árbol completo, rechazando campos extra, claves duplicadas, cambios de tipo, PPQN, límites, metadatos o acompañante. Fracciones se conservan en fase. Intervalos no enteros se rechazan. Sin sidecar no se importa. El snapshot histórico TS02 completo con 491520 ticks, varios tempi, assets y confidence excede el perfil. No recortar ni descartar información. El JSON reducido no es un HTML ejecutable. El visor #59 tiene supuestos de longitud y pistas que requieren revisión en F04.
4. Pruebas JVM de tik-core y seis casos BridgeTest cubren fixtures sintéticos, ida/vuelta, edición y rollback, entradas inválidas, incompatibilidades y revisión obsoleta. Incluyen regresiones ProjectJsonTest y ProjectStoreTest. Proyectos privados o históricos de usuario NOT_TESTED. Sin migración general ni escritura en librería.

## Propuesta Android y capacidades

Compose mantiene transporte y selección al navegar entre secuenciador, Piano Roll, Drum, acordes, Track, mezcla, instrumentos, proyectos y transferencia. Un repositorio Kotlin es autoridad. Serializar comandos con versión, ID, revisión base y carga acotada. Validar origen, tipos, IDs, límites y revisión, aplicar en copia, persistir por reemplazo atómico con copia anterior, confirmar revisión y difundir diff. Conflicto devuelve revisión vigente. Undo crea nueva revisión. Recuperar último estado válido tras recrear WebView.

WebViewAssetLoader en origen HTTPS local único con lista cerrada de recursos empaquetados. Bloquear red, navegación externa, ventanas, permisos, file/content y contenido mixto. CSP sin conexiones, scripts con hash. WebMessageListener solo origen exacto y marco principal. Sin puente genérico, archivos ni acceso a MIDI. Si faltan capacidades, desactivar módulo. Verificar tráfico cero, reinicio y accesibilidad antes de aceptar.

TIK y un solo router. Convertir del mapa a frames absolutos con residuo racional acumulado, sin reloj JS. Factory.open negocia presupuesto e identidad. Una sesión por instancia, capacidades explícitas y fallo si no soportada. Eventos ordenados en [0,frames), PCM intercalado preasignado, sin disco ni bloqueo en callback. Limitar suma antes de salida, registrar underruns. Panic al parar, cerrar recursos, validar identidad y hash antes de restore. No hay backend implementado.

## Incidencias y decisión

- CJ01 Gradle bloqueado al descargar 8.11.1. Alternativa directa JVM con dependencias fijadas en deps.sh. Android, WebView y SMF NOT_TESTED.
- CJ02 Perfil parcial. Faltan arreglos multipista, mapas variables, procedencia avanzada y validación de interfaz. Mantener RP05 cerrado.
- CJ03 H02 8082343452 y H03 8082350196 de DOTJAV recibidos. Compatibilidad conceptual condicionada. E2E no demuestra open/render en tiempo real, offsets, snapshots ni coste móvil. Los cuatro procesos históricos no prueban mezcla en una DAW.
- CJ04 La prueba editAndRollback detectó que se comparaba el hash editado con el de partida. Corregido usando la revisión base en la validación y regenerando revisión al exportar. staleCompanion cubre cambios externos de cabezales.

## H03 · revisión de Session

Admission identifica backend y revisión con hash, tipo de imagen, perfil y generación. Denegar perfiles sin evidencia o presupuesto, priorizar sistema completo ARM64/JNI y estudiar WASM aislado. APP_WASM no sustituye automáticamente a FWSC. Format.hz racional distingue los 44118 de E2E de 44100 nominales. Exigir conversión explícita si la mezcla usa otra tasa. Un maestro TIK, host e interno mutuamente excluyentes por perfil. RenderReport se reutiliza por bloque y solo validFrames son consumibles. Salida maestra estéreo por instancia. Ningún stem implícito.

QUEUED no asegura precisión de frame. Sin FRAME_OFFSET rechazar programación exacta. Ante FULL registrar descarte, detener admisión, cancelar notas y recuperar fuera del callback. Cancelar y esperar terminación antes de cerrar, invalidar generación. Presets y snapshots opcionales. Restaurar solo en reposo verificando huella y relectura, nueva generación obligatoria. Flash parcial no equivale a RAM. Propuesta de interfaz, sin medición de backend.

**NO GO F04** hasta auditoría conjunta, licencias, prueba admisible ARM64, seguridad, sincronía y PCM. Sin autorización de integración, firmware, TX o merge.
