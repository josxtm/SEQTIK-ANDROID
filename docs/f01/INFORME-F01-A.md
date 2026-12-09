# Informe F01-A

## Alcance implementado

Base Android nativa Kotlin y Jetpack Compose, icono oficial de F00 con launcher adaptativo y legacy, interfaz responsive CONNECT y ayuda contextual. MIDI Probe incluye enumeración USB, escaneo y apertura BLE-MIDI, permisos Nearby Devices, selección de dispositivo/puerto/canal, C4, Note On/Off, PANIC, monitor TX/RX y cierre seguro de recursos. La UI, el transporte y el diagnóstico tienen responsabilidades separadas.

La rama de implementación es `feature/f01-android-midi-probe`. El identificador provisional es `org.mwave.seqtik.probe`, con minSdk 31 y targetSdk 35. Las decisiones completas están en `DECISIONES.md`.

## Evidencia F00

- Archivo de referencia `SEQTIK-F00-v1.0.zip`, 1.864.723 bytes.
- SHA-256 `27061d942c99e70c9e635316099bed1de17b0e42301a1b376e491651add79df4`.
- CRC correcto y 11 de 11 huellas internas correctas.
- Icono oficial preservado con SHA-256 `45167b3d8c45a91771ed60886ee14b7071b961ff680fd32f0abab2fd7f620ebd`.
- Lectura de todos los documentos y referencias, inspección de las imágenes y consulta de PR #2 y #3.

## Validación

El 9 de diciembre de 2026 se ejecutaron localmente `:probe-core:test :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest` con resultado BUILD SUCCESSFUL. Las 10 pruebas JVM pasaron con cero fallos, errores u omisiones. La APK de aplicación y la de instrumentación se ensamblaron. `apksigner verify` verificó la firma debug v2 y `aapt dump badging` confirmó paquete, versión 0.1.0-f01, minSdk 31 y targetSdk 35.

Lint terminó con cero errores y seis avisos sobre reglas de extracción de datos, calificador v26, forma del fallback legacy, icono monocromo, duplicación deliberada del PNG original y recomendación KTX. El original y los recursos de icono coinciden por SHA-256. La ejecución remota 48211556183, sobre 8fd0c69b4e5ba3a823030421abd9be33d5b87ee6, verificó build, tests JVM y lint con conclusión success. Su job API 35 también terminó con success e incluyó capturas. Las cuatro pruebas en API 31 ya habían pasado en 48210397870; la ejecución completa posterior sigue en comprobación al cerrar esta revisión documental.

Los artefactos de CI incluyen APK, SHA256SUMS, COMMIT.txt, verificación de firma, resultados JUnit, lint y evidencias de emulador. La entrega vigente, con SHA de fuente, SHA-256 de APK y ejecución exacta, se registra en la [PR #6](https://github.com/josxtm/SEQTIK-ANDROID/pull/6) y en [SYNC #5](https://github.com/josxtm/SEQTIK-ANDROID/issues/5). Se mantienen las evidencias históricas sin atribuirles validación de cambios posteriores.

### Cobertura de la matriz de DOTJAV

| Casos | Evidencia propia y pendiente |
|---|---|
| S01 | Build local, firma y recursos comprobados. Arranque comprobado en API 31 y 35; capturas extraídas correctamente en API 35 en 48211556183. |
| S02 | Generación y reemplazo de ruta probados con puertos falsos. Inventario USB/BLE, aperturas nulas y ocupación real requieren prueba de integración. |
| S03 | Bytes exactos de C4 y canales extremos comprobados en JVM. RX muestra fragmentos crudos acotados. |
| S04 | PANIC repetido, error de envío y limpieza de canal anterior comprobados en JVM. Silencio remoto pendiente. |
| S05 | Gestión de permisos implementada. Denegación, revocación y Bluetooth físico pendientes de Jose. |
| S06 | Cambio de ruta/canal probado en JVM. Recreación UI comprobada en API 31 y 35. Rotación con instrumento pendiente. |
| S07 | Política de cierre en segundo plano implementada. Observación con instrumento y muerte abrupta pendientes. |
| H01–H04 | Pendientes de pruebas físicas y montaje de medición. |
| P01–P03 | Fases posteriores según F00. |

### Historial de intentos

- La recuperación inicial desde Dropbox recibió HTTP 403 del proxy. El adjunto autorizado resolvió la dependencia, con verificación completa de integridad.
- La primera resolución Gradle necesitó configurar el proxy para la JVM local. La configuración de red específica del entorno se pasó por argumentos de ejecución.
- La primera ejecución de pruebas detectó que el Java del entorno carecía de compilador. Se instaló Temurin JDK 21.0.7+6, coincidente con CI.
- El primer build completo quedó interrumpido después de la compilación Kotlin y pruebas JVM. Se retomaron las tareas desde el estado existente.
- El segundo build completo terminó correctamente en 1 min 17 s, con 75 tareas evaluadas.
- CI inicial 48210251796 y 48210282018 falló en setup-java al resolver `21.0.7+6`. El catálogo del proveedor declara `21.0.7+6.0.LTS`; el selector se corrigió a esa versión exacta. La compilación de aplicación aún no se había ejecutado en esos jobs.

## Incidencias y límites

- H01 USB, H02 BLE y H03 PANIC físicos están pendientes de Jose. El entorno de implementación carece de los instrumentos y tablets del laboratorio. El arranque en emulador y los envíos a un puerto falso verifican software.
- El filtro BLE requiere anuncio de servicio MIDI. Inventario de tablets, firmware y periféricos pendiente.
- El monitor RX muestra fragmentos crudos acotados, sin parser musical ni exportación de diagnóstico en esta subfase.
- El probe opera una ruta de salida a la vez. Note On se limita a 2 segundos y la prueba corta a 350 ms.
- Una pérdida física o muerte abrupta de proceso puede impedir liberar una nota remota. PANIC informa la entrega incierta y exige comprobación en el receptor.
- El launcher monocromo y la lectura física de icono a 48 dp quedan pendientes de la validación visual en tablets.
- La firma es debug. El paquete de instalación, minSdk y política definitiva de licencia requieren revisión de dirección.
- Las copias del Almacén Central, Dropbox y actualización del MASTER FILE INDEX están pendientes de DOTJOS en #4, con ACK de DOTJOS registrado en #5. El archivo externo se tramita en paralelo al desarrollo.

## Revisión

DOTJAV revisa de forma independiente y DOTJOS supervisa la aceptación. Las instrucciones para Jose se encuentran en `INSTALACION-Y-PRUEBAS-JOSE.md`. La PR se entrega para revisión y la fase mantiene pendiente la aceptación correspondiente.

CI 48210397870 permitió resolver el JDK, pero el job de build falló porque setup-android solicitaba el paquete obsoleto `tools`. Se corrigió el listado a `platform-tools` y se fijó Command-line Tools 11076708 (12.0). La siguiente ejecución comprobará ese cambio.

En la misma ejecución 48210397870 pasaron las cuatro pruebas de instrumentación en cada API (31 y 35). El paso posterior de extracción de imágenes falló porque la aplicación se desinstala al finalizar connectedDebugAndroidTest. Se activa la opción de AGP para conservar la instalación tras las pruebas y permitir extraer los archivos privados de diagnóstico.

Consultado el plan vivo de dirección #7 en 3448d6e11271f597719f1957a836a048375ae5b0. F01 permanece activa y no se inicia F02.

La matriz final incorpora un perfil de teléfono API 31 y una tablet API 35, con capturas en orientación vertical y horizontal explícitas. Las huellas de APK y certificado se imprimen también en CI. El proxy local responde HTTP 403 al descargar los artefactos de GitHub y archivos recuperados por el conector; la descarga del conector produjo un archivo reutilizable, pero no se afirma cotejo binario local de esa APK remota. Cada entrega distingue la APK CI de cualquier compilación local con firma distinta.

Por instrucción explícita posterior de Jose, se creó la tarea «SEQTIK — CODEXJAV», cada hora al minuto 30 en Europe/Madrid. La herramienta confirmó creación y estado activo el 9 de diciembre, primera ocurrencia 03:30 CET. La instrucción exige revisar ejecuciones concurrentes y recuperar el último avance. Esto acredita la programación, no la ejecución futura; las fases posteriores continúan sujetas a habilitación.

## Correcciones tras revisión independiente de DOTJAV

La revisión de fbdb2986782604e6abff9e1736edd85b5bcc6f87 identificó un defecto alto: reeligir el mismo canal invalidaba el Note Off temporizado aunque la sesión no cambiara de canal. También identificó que el catálogo BLE conservaba resultados y cupo de búsquedas anteriores. Referencia: https://github.com/josxtm/SEQTIK-ANDROID/pull/6#issuecomment-7538124854.

La corrección separa los controles temporizados en `TimedProbe`, utilizado por el controlador Android y por seis regresiones JVM adicionales con reloj/puerto simulado y catálogo. Reeligir canal conserva la liberación a 350 ms o 2 s; el cambio real, PANIC y la sustitución de ruta invalidan el temporizador anterior. `ScanCatalog` reinicia resultados y cupo por búsqueda y conserva aparte la selección abierta, sin presentarla como hallazgo actual. Callbacks y timeout de escaneo usan una generación por búsqueda para descartar eventos antiguos.

CI 48212438581 de fbdb298 terminó success en build, teléfono API 31 y tablet API 35. Ese resultado es anterior a las correcciones de revisión; el SHA corregido y su CI se identificarán en la entrega de #6/SYNC. No se entrega la APK anterior como candidata final.
