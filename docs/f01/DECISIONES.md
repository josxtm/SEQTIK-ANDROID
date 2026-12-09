# Decisiones F01-A

## Base y procedencia

F00 v1.0, verificado el 9 de diciembre de 2026, es la fuente normativa. El adjunto llevaba el prefijo de transporte `1-`; la copia conservada recupera el nombre `SEQTIK-F00-v1.0.zip` con los mismos bytes. CRC y las 11 entradas del manifiesto superan la comprobación. `F00-INTEGRITY.json` registra las huellas. Los originales completos permanecen en el entorno de trabajo para el archivo delegado a DOTJOS en la incidencia #4.

La rama parte de `488a0f77237028d2e2ce362e9a3796a1e7cd70b6`. Ese commit contiene README y una licencia GPL-3.0 preexistente. La decisión definitiva de licencia corresponde a dirección. F01-A conserva ese archivo y añade implementación original y el icono autorizado por F00.

Se consultaron la investigación de DOTJAV, PR #3 en `fec382398eb6e7fdd8fcf55d266d0c7e7bcc0fe0`, y el contrato preliminar TIK, PR #2 en `255002b8f9d2f4596803b5fb0b0b55904eef35df`. La interfaz de transporte y el canal lógico 1–16 permiten evolucionar hacia TIK. El scheduler musical pertenece a F02.

## Toolchain

| Componente | Versión |
|---|---|
| Gradle y wrapper | 8.11.1, distribución con SHA-256 fijado |
| Android Gradle Plugin | 8.9.2 |
| Kotlin y plugin Compose | 2.1.20 |
| Compose BOM | 2025.04.01 |
| compileSdk / targetSdk | 35 / 35 |
| Build Tools | 35.0.0 |
| minSdk | 31, provisional hasta inventario de tablets |
| Java en CI | Temurin 21.0.7+6 |
| Java local | Temurin 21.0.7+6 |

Las acciones de CI están fijadas por SHA. El identificador de instalación provisional es `org.mwave.seqtik.probe`. Una decisión futura de paquete requiere valorar su efecto en instalación y datos. La versión de diagnóstico es `0.1.0-f01`, versionCode 1.

El build debug se firma con la clave de diagnóstico generada por el SDK en cada entorno. La reproducción del build usa fuentes y herramientas fijadas; la identidad binaria depende también del JDK y de la clave de firma de cada entorno. Cada APK entregada lleva su propio SHA-256. La firma de distribución definitiva queda pendiente.

## Arquitectura y seguridad MIDI

- `probe-core` contiene mensajes MIDI, sesión de una ruta, canal, nota activa, generación y diagnóstico acotado. Sus pruebas JVM inyectan puertos y reloj.
- `app/midi` posee MidiManager, BLE, callbacks, dispositivos y puertos. Un HandlerThread serializa I/O y cambios de sesión. Compose consume snapshots mediante StateFlow.
- `app/ui` presenta una columna en móvil y dos en anchuras de al menos 760 dp. PANIC permanece en el pie. Los controles tienen objetivos táctiles de al menos 48 dp y ayuda contextual.

El probe mantiene una ruta de salida explícita. MidiInputPort envía al instrumento y MidiOutputPort alimenta el monitor de entrada opcional. USB utiliza el framework MIDI y BLE utiliza el puente nativo de Android. El escaneo dura 10 segundos, filtra el UUID BLE-MIDI y limita el catálogo a 30 resultados BLE. Periféricos sin anuncio del servicio requieren una ampliación posterior del descubrimiento.

C4 es MIDI 60, velocity 100. La prueba corta libera tras 350 ms; Note On tiene un watchdog de 2 segundos. Cambiar canal o puerto libera primero el destino anterior. PANIC invalida las notas demoradas, libera C4 activa y envía CC64, CC123 y CC120 en el canal seleccionado. Abrir una ruta ejecuta esa limpieza inicial. La interfaz avisa del efecto sobre otras aplicaciones que compartan canal.

Un error de envío deja la entrega en estado incierto y deshabilita ataques hasta reconexión. La limpieza intenta mensajes explícitos de liberación, conserva el diagnóstico de incertidumbre y evita repetir el paquete musical fallido. Una retirada física cierra los recursos y registra la imposibilidad de entregar limpieza. La recuperación exige seleccionar de nuevo el dispositivo y puerto.

El ViewModel conserva la sesión durante recreación. ProcessLifecycleOwner cierra la ruta al pasar realmente a segundo plano, con su demora de discriminación de rotación. La vuelta requiere selección explícita. La muerte abrupta de proceso requiere intervención en el instrumento si dejó una nota sostenida.

Los callbacks de apertura usan generación y timeout de 10 segundos. Un dispositivo devuelto tarde se cierra, incluso si el controlador ya terminó. Los puertos se cierran antes del dispositivo. El monitor limita 200 eventos, 64 fragmentos RX en cola y 64 bytes por fragmento, con aviso de truncamiento o pérdida. RX conserva bytes y no implementa parser MIDI musical. Los tiempos se basan en System.nanoTime. Los nombres se muestran en el selector, mientras las trazas usan alias y omiten MAC y seriales.

## Identidad visual

El PNG oficial de 1254 × 1254 se conserva byte a byte en `assets` y en los recursos Android. El adaptativo centra el original con un inset del 21 % sobre fondo oscuro para conservar sus elementos principales bajo máscaras distintas. El recurso legacy usa la misma imagen, escalada por Android. El tema usa turquesa, verde y naranja sobre oscuro. La comprobación de legibilidad física a 48 dp queda a cargo del inventario y pruebas de Jose.

## Archivo y aceptación

DOTJOS tiene pendientes el Almacén Central, las réplicas Dropbox y el MASTER FILE INDEX en #4, con ACK de DOTJOS en el buzón #5. Los artefactos de CI caducan a los 30 días. La aceptación física USB/BLE, la compatibilidad de firmware, el silencio real y la latencia requieren el instrumental de Jose y revisión de DOTJOS.
