# SEQTIK

Aplicación Android nativa de secuenciación MIDI del universo MWAVE-FM1. F01-A entrega MIDI Probe, una herramienta de diagnóstico USB y BLE-MIDI con el icono oficial, C4, Note On/Off, PANIC y monitor.

## Compilar

Se requieren JDK 21, Android SDK Platform 35 y Build Tools 35.0.0. Configura `ANDROID_HOME` o `sdk.dir` en `local.properties`.

```sh
./gradlew :probe-core:test :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest
```

La APK se genera en `app/build/outputs/apk/debug/app-debug.apk`. Para ejecutar las pruebas de interfaz, conecta un emulador API 31+ y ejecuta `./gradlew :app:connectedDebugAndroidTest`. CI utiliza API 31 y 35. La distribución Gradle 8.11.1 está fijada por SHA-256 en el wrapper.

## Documentación

- [Decisiones y arquitectura F01](docs/f01/DECISIONES.md)
- [Instalación y pruebas físicas para Jose](docs/f01/INSTALACION-Y-PRUEBAS-JOSE.md)
- [Integridad del paquete F00](docs/f01/F00-INTEGRITY.json)
- [Informe F01-A](docs/f01/INFORME-F01-A.md)
- [Archivo externo coordinado por DOTJOS](https://github.com/josxtm/SEQTIK-ANDROID/issues/4)

El identificador de diagnóstico provisional es `org.mwave.seqtik.probe`. minSdk 31 queda pendiente del inventario de tablets. La licencia preexistente en el repositorio y las decisiones definitivas de distribución requieren revisión de dirección. La aceptación de F01 y las pruebas físicas corresponden a DOTJOS y Jose.

## F02-A: TIK JVM

Núcleo musical independiente de Android, autorizado por dirección bajo contrato v0.3. Con JDK 21 ejecutar `./gradlew -p tik-core clean test jar`. [Arquitectura, límites y entrega](docs/f02/TIK-JVM.md) · [Matriz de pruebas](docs/f02/PRUEBAS.md). Revisión independiente pendiente; F01 conserva su APK aceptada como software y sus pruebas físicas pendientes.
