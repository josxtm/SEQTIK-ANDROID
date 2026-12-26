# SEQTIK Studio · SQST-008

Selector documental de instrumentos y sonidos para proyectos y pistas. El [HTML autónomo](preview.html) incluye todo el código y los datos del prototipo. Guárdalo y ábrelo con un navegador moderno que permita ejecutar HTML local, Web Crypto e IndexedDB. La pantalla funciona con teclado y tacto. En navegadores que impidan IndexedDB se conserva la consulta y se muestra el estado de la persistencia.

1. Elige proyecto y pista. Ambos proyectos de prueba proceden de los fixtures sintéticos Score v2 de #65.
2. Busca por instrumento, sonido o etiqueta, filtra por familia o favoritos y selecciona una ficha. La selección por ID muestra versión, SHA cuando consta, derechos, procedencia y bloqueos.
3. Edita favoritos y etiquetas. «Añadir referencia de pista» guarda explícitamente una referencia a la revisión y pista seleccionadas. «Restaurar revisión anterior» crea una revisión nueva desde la última copia de respaldo válida.
4. Si necesitas cambiar el catálogo, abre «Catálogo local», selecciona un JSON compatible e introduce el SHA-256 recibido de una fuente de confianza independiente. Un error conserva la vista actual. Cada digest tiene su propio sidecar.

El prototipo mantiene F04 en **NO GO**. La selección siempre devuelve `PREVIEW_ONLY`, `BLOCKED_FOR_SELECTION` y `confidence: null`. La revisión de aplicación a Score, admisión de ejecución, extracción y escucha pertenecen a los gates futuros.

## Contratos

| Bloque | Implementación |
|---|---|
| A · Catálogo | `CatalogProjection` verifica los bytes contra un pin externo antes de decodificar. Valida UTF-8, tamaño, profundidad, claves duplicadas y esquema cerrado. Distingue versión, autor/ID upstream, clase y SHA. Separa fichas parciales, conserva conflictos de huellas y rechaza colisiones exactas. Evidencia por revisión, función y ámbito. Derechos separados para código, firmware, bancos y patch. |
| B · Selección | `projectView` toma únicamente la identidad revisada de Score/Lane/Voice #65. `inspectSelection` verifica revisión, pista, digest y asociación de sonido. Cambiar proyecto, pista o catálogo invalida la selección pendiente. Los filtros y el orden operan sobre una vista. Una referencia guarda los IDs y la revisión como metadato local. |
| C · Metadatos | `SoundMetadata` vincula cada entrada a firmware y sonido cualificados. `SoundStoreAdapter` conserva actual y anterior en una transacción IndexedDB. Escritura por comparación de revisión y estado previo, sellado SHA-256 y relectura. Dos pestañas con la misma revisión compiten por una sola escritura. La recuperación de datos corruptos es explícita. Los campos patch y snapshot permanecen nulos hasta su acreditación. |
| D · Interfaz | Un solo HTML generado desde los mismos módulos de A–C. Controles de al menos 46 px, resultados y detalle con desplazamiento propio, filtros y acciones táctiles, texto de datos insertado como texto literal. CSP con conexiones deshabilitadas. |

El [manifiesto de fuentes](source-pins.json) incluye revisiones, archivos de origen y SHA-256 comprobables. La publicación fijada de Knowledge es un snapshot de esquema 1 compatible con su contrato v2. La vista conserva las identidades de la fuente y el alcance de sus fichas. Los perfiles de Emulator Lab sustentan referencias a sujetos FWSC o APP_WASM y evidencias históricas. TRANSFER se presenta como referencia de perfil y portabilidad. El historial de #65 y la separación preparación/escritura de TRANSFER orientan la transacción del sidecar, junto con pin y relectura de STORAGE. El diseño de selección por pista e ID sigue TRACK STUDIO. CHORDS y las operaciones CHORD/ARP se mantienen como dependencias de referencia del motor existente, fuera de la vista documental. La ejecución sigue bajo Runtime/Negotiated y sus gates. [Contrato SQST-007](https://github.com/josxtm/SEQTIK-ANDROID/blob/5d983dfb446d956703f047c0202c7d647032193f/research/sqst-007-djos/README.md)

La proyección inicial ofrece **16 fichas de firmware/perfil y 12 fichas sonoras documentales**. Incluye la huella FWSC de Felucca 1.8.4 y fichas de fuente para Melodee y JIANT. BRASS conserva su etiqueta original. La identificación de violín, viola, clarinete, saxofón y trompeta exacta sigue pendiente. Los bancos CZ-1 y Sequential Prophet de Melodee figuran con derechos restringidos. El informe público #66 certifica el recuento documental de 33 filas y describe el delta, pero el inventario exacto está en su expediente privado. Ese inventario no pudo releerse en este entorno. El catálogo inicial usa únicamente etiquetas recuperables de las fuentes fijadas y admite una proyección completa mediante importación verificada cuando se disponga del inventario autorizado. [Informes #64 y #66](https://github.com/josxtm/SEQTIK-ANDROID/blob/bacbf3814ec29d29a88e6cbe94ed96fc069bb406/docs/seqtik-studio/SQST-DJ-002-F03-R1.md)

## Resultados

| Gate | Resultado observado |
|---|---|
| A–C · Modelo JavaScript | **PASS · 44/44** pruebas nuevas en Node 24.22.3. Integridad, pares de identidad, validación de esquema, derechos, filtros, selección obsoleta, aislamiento, metadata, conflicto concurrente, corrupción, rollback y ENOSPC inyectado. |
| A · Fuentes | **PASS · 15/15** archivos releídos por Git y cotejados con el pin. También coinciden las relaciones Knowledge, huellas #233, IDs TRANSFER y bytes de los dos fixtures de #65. |
| A · Inventario exacto #66 | **BLOCKED**. El extractor Dropbox tiene un límite de 5 MiB frente a 5.847.573 bytes del original. La descarga autorizada devolvió HTTP 403. El índice de archivos vinculado a la página privada tampoco devolvió ese ZIP. |
| D · Chromium 156 | **PASS · 8/8** pruebas nuevas con la red deshabilitada y el documento servido en memoria mediante la intercepción de Playwright. Cero peticiones de subrecursos en la matriz visual y cero errores JS. Viewports 1024×768, 1440×900, 1920×1200 y 820×1180. IndexedDB real con recarga, conflicto de pestañas y recuperación. Importación con pin erróneo y etiquetas de inyección literal verificadas. |
| D · Apertura directa `file://` | **BLOCKED**. Chromium administrado devuelve `ERR_BLOCKED_BY_ADMINISTRATOR`. La prueba queda disponible para un navegador que permita ese esquema. |
| Tablet / iPad físico | **NOT_EXECUTED**. Tacto y tamaños simulados en Chromium. Safari/iPadOS físico pendiente. |
| APK H16, Kotlin/Gradle y motores | **NOT_EXECUTED**. Los cuatro bloques se entregan en JavaScript fuera de Android. El delta se limita a este directorio. H16 conserva el pin publicado `37aa66adc047409cbd83d1c1e020f481463b7b9bc1db9121e4d9c7b03619ec51`. |

[Captura del prototipo en 1920×1200](evidence/preview-1920x1200.png) · [SHA256SUMS](SHA256SUMS)

## Reproducción

Desde `research/catalog-selector` y con Node moderno, Chromium y Playwright disponibles:

```sh
node build-preview.mjs --check
node --test contracts.test.mjs
node verify-sources.mjs /ruta/al/repositorio/FM1-USB-MULTIBOOT-
node --test preview.test.mjs
sha256sum -c SHA256SUMS
```

`verify-sources.mjs` utiliza objetos Git locales de las dos fuentes y comprueba los pines de los archivos originales. Para las pruebas de navegador se puede configurar `PLAYWRIGHT_MODULE` y `CHROMIUM_PATH`. La matriz carga el mismo documento fuera de red, con origen de loopback interceptado. La prueba separada de `file://` informa del bloqueo por política si se aplica. Coste adicional 0 €.
