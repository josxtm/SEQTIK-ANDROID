# DSP-LAB-007 · Host privado de tablet Android

**Fuentes preparadas y comprobadas sin APK. ART, interfaz en dispositivo, render, escucha y rendimiento pendientes.** Continúa el [expediente 006](https://github.com/josxtm/FM1-USB-MULTIBOOT-/pull/276#issuecomment-8184047538) en un proyecto independiente. No modifica Felucca ni los proveedores.

## Qué se entrega

- [Proyecto Android](app/build.gradle) de una actividad, aplicación independiente org.mwave.seqtik.lab007. API mínima 24, objetivo 35, solo arm64-v8a. [Manifest](app/src/main/AndroidManifest.xml) sin permisos solicitados, sin servicios ni enlaces de datos. Solo el alias de lanzador está exportado. No acepta comandos externos. Sin almacenamiento de audio, telemetría de red ni integración con el catálogo.
- Reutiliza [libsq_lab006.so](../dsp-lab-006/arm64-v8a/libsq_lab006.so) intacta, 83224 bytes, SHA-256 `7b5d0ff78d87f9f9ad72cef989418ec087dca3d5f799a7cbe6175e321fb528d5`. El [manifiesto de entradas](prior.sha256) fija las dos clases originales y las referencias de campaña. La configuración de Gradle prepara copias en build/ para un empaquetado futuro con extracción y sin strip. [Admisión](app/src/main/java/org/mwave/seqtik/lab007/Admission.java) verifica el archivo antes de System.load. Sin búsqueda alternativa ni recompilación de ARM64. El binario 005 permanece sellado.
- [Panel](app/src/main/java/org/mwave/seqtik/lab007/MainActivity.java) con cinco perfiles, selección de parte, 128/256 frames, velocidad, nivel maestro, métricas y PARAR fijo. [Teclado](app/src/main/java/org/mwave/seqtik/lab007/Piano.java) multitáctil de una octava desplazable. [Gestos](app/src/main/java/org/mwave/seqtik/lab007/Touches.java) con destinos por dedo, ataques antes de la liberación al deslizar y notas compartidas entre dedos.
- [Control por parte](app/src/main/java/org/mwave/seqtik/lab007/Rack.java). 303 conserva doce parámetros, accent y slide. SLOOP conserva tune16, decay y crush de los descriptores de ensayo. Prophet INIT ofrece ocho offsets. CZ-1 INIT mantiene los setters cerrados. Los controles se habilitan en sesión manual. Cada apertura parte de los valores iniciales.
- MIX4 mantiene el orden 2,5,3,4 y la [escala fija de 006](../dsp-lab-006/README.md). Una dirige el teclado a la parte seleccionada. Todas dirige los ataques a las cuatro partes habilitadas. Inhibir suelta la parte y evita nuevos ataques, sin cortar colas. El contrato entrega la suma en doble mono. No expone pistas separadas para faders independientes.

## Seguridad y medición

[Session](app/src/main/java/org/mwave/seqtik/lab007/Session.java) usa un hilo propietario, [cola acotada](app/src/main/java/org/mwave/seqtik/lab007/Commands.java) de 256 comandos y búfer directo exclusivo. La prueba ART y el ensayo de permiso no construyen AudioTrack. Cada intento musical necesita una confirmación nueva y [TabletConsent](../dsp-lab-006/src/TabletConsent.java). La revisión de la tablet física y la autorización dependen del operador.

El único camino musical pide foco exclusivo transitorio, altavoz integrado y 44100 Hz estéreo float. Comprueba el resultado JNI, finitud, límite ±0,5 y canales iguales antes de enviar el bloque. Nivel inicial cero y rampa suave con factor adicional de AudioTrack de 0,125. No modifica el volumen del sistema. [Parada](app/src/main/java/org/mwave/seqtik/lab007/OutputGate.java) y escritura no bloqueante comparten exclusión. Al detener se descartan nuevas entregas, se revoca JNI, se silencia, pausa y vacía AudioTrack y se cierran los handles en su propietario. Pérdida de foco, interrupción de actividad, ruta no admitida, cola llena, error de señal, bloqueo de salida o temperatura grave detectada interrumpen la sesión. La detección térmica automática requiere API 29. Las notificaciones de Android pueden llegar con retraso. Comprobar la parada física en tablet.

[Medidas](app/src/main/java/org/mwave/seqtik/lab007/Metrics.java) de picos por parte y mezcla, RMS, DC, p99 DSP y total, máximos, incumplimientos, underruns, memoria y térmica. [Serie automática](app/src/main/java/org/mwave/seqtik/lab007/Sequence.java) con salida silenciada y eventos de 006. [Campaña común de ART, música y rendimiento](campaign/README.md) con 30 corridas físicas NOT_RUN.

## Reproducción sin APK

Desde este directorio y un checkout completo, Linux x86_64 con Bash, JDK 21, GCC con UBSan, Python 3, android.jar de platform-35_r02 y core-lambda-stubs.jar de build-tools 35.0.0. Definir JAVA_HOME para las cabeceras JNI, ANDROID_JAR y LAMBDA para los dos archivos del SDK. Ejecutar `bash verify.sh`. El script no usa red, Gradle, DEX ni empaquetado. La configuración futura de Android Gradle Plugin 8.7.3 no se ha ejecutado. Debe validarse al autorizar empaquetado.

[Registro](evidence/run.log) y [réplica limpia](evidence/clean.log). Verificación de hashes, compilación Java contra API 35, comprobaciones estáticas del proyecto y [pruebas locales](tests/Dry.java). La JVM de Linux usa exclusivamente un doble de control con las [trampas de 006](../dsp-lab-006/tests/guards.c) y UBSan. No carga la biblioteca Android. Tiempos sintéticos y contadores de prueba sin PCM. Sin ejecutar audio, sin APK, sin merge y sin gasto adicional.

GPL-3.0-only. Conservar fuentes correspondientes y [avisos de 006 y dependencias](../dsp-lab-006/README.md), incluidas las licencias y referencias de 002 y 004.
