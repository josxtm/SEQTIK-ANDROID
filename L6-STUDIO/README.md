# L6 STUDIO · Android · 1.0.0

Proyecto independiente para ZOOM LiveTrak L6 original. Solo USB MIDI nativo, sin red ni permisos declarados. En la rama de trabajo de SEQTIK, sin añadir dependencias al secuenciador.

[APK 1.0.0](entrega/L6-STUDIO-1.0.0.apk) · [Informe de cierre](docs/v1.0.0/README.md) · [Contrato SEQTIK](docs/v1.0.0/SEQTIK-INTEGRATION-CONTRACT.md) · [Firma permanente](release/SIGNING.md) · [APK R08.1](entrega/L6-STUDIO-R08.1.apk) · [Icono original y evidencias](docs/r081/README.md) · [APK R08](entrega/L6-STUDIO-R08.apk) · [Informe y capturas R08](docs/r08/README.md) · [APK R07](entrega/L6-STUDIO-R07.apk) · [Matriz de controles y evidencias R07](docs/r07/README.md) · [Recuperación R06.1](entrega/L6-STUDIO-R06.1.apk) · [Informe de interacción y SysEx](docs/r061/README.md) · [Archivo R06.0](entrega/L6-STUDIO-R06.apk) · [Informe para Dirección](docs/r06/README.md) · [Archivo R05](entrega/L6-STUDIO-R05.apk) · [Archivo R03](entrega/L6-STUDIO-R03.apk) · [Informe de los nueve bancos](docs/r03/README.md) · [Recuperación R02](entrega/L6-STUDIO-R02.apk) · [Informe R02](docs/r02/README.md) · [Recuperación V0.2](entrega/L6-STUDIO-F02-F05.apk) · [Recuperación V0.1](entrega/L6-STUDIO-F01-F02.apk) · [SHA-256](SHA256SUMS) · [Auditoría y mapa](docs/FUENTES.md) · [Aceptación V0.2](docs/ACEPTACION.md) · [Informe V0.1 histórico](docs/V01.md)

## Puesta en marcha

1. Conserva las APK anteriores y los ajustes de la mesa. L6 STUDIO 1.0.0 utiliza la identidad permanente org.mwave.l6studio, versionCode 10000 y certificado de producción fijado en release/identity.json. Instala junto a R08/R08.1 sin desinstalar; sus preferencias están aisladas. A partir de 1.0.0 una versión de mayor versionCode firmada con este mismo certificado puede actualizar sin desinstalar; ello no convierte versiones experimentales antiguas en actualizaciones compatibles. Cierra las demás aplicaciones MIDI antes de conectar USB.
2. Conecta la L6 con monitorización baja. La detección automática requiere producto L6 reconocible y tres pares USB, con un único candidato. Con varios, pulsa el estado USB para elegir por ID actual. Puedes escoger solo RX. Si la etiqueta de Android difiere, abre USB y después MIDI para registrar las etiquetas de los puertos. El ID de sesión no se guarda. Si hay número de serie, se utiliza solo localmente para distinguir el historial.
3. En **MIXER**, las seis tiras comparten el último valor recibido o solicitado. Un guion indica dato desconocido. Arrastra faders o encoders verticalmente. Desde un guion el arrastre parte de 64 en EQ y PAN o 0 en envíos y LEVEL. Para evitar saltos mueve primero el físico. Un envío local no acredita efecto físico. Para un interruptor desconocido elige OFF u ON explícitamente. Mantén el mando quieto al menos 650 ms (o el plazo Android si es mayor) para escribir un valor exacto. El doble toque aplica la referencia MIDI de Companion, incluido LEVEL 100. ↑ indica una solicitud local y RX una lectura. Un interruptor con valor cambia directamente.
4. En **HARDWARE**, pulsa uno de los nueve botones centrales. Cambian los seis encoders y se muestra el CC de cada tira. TABLET indica selección en pantalla. Con **SEGUIR CC** activo, al girar un encoder de la mesa aparece RX CC y se selecciona el grupo del parámetro recibido. Puedes desactivar el seguimiento y conservar la selección manual. No hay un mensaje acreditado para pulsar el selector de la mesa desde Android ni para ver la pulsación aislada. Los mandos grises informativos no envían nada. La mesa y su panel no ofrecen aquí medición de audio.
5. En dúplex se consulta automáticamente USB 2. Usa **EDITOR → LEER L6** para repetir la consulta. La lectura no solicita volúmenes iniciales. Muestra mapa, ajustes, AUX, efectos y pads cuando existe respuesta. La recuperación de escena por PC lanza otra lectura. En SISTEMA, el indicador de Control MIDI procede de SysEx. El contador de CC desde la conexión o escena se presenta aparte. Al configurar notas se habilita su asignación. P1–P4 envían Note On al tocar y Note Off al soltar. En EDITOR → PADS se ven la nota, el modo, el nivel, el nombre WAV y el último evento. La reproducción real depende de la L6.
6. LFO usa celdas de parámetros continuos, con centro en el valor al arrancar. Selecciona una celda con dato, forma, frecuencia (0,1–4 Hz) y profundidad (1–63 pasos). El gesto manual cancela esa modulación. STOP LFO detiene todas y mantiene el último valor. Se detienen también al pausar, desconectar, leer o cambiar de escena. Con muchos destinos disminuye la resolución temporal.
7. MIDI abre una captura de las últimas 160 líneas seleccionables. Vuelve a abrir para actualizar. Los paquetes largos muestran los primeros 24 bytes y longitud. Banco SIM prueba el decodificador en aislamiento. Selectores permite escuchar USB 1 y 2 en directo.

8. **TAP LOCAL** calcula el intervalo al marcar el pulso. Para enviarlo como tiempo, abre EDITOR → EFECTOS, selecciona Aplicar intervalo a Delay o Echo y confirma. No se envía reloj MIDI.
9. **MIDI → Selectores** permite separar la pulsación física del giro. Los contadores por banco se calculan con los CC de USB 1. Los paquetes de USB 2 se muestran sin interpretar como selecciones.

## Módulos y futura integración

| Unidad | Responsabilidad |
|---|---|
| MIDI CORE · android/MidiEngine.java | MidiManager de V0.1, inventario, apertura diferida, generación de conexión, cierre y transporte de bytes. |
| DEVICE PROTOCOL · core/L6.java, Snapshot.java, EditorLink.java | Decodificación incremental, tramas, ajustes permitidos y transacciones de editor con vencimiento. |
| STATE ENGINE · core/Studio.java | Mapa de 66 posiciones, canal, estado RX/TX, cola por parámetro y LFO. |
| HARDWARE · android/Hardware.java | Panel y selectores. |
| MIXER · android/Mixer.java | Seis tiras y sección global. |
| PadGate y TapTime | Puertas de nota independientes por puntero y cálculo de intervalo sin acceso a Android. |
| ADVANCED · android/Advanced.java | Seis secciones, valores, mapa y modulación. |

MainActivity adapta callbacks al hilo principal. Surface dibuja y resuelve gestos en una superficie de referencia 1200×720. El núcleo Java no depende de Android. Para integrarlo posteriormente, inyectar Studio.Sender, llamar a receive desde Decoder y a tick con tiempo monótono desde un único hilo. EditorLink.Host media entre el puerto exclusivo 2 y Studio.load. En desconexión llamar a reset y cancel. Ningún receive llama a send. Se conservan pestaña, banco, sección, preferencia RX/TX, configuración LFO y referencia RX local de una unidad con número de serie y mapa coincidentes. Un valor ~ es histórico, nunca un estado actual. No se reenvían estados persistidos. Las vistas consultan el mismo modelo. No se registra ningún proceso de fondo.

## Construcción y pruebas

JDK 21 con módulo jdk.compiler, Bash, zip, Android Platform 35, Build Tools 35.0.0. Define ANDROID_HOME o BT y API como directorio de herramientas y ruta a android.jar respectivamente. No se requieren descargas al compilar con estos componentes locales.

- `bash build.sh test` ejecuta las pruebas JVM con aserciones.
- `bash build.sh unsigned` ejecuta las pruebas y genera build/aligned.apk sin firmar. `bash release/sign-release.sh` firma exclusivamente con el firmante permanente recuperado y verifica la huella registrada; véase release/SIGNING.md. Nunca genera una clave automáticamente.
- `bash gui/test.sh compile` compila el paquete de instrumentación; `bash gui/test.sh` solo en entorno de prueba autorizado tras compilar, con adb en PATH y un emulador de prueba sin USB conectado. Instala el objetivo y el paquete de instrumentación separado. Solo el paquete de pruebas inyecta eventos y guarda las capturas en el directorio de aplicación del objetivo. No ejecutar el banco instrumentado en una mesa en uso.
- `sha256sum -c SHA256SUMS` comprueba las APK archivadas.
