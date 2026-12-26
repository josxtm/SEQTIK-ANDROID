# SEQTIK STUDIO — PERF 011

Usar [compilación, informe y resultados SQST-011](perf/README.md) y el [protocolo comparativo](perf/PROTOCOL.md) para esta rama. El procedimiento inferior corresponde exclusivamente al [checkout histórico H16](https://github.com/josxtm/SEQTIK-ANDROID/tree/8d607070c59ffb42c08b629740c6e5bcc4ca7c15/research/sqst-cj-004).

---

# SEQTIK STUDIO — INSTRUMENT LAB 0.1.0-alpha

SQST-CJ-004 · Experimento F03 para **una tablet Android ARM64**, API 31 o posterior.
El paquete de depuración `org.mwave.seqtik.instrumentlab` funciona como proyecto Gradle
independiente. No solicita permisos, no incluye firmware y no se conecta a hardware.
La compilación está verificada. La ejecución de Felucca y su sonido siguen sin acreditar.

## Reproducción del build en Linux x86_64

1. Usar el checkout de [#69](https://github.com/josxtm/SEQTIK-ANDROID/pull/69)
   con la base [#67](https://github.com/josxtm/SEQTIK-ANDROID/pull/67).
   Recuperar también el objeto de [#65](https://github.com/josxtm/SEQTIK-ANDROID/pull/65)
   con `git fetch origin pull/65/head`. El script lee las declaraciones de Session,
   Runtime.kt y Rational.kt sin fusionar ramas.
2. JDK 21, [Gradle 8.11.1](https://downloads.gradle.org/distributions/gradle-8.11.1-bin.zip)
   SHA-256 `f397b287023acdba1e9f6fc5ea72d22dd63669d59ed4a289a29b1a76eee151c6`,
   Android SDK Platform 35, Build Tools 35.0.0. Ajustar JAVA_HOME, ANDROID_HOME
   y PATH. El proyecto fija AGP 8.9.2 y Kotlin 2.1.20 como #65.
3. Descargar [NDK r27c para Linux](https://dl.google.com/android/repository/android-ndk-r27c-linux.zip).
   Comprobar 663987688 bytes y SHA-256
   `59c2f6dc96743b5daf5d1626684640b20a6bd2b1d85b13156b90333741bad5cc`.
   Tras descomprimir, apuntar ANDROID_NDK_HOME a android-ndk-r27c.
4. Recuperar el ZIP privado DJ003 con los pines del [informe](REPORT.md).
   Verificar CRC y SHA256SUMS antes de usar la estática. Desde este directorio
   ejecutar los comandos siguientes, ajustando las rutas locales. La comprobación
   con el original es opcional, solo para un equipo autorizado para leerlo.

```bash
bash prepare.sh /ruta/dj003/private-artifacts/libsqst_bridge.a
gradle assembleDebug testDebugUnitTest lintDebug
bash verify.sh /ruta/felucca-1.8.4.fwsc
```

El primer build necesita repositorios oficiales Google y Maven Central. Con la caché
preparada se admite `--offline`. Los resultados son `generated/libs/arm64-v8a/libsqst.so`
y `build/outputs/apk/debug/InstrumentLab-debug.apk`. La firma debug depende del
keystore local. No se garantiza el mismo digest de APK entre firmantes.
El expediente privado contiene también el árbol generado y la biblioteca enlazada
para inspección. No subirlos al repositorio.

## Uso después de la admisión

La casilla confirma la autorización del ensayo. Por sí sola no acredita el
aislamiento ni las cuotas. Aplicar primero el [procedimiento independiente de #68](https://github.com/josxtm/SEQTIK-ANDROID/pull/68).
Sin supervisión externa o sin autorización de la tablet concreta, limitarse al análisis estático.

- Cargar una copia local de Felucca 1.8.4 desde el selector del sistema.
  Reiniciar la selección ante error de tamaño o SHA-256. Los bytes se mantienen en memoria.
- Elegir bloque de 128, 256, 512 o 1024 frames. Confirmar admisión e inicializar.
  Se comprueba la biblioteca del APK antes de System.loadLibrary y la creación de la máquina.
- Pulsar Play para avanzar el intérprete. El teclado se habilita al recibir PCM.
  Empezar con volumen bajo. MIDI 60–71, canal 1, Note On al pulsar y Note Off
  al soltar o cancelar el contacto. Velocity de 1 a 127. Volumen sobre AudioTrack.
- Panic limpia la cola y emite apagados y CC120/123. Stop y segundo plano solicitan
  cierre. Cada nuevo ensayo requiere confirmación e inicialización nuevas.
  Ante bloqueo, detener la aplicación desde Ajustes o mediante el supervisor externo.
- Guardar evidencias controladas según DOTJAV. La pantalla solo ofrece métricas
  agregadas. Una máquina creada o PCM recibido no bastan para declarar un arranque
  musical correcto. No hay exportación de audio ni reproducción de muestras.

Sin integración de la aplicación estable, cargas WASM, JIT de invitado, cambios
de firmware, TX, workflows ni modificación de RP05. La licencia MIT del emulador
está incluida en los assets. Se mantiene la licencia del repositorio. La disponibilidad
del firmware local no otorga derechos de redistribución.
