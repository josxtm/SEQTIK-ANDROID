# QA Android virtual R08 (Robolectric, sin L6)
Requiere JDK21, SDK35/Build Tools35, Maven, Robolectric4.16.1 y los artefactos fijados en ../../docs/r08/TOOLCHAIN.sha256 y ROBO-DEPS.sha256. Ningún acceso USB ni MIDI real.
1. Compilar `bash build.sh` y `bash gui/test.sh compile`. No usar una L6 conectada.
2. En un directorio dedicado `ROBO_DIR`, descargar dependencias Maven con `mvn -f gui/robo/pom.xml dependency:copy-dependencies -DoutputDirectory="$ROBO_DIR/deps"`; extraer classes.jar de cada AAR a su homónimo .jar. Contrastar SHA.
3. Descargar artefacto Maven Central org.robolectric:android-all-instrumented:15-robolectric-13954326-i7 en `$ROBO_DIR/sdkjars/` y verificar su SHA.
4. Ejecutar `ROBO_DIR=/ruta/qa API=/ruta/android.jar bash gui/robo/run.sh`. El runner inicia Activity real en framework JVM, dibuja Canvas nativo, despacha MotionEvent, prueba fixtures simulados. No es una instalación APK en AVD ni una sesión física.
