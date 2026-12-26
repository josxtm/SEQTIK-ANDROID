# SQST-CJ-002 · resultados e incidencias

## Matriz de aceptación

- G01 y G02 verificadas en perfil sintético. JUnit 116/116, incluyendo los 102 controles anteriores y 14 nuevos. Los proyectos 1/2/4/8/16 produjeron 8/12/24/44/76 eventos de planificación. Prueba de 8 pistas con percusión, bajo, lead, acordes, cuerdas, viento y arpegio. Son etiquetas funcionales de laboratorio. No acreditan presets ni polifonía del firmware.
- Conversión sin pérdida dentro de los perfiles de README.md. Relectura de fixtures, edición por revisión, deshacer/rehacer, fracciones, cambios de tempo, recuperación tras corrupción y rechazo de entradas incompatibles. #59 sintético verificado con 3200 notas, 6400 ON/OFF. Round-trip intacto byte a byte y modificación aislada de velocity con igualdad del resto del árbol. La vista web v2 requiere su adaptador. No hay migración universal, importación de datos reales ni cambios en el visor aceptado.
- Gradle 176/176 pruebas JVM de módulos (probe 16, TIK 96 y router 64). Las 96 de TIK también se ejecutan en el lote JUnit de 116. Total sin duplicación 196. APK de instrumentación compilado, ejecución en dispositivo pendiente.
- G03 compilación del componente existente reproducida. Android Gradle Plugin 8.9.2, Gradle 8.11.1, Kotlin 2.1.20, Compose BOM 2025.04.01. Dos directorios y misma clave local debug. Segundo build offline limpio a partir de git archive 1cbff42. 41 tareas ejecutadas. APK idéntico, 29804729 B, firma v2 validada, SHA-256 en build.txt verificado también en Drive. El delta posterior solo afecta research/multi. Lint 0 errores y 14 avisos de la base, ver lint.txt. Aviso de herramientas de plataforma ausentes y biblioteca libandroidx.graphics.path.so empaquetada sin retirar símbolos. Sin NDK en este build Kotlin. Pruebas instrumentadas NOT_TESTED sin AVD ni dispositivo admitido, /dev/kvm ausente. No se conectó hardware.
- G04–G06 BLOCKED según H06, B02 pendiente de admisión. G07 contrato contrastado con H06 8082748486 y H07 8082770550. Se rechaza expresamente negociar el backend WASM identificado bajo H06. Se validan solo controles de programación y formato, sin arrancar firmware. Se distingue 44100 nominal de la tasa efectiva desconocida. 44118 solo se usa como referencia aritmética. No se garantiza precisión temporal por UART.
- G08 corresponde a DOTJAV. G09 requiere comprobar ambos expedientes de la misión. G10 reservado a Dirección. **NO GO F04** hasta acreditación de ejecución original, PCM sostenido, eventos sincronizados, aislamiento, licencias y dictamen.

## Recuperación de SQST-001

Relectura independiente de los dos originales. Directorio autorizado /FM1_FILES/SEQTIK/ en los proveedores indicados. Se comprobó CRC de todos los miembros y cada entrada de SHA256SUMS. La búsqueda por nombre no bastó. Se utilizó el identificador de Drive y la ruta exacta de Dropbox. Referencias de acceso privadas fuera de GitHub.

| Original | Medio | Bytes | Miembros | Hashes | SHA-256 |
|---|---|---:|---:|---:|---|
| FM1-SQST-CJ-001-R1.zip | Drive | 13844 | 13 | 12/12 | 5698881b928d1ea0d2bbf3e9ddae269c318eabf69ffc7c9cfe566099899f11a9 |
| FM1-SQST-DJ-001-R1.zip | Dropbox | 112917 | 41 | 40/40 | 5644916af590836239484caa475e10c599f94fc34b280c0cbc93ee1330af2730 |
