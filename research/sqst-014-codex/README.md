# SQST-014-R4 · Sound Lab ARM64

Base `c93679da24115897284e16b71257e5f6dcc099be`. Instalación independiente `org.mwave.seqtik.soundlab.r4`. Consultar [protocolo del propietario](PROTOCOLO.md) y [huella del APK](SEQTIK-SOUND-LAB-R4-arm64.apk.sha256).

La ruta fija estaba en la selección y en el contrato de acceso. R4 acepta cualquier árbol de la memoria interna primaria que Android permita conceder mediante SAF. Valida el proveedor de almacenamiento del sistema, el volumen, los permisos persistentes y la capacidad de crear documentos. La ruta seleccionada se guarda en preferencias privadas y se envía al proceso de trabajo en cada operación. El índice y el diario se separan por destino. Cambiar requiere estar en reposo. No se migran datos.

El parche local de compilación modifica únicamente la validación del árbol en la copia de SoundContract. No modifica las fuentes compartidas, el motor nativo, el audio ni los parámetros de extracción. Los APK anteriores conservan sus huellas.

## Reproducción técnica

Con JDK 21, SDK 36, Build Tools 35.0.0, GNU patch, zip, unzip y readelf, definir SDK, KEYSTORE y STOREPASS para la firma local. Ejecutar `bash build.sh`. Otra clave producirá otra firma y huella. Para las pruebas, preparar dependencias con `gradle -p test deps` y definir ROBO_SDK como el directorio de android-all-16-robolectric-13921718.jar. Ejecutar `bash test.sh`. Las evidencias de esta versión están en [evidence/r4](evidence/r4/). Los registros de versiones anteriores son históricos.

## Resultado virtual

Pasaron las siete pruebas con Robolectric API 36 y proveedor SAF simulado. Cubren la selección de árboles, incluido Documents/SEQTIK PCM, el rechazo de destinos externos, el cambio y la recuperación del diario tras recrear la actividad, la cancelación y los errores de acceso, la revocación y nueva autorización, el bloqueo durante un trabajo y la escritura con relectura y reindexación de JSON neutro. Pasaron los controles del paquete, alineación y firma v3, incluido el rechazo de una copia alterada.

No se ejecutó el firmware ni se generaron sonidos. Quedan sin validar físicamente el selector del fabricante, la creación de carpetas en él y la persistencia tras reiniciar la tablet.
