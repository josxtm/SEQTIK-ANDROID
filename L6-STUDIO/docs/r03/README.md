# L6 STUDIO R03 · Nueve bancos de encoder

[APK 0.3.0](../../entrega/L6-STUDIO-R03.apk) · [Código R03](https://github.com/josxtm/SEQTIK-ANDROID/commit/2c5eaae) · [Huellas](../../SHA256SUMS) · [Registro JVM](jvm.txt)

## Qué esperar

- **Tablet → app.** En HARDWARE, un toque en la columna central selecciona un banco incluso sin USB. Cambian el botón iluminado, los seis nombres, sus números CC y los anillos correspondientes. Si no se conoce el valor, se conserva el guion. En MIDI queda una entrada BANCO con origen LOCAL. Al girar un control gráfico se envía el CC del parámetro seleccionado, siempre que haya TX y se conozca el mapa o se use el perfil de fábrica.
- **Mesa → app.** SEGUIR CC está activo inicialmente. Selecciona una función en la L6 y gira un encoder. Cuando llega el CC correspondiente, la app selecciona ese banco y muestra RX CC. El seguimiento está disponible en modo solo RX. Al desactivarlo, los valores siguen actualizándose sin cambiar de banco. La preferencia y la última selección manual se guardan por separado.
- **Pulsación aislada.** Las referencias no identifican un mensaje para el botón físico sin giro ni un comando que cambie el LED de selección de la mesa. Pulsar en pantalla no transmite mensajes de selección. No se envían CC de prueba, cambios de programa, SysEx experimentales ni valores de mezcla al cambiar de banco. La app infiere la función por el parámetro recibido. No puede distinguir un giro de una automatización externa que emita el mismo CC.

## Auditoría de R02

El operador comunica que LEVEL, PAN, AUX1/2, EFX y EQ no responden ni reflejan los selectores de la L6 física. Este informe prevalece sobre la prueba sintética previa. [R02, 0fbed85](https://github.com/josxtm/SEQTIK-ANDROID/tree/0fbed85/L6-STUDIO) comprobaba el entero bank tras llamar directamente a onTouchEvent y dibujar manualmente a tamaño fijo. No ejercitaba el despacho de la ventana ni demostraba un repintado real.

| Componente | R02 | R03 |
|---|---|---|
| Hardware.java | Nueve rectángulos añadidos a la lista de zonas durante el dibujo. | Nueve RadioButton de Android con selección exclusiva, estado pulsado, texto accesible, dibujo y geometría independientes de la lista. Cada encoder muestra el CC que controla. |
| Surface.java | Se exigía soltar dentro del rectángulo y conservar la sesión USB del inicio del toque. | ViewGroup mide y posiciona sus hijos con el tamaño real y los márgenes del sistema. El evento local de botón no requiere sesión. select valida 0–8 y actualiza las nueve luces y la etiqueta de origen. Se recalcula el destino del siguiente gesto aunque no haya llegado aún el siguiente fotograma. |
| Refresco | select ya llamaba a invalidate. Los valores desconocidos podían parecer idénticos entre bancos. | Se conserva invalidate y se diferencia cada función por nombre, color y dirección CC. El banco se indica incluso sin datos. |
| MainActivity.cc | Solo actualizaba valores. Sin ruta de CC al selector. | BankFollow interpreta canal y mapa efectivos. Revisa los CC recibidos durante la lectura inicial al resolverse el mapa. El toque local descarta candidatos iniciales anteriores. |

La ausencia de seguimiento de CC en R02 está demostrada por código. No hay una traza táctil de la tablet que permita atribuir de forma concluyente la falta de respuesta local a un evento específico.

## Contraste con L6 Companion

Se comprobó la revisión [d97fb14](https://github.com/philmillman/zoom-l6-companion/tree/d97fb1498df50ac80d9c4fb1ae49f73d513a94c7). En [ChannelStrip.vue](https://github.com/philmillman/zoom-l6-companion/blob/d97fb14/src/components/ChannelStrip.vue) se manipulan parámetros individuales. [midiConfig.ts](https://github.com/philmillman/zoom-l6-companion/blob/d97fb14/src/config/midiConfig.ts) define los números de fábrica y [ccMapping.ts](https://github.com/philmillman/zoom-l6-companion/blob/d97fb14/src/config/ccMapping.ts) establece el orden de los 66 campos. [PROTOCOL.md](https://github.com/philmillman/zoom-l6-companion/blob/d97fb14/docs/PROTOCOL.md) describe el editor de configuración por ingeniería inversa. Los selectores internos de efectos de ese documento designan efecto y parámetro. No documentan pulsaciones del banco de encoders.

| Banco | CC de fábrica CH1–CH6 | CH1, mensaje esperado al girar en canal MIDI 1 |
|---|---|---|
| HIGH | 1–6 | B0 01 vv |
| MID FREQ | 11–16 | B0 0B vv |
| MID | 21–26 | B0 15 vv |
| LOW | 33–38 | B0 21 vv |
| AUX 1 | 43–48 | B0 2B vv |
| AUX 2 | 53–58 | B0 35 vv |
| EFX send | 63–68 | B0 3F vv |
| PAN | 73–78 | B0 49 vv |
| LEVEL | 83–88 | B0 53 vv |

Los intervalos son decimales y los ejemplos hexadecimales. vv representa un valor entre 00 y 7F. Son ejemplos calculados, no capturas físicas. EFX send de tira es distinto de FX TYPE global. Se excluyen del seguimiento MUTE, MONO, USB, FX TYPE, COMP, CC ambiguos, canales ajenos, destinos LFO activos y ecos idénticos del último envío del CC durante 600 ms. Este filtro puede ignorar para la selección un giro al mismo valor en ese plazo. La recepción de valores se mantiene. Mientras haya un gesto de edición en curso, la prioridad la tiene el gesto.

## Banco y aceptación

En JVM, 9 × 6 × 2 = 108 rutas RX/TX. Perfil estándar en canal 1 y mapa invertido en canal 4. Se prueba cero, running status y tiempo real intercalado, salida 117, ausencia de eco, exclusiones y orden de recepción anterior al mapa. Regresión de 38 capturas de configuración de Companion, sin evidencia de pulsaciones en esas capturas. Reproducción desde L6-STUDIO mediante `bash build.sh test`. La comparación opcional requiere un checkout de Companion en d97fb14 y `python3 test/compare_companion.py /ruta/zoom-l6-companion`.

**Resultado de R03 en emulador Android 9 (API 28)**. Actualización desde R02 correcta con el mismo certificado de prueba. Los nueve bancos pasaron en ventana de 1280 × 728. La instrumentación inyectó pulsación, desplazamiento de tres píxeles y liberación mediante Activity.dispatchTouchEvent. Esperó al dibujo de Android sin forzar el refresco y comprobó selección exclusiva, persistencia y asignación de los seis encoders. La segunda comprobación renderizó a 1200 × 720 con CC simulados. Las imágenes muestran datos inyectados sin mesa conectada.

[Registro Android](gui.txt) · [Pruebas JVM](jvm.txt) · [AUX 1 simulado](aux1.png) · [LEVEL simulado](hardware.png) · [Código y APK de la prueba](https://github.com/josxtm/SEQTIK-ANDROID/commit/2c5eaae0747e73452490ff0aa48d8610b92a9839)

La descarga pública de R03 coincide byte a byte con la APK probada. SHA-256 `6c065d57f95055d30c3585200f32d31f57ba4ffb3a88aa3ce17bc2f5eec3c09e`.

## Prueba física pendiente · una sesión

1. **Sin USB** abrir HARDWARE y recorrer los nueve bancos. Verificar que solo se ilumina uno y que en CH1 cambia el CC según la tabla. Abrir MIDI y comprobar las entradas BANCO LOCAL.
2. **Con USB** dejar SEGUIR CC activo, detener LFO y esperar la lectura de mapa. Con la monitorización baja anotar los valores de la tira 1. Para cada función, seleccionar primero un banco distinto en pantalla, pulsar el botón de la mesa sin girar y comprobar MIDI. Después girar un paso y restaurar el valor. Comprobar RX CC, banco, anillo y número de controlador. Si el mapa está personalizado, comparar con EDITOR → MIDI CC.
3. **Control negativo** desactivar SEGUIR CC y cambiar un encoder de otra función. El banco local debe permanecer. Si se observa un mensaje al pulsar sin giro, conservar los bytes exactos y el sentido del puerto, separándolo del giro. Esa evidencia permitiría evaluar soporte para la pulsación directa.

No se modificaron el transporte nativo, el firmware ni los módulos del secuenciador. Sin merge ni cambio de permisos.
