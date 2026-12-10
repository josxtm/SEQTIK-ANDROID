# F02-A: núcleo TIK JVM

CODEXJAV · 2026-12-09 · entrega para revisión independiente B/C, no aceptación final.

## Autoridad y trazabilidad

Implementación autorizada por [SQ-DIR-20261209-0900](https://github.com/josxtm/SEQTIK-ANDROID/issues/5#issuecomment-7544400133). Se aplica el [contrato congelado v0.3](https://github.com/josxtm/SEQTIK-ANDROID/blob/f5f72a7d6f95f740a46be174d3d6fc81596f3425/docs/architecture/f02/TIK-CONTRACT-v0.1.md), incluyendo precedencia de §9. [BASELINE.json](BASELINE.json) fija contrato, plan, base F01 y herramientas. La PR se apila sobre `feature/f01-android-midi-probe` para mostrar solo el delta JVM. No se fusionan las PR #2, #6 ni #7.

## Compilación y evidencia

Con JDK 21 (CI fija Temurin 21.0.7+6), desde la raíz:

```sh
./gradlew -p tik-core clean test jar
```

`tik-core` es un proyecto Gradle aislado que reutiliza el wrapper 8.11.1 verificado del repositorio. Kotlin 2.1.20 y JUnit 4.13.2 están fijados. No requiere SDK Android. JAR en `tik-core/build/libs/seqtik-tik-core-0.2.0-f02.jar`, XML JUnit en `tik-core/build/test-results/test/`, informe HTML en `tik-core/build/reports/tests/test/`. El JAR es una biblioteca, no una aplicación autónoma; el consumidor necesita Kotlin stdlib 2.1.20 y JVM 21. No hay APK nueva en F02-A.

La CI `F02 TIK JVM` comprueba el SHA de la rama fuente, ejecuta pruebas y publica JAR, SHA256SUMS, COMMIT.txt, BASELINE.json y resultados JUnit/HTML durante 30 días. Sus enlaces y SHA se entregan en la PR y en SYNC tras comprobar la ejecución. El archivo duradero de esta nueva entrega corresponde a DOTJOS en #4; no se repiten las copias F00/F01 ya verificadas por C.

## Arquitectura y API

- `Rational` / `MusicalTime`: fracciones reducidas BigInteger, PPQN 960, anclas exactas de tempo y conversión absoluta con floor una sola vez. No suma períodos redondeados. Overflow de Long explícito.
- `Project`, `Phrase`, `Note`, `Head`: modelos de N cabezales con IDs estables, validación y copia defensiva al cargar. Intervalos de nota semiabiertos; velocidad, fase, transposición, dirección y ruta/canal lógicos independientes.
- `Timeline`: transforma FWD/REV/PING en fronteras periódicas; fusiona continuidad PING del mismo propietario en giro/vuelta, incluyendo frase completa. Calcula fronteras vencidas analíticamente sin expandir saltos históricos.
- `TikEngine`: estado STOPPED/PLAYING/PAUSED/FAULT, serialización, generaciones, propietarios activos, planificación y reconciliación. No contiene hilos, temporizadores ni llamadas físicas.
- `Clock` y `EventSink`: puertos inyectados. El llamador proporciona reloj monótono y llama a `pump()` cuando corresponda. Los tests usan FakeClock y sink en memoria sin sleeps.

Crear el motor en el mismo ejecutor serial que lo usará. `process(List<Request>)` acepta los comandos del lote en orden, con IDs positivos crecientes, antes de despachar música de ese instante de Clock. Repetir el último Request idéntico devuelve su resultado sin volver a aplicarlo; IDs antiguos o conflictivos se rechazan. Para prioridad de comandos simultáneos, el integrador debe recogerlos en el lote antes del pump: una llamada posterior no puede deshacer música ya entregada. Cada resultado informa ID, instante efectivo, aceptación y motivo. No llamar de forma reentrante desde el sink.

`Play` sintetiza una sola entrada por propietario vigente tras comprobar capacidad. `Pause` libera y congela posición; `Stop` libera, invalida y vuelve a cero, conservando tempo y velocidades elegidos. `SetTempo` reancla sin reiniciar posición ni propietarios; `SetRate(headId, rate)` conserva el recorrido del cabezal y recalcula su futuro, también durante pausa. Dirección/fase/modelo se configuran mediante `load()` en STOPPED/FAULT; no se ofrece edición musical en vivo en esta entrega.

Los eventos llevan tiempo exacto y floor en ns relativos al origen de la instancia Clock, tick lógico, propietario `(headId,noteId)`, generación, secuencia, ruta y canal lógico 1–16. `Snapshot.heads.travelPosition` es recorrido acumulado racional; FWD/REV/PING se aplican al plan musical, no al valor de este contador. El sink solo recibe eventos debidos, nunca futuros. El motor permanece independiente de MIDI físico, USB, BLE, Compose y arbitraje por pitch.

## Fronteras, retraso y fallos

Un evento es debido si `floor(exactNs) <= now`. A igualdad de ns se ordena primero por tiempo racional absoluto; OFF precede a ON solo si ese tiempo exacto coincide; después IDs/orden de frontera estables. El cursor por propietario registra la frontera consumida, incluso si su tiempo racional supera el entero de despacho. Tempo/velocidad preservan la frontera antigua debida una vez y regeneran el futuro. La pertenencia cuantizada usa `exactNs < now+1`, no una comparación ingenua con el tick entero de now.

Ante un salto se reconcilia el pasado con floor < now y después se despacha la frontera con floor = now en orden racional una sola vez. Se liberan propietarios ausentes y se crean solo los vigentes faltantes; no se sintetiza una nota histórica ausente cuyo primer evento de frontera es Off. Un Off/On real del mismo propietario en el wrap FWD se conserva. No se emiten ataques históricos; hay contadores y diagnóstico de omisiones/reconciliación. El umbral de aviso no cambia la política musical.

Configuración experimental ratificada: BPM 1–1000 con hasta tres decimales, ventana 100 ms, 4096 eventos, 1024 propietarios, aviso por retraso >20 ms. No son garantías de rendimiento ni límites comerciales. Hay defensas de recursos adicionales explícitas: 4096 comandos/lote; 100000 modelos por colección y voces expandidas; IDs de hasta 128 caracteres; rate/fase de entrada hasta 128 bits; aritmética racional hasta 4096 bits; diagnósticos circulares de 256 entradas. Config admite hasta 1000000 eventos y 100000 propietarios. Estas cotas no fijan un número de cabezales del producto.

Capacidad inicial +1 rechaza Play antes de cualquier On. Saturación durante PLAY produce FAULT, invalida futuros y libera propietarios conocidos fuera de la cola llena. Corregir modelo/configuración y emitir un nuevo Play para reanudar. Los rechazos de validación no aplican parcialmente el comando; el tiempo musical puede seguir avanzando cuando se bombea un transporte ya activo.

`Delivery.CONFIRMED` solo confirma el contrato del sink de prueba. Excepción o UNCERTAIN registra incertidumbre, detiene el motor y prohíbe reinicio ciego. Un On incierto permite un único Off de limpieza distinto; un Off incierto no se reintenta. La recuperación externa del sink y una nueva instancia quedan a cargo del integrador. No se certifica silencio físico.

## Resultados y límites

36 tests JUnit locales, 0 fallos, 0 errores, 0 omitidos tras corregir una aserción que presuponía que la copia de un snapshot sería mutable. La primera ejecución tuvo 32/33 PASS; la excepción UnsupportedOperationException de la colección inmutable era comportamiento seguro, no un fallo del motor. Se añadieron tres regresiones de cambio de velocidad. La matriz completa está en [PRUEBAS.md](PRUEBAS.md). CI pendiente de ejecución al redactar: su estado real se adjunta en la PR/SYNC, sin anticipar PASS.

F01 permanece ACCEPTED_SOFTWARE / WAITING_PHYSICAL según C, con APK y CI previas preservadas. F02-A entrega lógica JVM de referencia; no integra Android ni un scheduler de tiempo real, no mide latencia/jitter ni prueba hardware. T04/T05/T06c, arbitraje físico, cuatro cabezales visuales, piano roll, persistencia y F03–F11 están excluidos. Revisión independiente de código/CI y aceptación corresponden a DOTJAV, DOTJOS y dirección.

## Reconciliación de la candidata de dirección

El hallazgo [B 7546265804](https://github.com/josxtm/SEQTIK-ANDROID/pull/9#issuecomment-7546265804) demuestra que los 36 tests iniciales no cubrían la coincidencia de historia vencida con frontera exacta: el motor inicial consumía el Off/On de wrap por igualdad de propietarios. Se conserva esa evidencia histórica; no equivale a aceptación.

Dirección preparó la contingencia [PR #10](https://github.com/josxtm/SEQTIK-ANDROID/pull/10), commits `979256e776ebed88c8465d766152ed0de529812d` y `6ff07e30756ee3f4a934d6aa8399b886f67a4f18`, revisada favorablemente por B en SYNC 7552312057. CODEXJAV contrastó el delta y lo incorporó a su rama mediante cherry-pick con origen registrado, preservando autoría. No se fusiona ni modifica #10. El contenido de `tik-core` coincide exactamente con la candidata; son 40 métodos, incluidos los cuatro controles cruzados. La CI y resultados finales de la reconciliación se identifican en PR #9/SYNC por SHA.

Se publica [JAR-LOCAL-49d26d1-ENTRIES.json](JAR-LOCAL-49d26d1-ENTRIES.json) para atender la solicitud C 7547005102: JAR histórico local preservado, 98482 bytes, 53 entradas, CRC PASS y huellas SHA-256 descomprimidas, tamaños, métodos y fechas ZIP. El hash completo sigue siendo `4f21381587bff6f923f153f0ebdc4520c795679e6fab2183a5ca7add3f5a0ce2`, distinto del JAR CI histórico. No se infiere una causa ni se declara reproducibilidad binaria. C puede comparar esas huellas con el CI ya archivado sin repetir las ocho copias históricas (índice rev28 según C).
