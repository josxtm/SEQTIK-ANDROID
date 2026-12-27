# SEQTIK Studio R7 · SQST-017 a SQST-020

[APK integrada](SEQTIK-STUDIO-R7-arm64.apk) · [SHA256](SEQTIK-STUDIO-R7-arm64.apk.sha256) · [Protocolo físico único](PROTOCOLO.md) · [Evidencias](evidence/r7/) · [Manifiesto](SHA256SUMS)

Rama research/sqst-017-020-r7. Instalación independiente org.mwave.seqtik.soundlab.r7. Base 6453cf3eb6b059749cd3ce5ccd3af8eaf8a30ce2, manifiesto 77/77. El propietario comunicó funcionamiento general de R6. La validación SQST-015 sigue pendiente y la extracción masiva permanece bloqueada.

## Checkpoints

| Fase | Commit | Implementación y límites |
|---|---|---|
| 017 | [6719266](https://github.com/josxtm/SEQTIK-ANDROID/commit/6719266d9dab1bef5bc9caea74e8bdc82d97d233) | [Perfil Felucca 1.8.4 y fuentes](DISCOVERY.md). Cuatro partes de arranque documentadas, selección individual por canal y comprobación de flash y LCD. La confirmación humana de fábrica es necesaria. No se ha comprobado el resultado acústico, ni hay exploración universal de bancos. |
| 018 | [9673e6c](https://github.com/josxtm/SEQTIK-ANDROID/commit/9673e6c5eeec7e33b00f1a894faa506578f79a5e) | Índice privado por árbol SAF, escrito con AtomicFile. Agrupa por firmware, flash, estado, parte, runtime y tiempos. Una receta conserva nota y velocidad. El índice acelera la apertura. No sustituye la comprobación de marcador, WAV, QA, estampas y metadatos de cada muestra usada. |
| 019 | [b7d16d4](https://github.com/josxtm/SEQTIK-ANDROID/commit/b7d16d49c9b56c6866f7859cc7ab8f0d31cecccd) | Sampler estéreo de 24 voces, bloques de 256 frames, hasta 32 MiB de WAV precargados. Selección por distancia de nota y después velocidad, interpolación lineal y transposición desde 750000/17 Hz. Percusión solo en nota exacta. Ataque 5 ms, liberación 65 ms, ganancia por pista y global, limitación estéreo y reutilización de voces. Sin síntesis ni bucles. |
| 020 | [716d1e3](https://github.com/josxtm/SEQTIK-ANDROID/commit/716d1e3815f25f487e84d36597fb9f3697434001) | Studio en proceso privado separado. Importación de Score v2 JSON, asignaciones locales por proyecto y pista, eventos internos Note On/Off, reproducción conjunta con un reloj y AudioTrack. Sin ejecución de STOCK durante composición ni dependencia del FWSC. No incluye editor, entrada MIDI externa ni importación de SMF. |

La entrega final integra además la nota piloto 36 de DRUM KIT, pruebas y documentación. Las partes melódicas usan 60. Los nombres indican los valores de fábrica de la fuente. Una grabación histórica del canal 1 no adquiere por ello certificación del timbre.

## Uso y límites

Se conservan los tres botones de Sound Lab. En ⚙ → Studio se abre un proyecto local y se elige un banco por pista. La asignación sobrescribe solo la selección privada del reproductor, nunca la referencia original de Score. Una pista sin banco queda silenciada. Las asignaciones se recuerdan al reproducir el mismo contenido y destino. El índice se reconstruye al verificar la biblioteca y se actualiza al sellar tomas. Tras cambios externos se debe volver a verificar. Una entrada obsoleta no autoriza reproducir audio alterado.

Se conserva el esquema plano histórico y el de R6 con carpeta de firmware, identificador de estado, WAV por nota y velocidad y _CONTROL por intento. Las partes 2–4 añaden sufijo de parte al estado. Un reinicio vuelve a leer los marcadores y permite reintentar desde cero lo incompleto. El diario conserva parte y parámetros. No se mueve ni elimina contenido. Los planes se limitan a 256 muestras. No hay transporte hacia la nube, permiso INTERNET ni copia automática. La exclusión de sincronización por aplicaciones externas requiere configuración del propietario.

### Reutilización musical

Se recuperaron [SQST-CJ-002](https://github.com/josxtm/SEQTIK-ANDROID/tree/b56de23c445e8ea62d856882b1abe1ed15654f84/research/multi) y su TIK. Rational.kt coincide byte a byte. Multi.kt reutiliza las clases, validación musical, cues y frame. Se sustituye el filtro exclusivo de fixtures sintéticos por identificación local y el lector Jackson por JsonReader estricto. Runtime.kt reutiliza Negotiated y Window en la admisión previa, con formato estéreo PCM16 y generación local. El sampler recibe eventos ordenados a offsets de frame y automatización escalonada de ganancia. Los cierres distinguen propietario y pista. El backend H06 continúa bloqueado.

La entrada admite el esquema de [ejemplo neutro existente](test/score-v2.json) con original vacío, 960 PPQN, máximo 512 KiB, 16 pistas, 64 cambios de tempo, 4096 puntos de ganancia, 16384 eventos de nota contando aperturas y cierres, 512 eventos por ventana y 20 minutos. Se admiten NOTE, DRUM, CHORD y ARP de Score. Las notas más largas que la muestra acaban cuando se agota el PCM. La selección por proximidad no reconstruye una articulación ausente. El recorte de preparación usa el tiempo de Note On y no una detección del ataque acústico.

### Comprobaciones y validación pendiente

[9 pruebas](evidence/r7/tests.log) JUnit/Robolectric API 36. Se verificaron identidad, exclusión y bloqueo, selección de bombo, índice y corrupción de marcador, capas, factor de transposición, propietarios y liberación de voces, límites de amplitud, asignación de pistas, exclusión de JSON inválido y tiempos compartidos con cambio de tempo del fixture de SQST-008. Se probaron controles con datos neutros, sin invocar el render de audio ni ejecutar firmware. [36 controles del paquete y rechazo de copia alterada](evidence/r7/package.log). [Integridad y alineación](evidence/r7/integrity.log). Una sola APK de entrega.

Quedan sin medir la latencia acústica, la calidad de las partes, el comportamiento de 24 voces, el coste real de CPU y RAM, la mezcla audible, la continuidad y las rutas de la tablet. El contador de primer avance mide desde el inicio del flujo hasta observar el cursor en movimiento. La CPU corresponde al hilo de reproducción y la memoria reportada a WAV precargados. Los robos y frames limitados son contadores, no certificación de ausencia de distorsión.

### Construcción

JDK 21, SDK 36, Build Tools 35.0.0, NDK r27c, Rust aarch64-linux-android, GNU patch, zip, unzip y readelf. Definir EMU con fm1-emu 6aa022580b3f264b58ff60a73896436c0775c5e8, SDK, NDK, KLIB con lib de Gradle 8.11.1, KEYSTORE y STOREPASS. Kotlin 2.0.20 y su licencia se incluyen en el paquete. Preparar las dependencias con gradle -p test deps y ROBO_SDK apuntando a la carpeta de android-all-16-robolectric-13921718.jar. Ejecutar en un árbol limpio.

```sh
bash native.sh &&
bash build.sh --classes &&
bash test/r7.sh &&
bash build.sh --package &&
bash test.sh --package
```

La clave privada no se distribuye. Otra firma cambia la huella.
