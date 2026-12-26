# SQST-014-R3 · Sound Lab · prueba local

[APK ARM64](SEQTIK-SOUND-LAB-R3-arm64.apk) · [SHA-256](SEQTIK-SOUND-LAB-R3-arm64.apk.sha256) · [Protocolo previo de privacidad y admisión](PROTOCOLO.md) · [R2](R2.md)

Base 71b1e5a11c6f1f05873f8aac8dc1a67cdae385de. Instalar org.mwave.seqtik.soundlab.r3 independientemente, sin desinstalar versiones anteriores. Firma v3, certificado SHA-256 `23b06e3da1b4ed1043e079e49d161591883730f75c21d36561df6f3efa84a218`. Cerrar las otras versiones. Reautorizar la carpeta en R3. Solo tablet del propietario admitida y sin sincronización ni copia de seguridad.

## Diagnóstico

La ventana de Lab usa FLAG_SECURE. Android puede ennegrecerla al grabar mientras DocumentsUI, que pertenece a otro proceso, sigue visible. Esto concuerda con la incidencia. No prueba que la pantalla física esté negra. Se mantiene la protección junto a allowAudioPlaybackCapture=false, ALLOW_CAPTURE_BY_NONE y exclusiones de copia. Si el problema solo se observa en una grabación, la ausencia de audio grabado también es esperable. **Diagnóstico visible** abre una segunda Activity interna sin FLAG_SECURE. Solo recibe un entero y muestra un estado de una lista fija, API y arquitectura. Sin rutas, LCD, identificadores, huellas, eventos, métricas sonoras ni texto del proveedor. Una política del dispositivo podría impedir también esa captura.

**Causa de silencio físico indeterminada.** R2 no reproduce durante análisis o extracción. Tras guardar no actualizaba ni seleccionaba el nuevo elemento, por lo que Escuchar podía bloquearse o usar la selección anterior. Solo se podía acceder a la nueva toma tras otro escaneo manual. La ruta de salida arrancaba antes de escribir, sin verificar volumen multimedia, inicialización efectiva ni dispositivo, y la escritura bloqueante dependía del supervisor si se detenía. Las escrituras de QA precedían a la validación de calidad, dejando archivos sin marcador ante un rechazo.

## Auditoría y corrección

- H16 acreditó PCM en la misma tablet. Usa STOCK 6aa02258, Felucca 1.8.4 verificada, intérprete a 240 MHz y pasos de 20000, Note On/Off por UART del canal 1 y escucha directa F32 nominal 44100. R3 conserva el motor local R1/R2 con comprobación previa del SO y entrada JNI Engine.run. La aplicación no incorpora firmware. No se ha ejecutado fuera de la tablet.
- El arranque frío de Sound Lab descarta PCM inicial hasta al menos 720 millones de ciclos, exige LCD válida y ocho medias transferencias. El operador confirma el preset observado y parte 1/canal 1, sin inventar Program Change. Cada toma vuelve a verificar LCD y flash. El adaptador offline agenda 0x90 y 0x80 a +48 y +288 millones de ciclos para 60/64/1000, con 800 ms de cola. Son órdenes programadas, no tiempos acústicos constatados. Rechaza caídas UART, hambre de DMA, resets o geometría incompleta. Si falla el arranque o la extracción el diagnóstico distingue fase y código disponible. El retorno nativo 4 agrupa varios fallos.
- DAC PCM16 LE L/R, cuatro bytes por frame, 750000/17 Hz, 5440 ciclos/frame. Cabecera WAV 44118. Sin normalización ni recorte. El monitor privado muestra frames, duración, RMS y pico de cada toma, incluso antes de la publicación. La puerta conserva cero muestras en los raíles y pico sostenido mayor que 32 y que el doble del fondo. Una toma muy tenue o con fondo puede quedar en cuarentena. Se informa el motivo sin declararla válida. Dos PCM y estampas idénticos, prueba de calidad antes de escribir, relectura SAF y marcador final obligatorio.
- **Escuchar última toma válida** recuerda la última clave sellada por R3 y vuelve a escanear y verificar todos los archivos. Si falta esa clave en disco, falla de forma explícita. En una instalación sin clave usa la única entrada válida o el marcador de fecha más reciente sin empate. En caso de ambigüedad elegir manualmente en Biblioteca. Una toma fallida no sustituye la clave anterior.
- La escucha interpola desde la posición absoluta según el cociente DAC al formato estéreo PCM16 del dispositivo. Comprueba volumen multimedia sin modificarlo, prepara antes de Play, valida escritura no bloqueante, ruta, avance de cursor, drenaje y cortes. El cursor completo no demuestra audición. Sigue siendo obligatoria la confirmación humana del piloto.

## Ensayo físico pendiente

1. Cumplir las condiciones de privacidad de P2. Abrir **R3**, seleccionar FWSC, confirmar la declaración y analizar. Este paso es silencioso.
2. Verificar LCD y canal, autorizar Documents/SEQTIK-SOUND-LAB local. Extraer dos tomas 60/64/1000. Esperar confirmación WAV. Si el piloto ya existe, verificar Biblioteca y seleccionar la toma.
3. Con volumen multimedia bajo pero audible y salida local, pulsar **Escuchar última toma válida**. Si no se oye, comprobar localmente el monitor y la ruta. Consultar **Diagnóstico visible** al terminar. Comunicar solo fase y resultado, sin audio, imágenes privadas ni derivados. No validar el piloto si no se oye correctamente.
4. Si hay dudas sobre el servicio, verificar Biblioteca y recuperar el diario. No ejecutar dos versiones a la vez. Sin emulación en tiempo real. F04 permanece bloqueada.

## Evidencias y reproducción

[Build y firma](evidence/r3/build.log) · [Verificación de paquete](evidence/r3/package.log) · [Pruebas API 36](evidence/r3/api36.log). JDK 21, SDK 36, Build Tools 35.0.0, KEYSTORE y STOREPASS privados. Ejecutar bash build.sh, python3 test/apk.py con Build Tools en PATH, zipalign -c -P 16 4 y sha256sum -c sobre el recibo. Para las pruebas específicas, Gradle 8.11.1 -p test deps, ROBO_SDK con android-all-16-robolectric-13921718.jar y bash test/r3.sh. Sin datos del propietario, sin ejecutar firmware ni reproducir o generar muestras. Robolectric no acredita Binder entre procesos, DAC físico, permisos OEM ni salida acústica.
