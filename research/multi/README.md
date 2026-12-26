# SQST-CJ-002 R1 · laboratorio JVM

Base #63 a8f8f67092aefa6eba46ce3488ef19b515074471 sobre Android #44 8186d2151d834e1224e1138d2af5b98001383902. Revisiones consultadas R1 980eac4086040c0bbf6d547f6d69483152350901 y F03 #64 7693f46a8a9d93b9a24e25ad1b893c478660c983. SYNC #5 ACK 8082640424, H05 8082720941.

Para auditar desde el ZIP, verificar SHA256SUMS en la raíz extraída y copiar research/multi al checkout de #63. Desde el PR ya está en su sitio. Requiere el objeto Git de #59 b65a6e702845014ca455ca89df6a1b015e0be561, Linux, Bash, JDK 21, Git, Python 3, curl y Maven Central o LIB con los jars de research/sqst/deps.sh. Ejecutar desde la raíz del repo.

    git fetch origin prototype/ts-cj-003-v03
    bash research/multi/run.sh

Sin GENERATE, los cinco fixtures son entradas de prueba. GENERATE=1 los reemplaza. Los cambios de laboratorio están fuera de la aplicación y del grafo Gradle. Se mantiene la licencia del repositorio. No se incluyen dependencias, firmware, música de usuarios, presets reales ni claves.

## Contrato de datos

Multi.kt usa Score v2 con 960 PPQN. ID de evento compuesto por pista, clip, hit e índice de voz. Patrones reutilizables con inicio y duración racionales. Acorde simultáneo y arpegio con separación explícita. DRUM representa un disparo por altura. Ganancia por escalones, compás descriptivo y tempo por tramos. Cálculo absoluto de frames con TIK, redondeo hacia abajo solo al final. Los clips se expanden con OFF antes de ON en empates. Las pruebas verifican estructura y planificación de eventos, sin salida MIDI ni audio. Una identidad virtual lógica por pista, sin fijar el número de máquinas. Hash cero, preset test-only y referencias simuladas son marcadores de fixture no admisibles para ejecución.

La vista seqtik.track-studio v2 es una extensión experimental con notas aplanadas y companion obligatorio. Al importar se regenera la vista y se exige igualdad estructural. Editar con History.command por proyecto, revisión, operación, patrón y miembro. Operaciones velocity, length y tempo. Se rechazan modificaciones directas inconsistentes, tiempos no canónicos, claves desconocidas y duplicadas. Historial de 32 cambios, revisiones crecientes incluso al deshacer. Store requiere escritor único por directorio, conserva revisión anterior y valida antes de mover atómicamente. recover devuelve el respaldo para inspección, sin sobrescribir el principal dañado. Sin garantía de durabilidad ante corte eléctrico.

La migración de ProjectJson v1 usa Bridge y conserva bytes para rollback. Los playheads y rutas originales quedan en el documento de origen, sin materializarlos como interpretaciones. Historical admite exclusivamente el snapshot sintético de #59 por SHA-256. Seis pistas MIDI editables, dos pistas de marcadores de audio preservadas con assets y confianza en el original externo obligatorio. Historical.write solo acepta cambios representables en valores de notas. Recuperar siempre ese original por el hash de metadata. No se distribuye el snapshot. La vista v2 no se inyecta en HTML V0.3. RP05 cerrado.

## Contrato instrumental

Runtime.kt extiende Factory/Session de #63 con negociación explícita. Identidad, generación, perfil, presupuesto, formato efectivo, orden, control de cola, panic, cancelación, cierre y diagnóstico son obligatorios. FRAME_OFFSET, PRESET, SNAPSHOT y STEM requieren evidencia individual. Un reloj TIK. Window valida intervalos semiabiertos y orden antes de programar. QUEUED solo significa admitido por el control local. FULL o bloque incompleto exige detener, panic, cancelAndJoin y nueva generación. Separar nominal de efectivo y convertir PCM planar a intercalado antes de la frontera Session. Un bloque no supera 1024 frames en este perfil experimental. El presupuesto mínimo validado cubre el buffer, la admisión real debe incluir RAM de la máquina. No hay implementación de backend, mezcla ni resampling en esta rama.

## Android

Ejecutar bash research/multi/android.sh con JAVA_HOME (JDK completo 21), ANDROID_HOME (SDK 35 rev. 2 y Build Tools 35.0.0), cachés o acceso a repositorios oficiales. Usar --offline con caché completa. El Gradle Wrapper exige el SHA-256 de gradle-8.11.1-bin.zip indicado en gradle-wrapper.properties. En este entorno se descargó la distribución mediante curl -fL desde services.gradle.org al directorio wrapper/dists de la URL existente y se verificó contra f397b287023acdba1e9f6fc5ea72d22dd63669d59ed4a289a29b1a76eee151c6. El primer JRE carecía de javac. Se usó JDK 21 Corretto y el proxy HTTPS del entorno con el almacén de certificados del sistema. Sin cambiar configuración del repositorio. Los permisos Bluetooth pertenecen al APK base, sin uso durante estas pruebas. La firma debug depende del almacén local. No distribuir como producto.
