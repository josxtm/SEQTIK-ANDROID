# SQST-016 · Sound Lab R5 ARM64

[APK firmada](SEQTIK-SOUND-LAB-R5-arm64.apk) · [SHA256](SEQTIK-SOUND-LAB-R5-arm64.apk.sha256) · [Protocolo](PROTOCOLO.md) · [Evidencias](evidence/r5/)

R5 se instala aparte como `org.mwave.seqtik.soundlab.r5`. La base es el extremo de `research/sqst-014-r4`, commit `22020a494b6a9fc5e4caa1877b03983bd4a5283f`. Antes de modificar el proyecto se verificaron los 50 archivos del manifiesto R4, la firma y la huella SHA256 `89f33b26810c6c2e6cad8565e555964c1799fb7ef11b6b6a37db2613b00e8459`. Las APK R1–R4 conservan sus huellas.

## Alcance y límites

* El modo manual, la escucha y el selector de carpetas locales continúan disponibles. El binario liblab.so coincide byte a byte con R4. Preview.java permanece intacto. Los tiempos originales conservan la misma identidad de receta para reconocer tomas anteriores.
* El planificador ordena y deduplica las velocidades. La carpeta y la identidad del piloto vinculan cada plan. La biblioteca ordena lógicamente por firmware, preset, nota y velocidad. No mueve archivos. Antes de despachar cada muestra, el servicio vuelve a comprobar el piloto, la receta, la ausencia de duplicados y los marcadores. Cada captura conserva dos arranques independientes, comparación de PCM y tiempos, relectura y marcador final.
* El adaptador JNI libtimed.so pasa preparación y liberación al contrato existente para tiempos distintos de 200/800 ms. Usa las mismas fuentes STOCK fijadas y offline.rs sin modificaciones. El metadato identifica el binario efectivo y los tres tiempos. Ninguna biblioteca nativa se ejecutó en el host.
* La carpeta admite hasta 1024 archivos de biblioteca, seis por muestra completa, hasta 170 muestras por plan. Las tomas parciales consumen espacio y se conservan. Se comprueba la capacidad tras descontar coincidencias exactas. La reserva contempla dos WAV, margen DMA, estampas, metadatos y 32 MiB libres adicionales. El tiempo se estima con dos arranques de 3 s emulados por muestra y un factor aproximado de 7 observado en PERF 011. No hay medición física de rendimiento R5.
* SQST-015 pendiente. El bloqueo de versión se comprueba en Lab y Worker. La aprobación manual de sesión no lo libera. La planificación, guardado y consulta están disponibles. La pausa, el avance y la recuperación se han probado como lógica de cola. Quedan pendientes el ciclo automático real, los tiempos personalizados con firmware, las interrupciones físicas y la validación del fabricante en tablet. No se han generado ni transferido sonidos.

## Pruebas y compilación

Pasaron 15 pruebas JUnit, incluidas las de interfaz y SAF simulado con Robolectric API 36, antes del empaquetado. Pasaron 27 controles del paquete y el rechazo de una copia alterada. Se verificaron la firma v3, la alineación y las fuentes de emulación. Los avisos de compilación quedan en los registros.

Usar JDK 21, SDK 36, Build Tools 35.0.0, NDK r27c, Rust con aarch64-linux-android, GNU patch, zip, unzip y readelf. Definir EMU con el repositorio STOCK en 6aa022580b3f264b58ff60a73896436c0775c5e8, NDK, SDK, KEYSTORE y STOREPASS. Preparar dependencias con `gradle -p test deps` y apuntar ROBO_SDK a la carpeta de android-all-16-robolectric-13921718.jar. La secuencia de compilación es la siguiente.

```sh
bash native.sh &&
bash build.sh --classes &&
bash test/r5.sh &&
bash build.sh &&
bash test.sh --package
```

La clave privada no se distribuye. Otra firma cambia la huella.
