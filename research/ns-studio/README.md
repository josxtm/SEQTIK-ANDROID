# SEQTIK Studio · GUI R1

[Descargar APK ARM64](SEQTIK-STUDIO-GUI-R1-arm64.apk) · [SHA256](SEQTIK-STUDIO-GUI-R1-arm64.apk.sha256) · [Matriz de iconos](ICONOS.md) · [Evidencias](evidence/gui/) · [NS006 original](https://github.com/josxtm/SEQTIK-ANDROID/tree/2592baebe79dd7deaeb40f8d96791a60f8531d49/research/ns-studio)

Actualización para T60 Pro, paquete org.mwave.seqtik.nativestudio, versión 3.0-gui1, código 3. Instalar sobre NS006 sin desinstalar. Se conserva el APK anterior en esta rama. GUI R1 abre proyectos NS006 y completa los campos nuevos con los valores del preset. Al guardar se escribe el formato ampliado con la huella de la nueva biblioteca. Para mantener una copia que NS006 pueda abrir, guardar con un nombre distinto. La desinstalación elimina los proyectos y WAV privados de la aplicación.

## Vistas

Capturas del Canvas de la aplicación en Robolectric API 36, 1920 × 1200, con datos neutros de prueba. No se generó sonido. El proyecto nuevo arranca sin notas. Los niveles y el espectro se actualizan con salida real en la tablet.

| [Pistas](evidence/gui/studio.png) | [Piano Roll](evidence/gui/piano.png) |
|---|---|
| ![Pistas](evidence/gui/studio.png) | ![Piano Roll](evidence/gui/piano.png) |
| [Drum Grid](evidence/gui/drum.png) | [Teclado](evidence/gui/keys.png) |
| ![Batería](evidence/gui/drum.png) | ![Teclado](evidence/gui/keys.png) |

### Uso táctil

- Tocar la fila para editar, el nombre para cambiar sonido o una pestaña para cambiar de vista. La barra inferior permite elegir pista y preset sin volver al arreglo.
- **Piano Roll**. Tocar con lápiz para insertar. Arrastrar el cuerpo para mover y los bordes para cambiar inicio o final. El desplazamiento exclusivamente vertical conserva el tiempo original aunque la nota esté fuera de rejilla. Multi agrupa notas. Copiar y tocar el destino para pegar. Tijeras divide y una pulsación de medio segundo corta al portapapeles. Q acerca el inicio a la figura seleccionada. Deslizar en VEL para editar la selección.
- **Drum Grid**. Seleccionar una pista DRUM, por ejemplo Kick. Tocar un paso con lápiz lo activa o desactiva. Arrastrar el golpe hacia arriba o abajo modifica la velocidad. Los modos de 16 y 32 pasos comparten el proyecto. El mapa de ocho carriles 36, 38, 39, 42, 46, 45, 37 y 56 se deriva de DRUM_LANE_NOTE, DK_PLAYS y DK_SWAP en firmware/src/eng_drum.c de Felucca 1.8.4. Las sustituciones de cada kit se muestran por nombre.
- **Teclado**. Escucha activa el monitor. Elegir figura y acorde. Insertar escribe por pasos en el cursor. REC permite escribir directamente en reposo o sobre una base existente. Para grabar sobre una base, armar en el teclado antes de Play. Los eventos se registran con el cabezal de salida y la duración de la figura. El monitor comparte la pista y el mezclador. La secuencia actual conserva su instantánea hasta volver a iniciar Play.
- **Parámetros**. Tocar el mando o el acceso inferior. Arrastrar y comprobar el valor en el diálogo antes de aplicar. El espectro abre la lista completa. Disponible con el transporte detenido. N/D indica función no expuesta para ese instrumento. En DRUM, Decay modifica DECY y no se ofrece ADSR. No se simulan filtros o efectos en PCM.
- **Privacidad**. Sin permisos, nube ni backup automático. Solo WAV propio en almacenamiento primario mediante SAF. Captura visual permitida, captura interna de audio excluida. Desactivar micrófono y sincronización de galería si se graba la pantalla.

## Arquitectura y pruebas

Base 2592baebe79dd7deaeb40f8d96791a60f8531d49. Se conservan Score v2, TIK 960, Runtime, el mezclador y Sampler.java de NS006. Un único núcleo de Felucca, diez motores y 62 presets, cuatro partes, ocho voces nativas compartidas y 24 voces PCM. No hay SAMPLE, GRAIN, SLICE, intérprete JieLi ni un segundo sintetizador. El catálogo y recursos del motor se cotejan con R2. La biblioteca ARM64 se ha recompilado por la ampliación JNI. controls.c incluye el anfitrión previo y añade control de ocho campos de pista con los descriptores, memoria y procesamiento originales. defaults.c solo lee metadatos de fábrica. No se han editado algoritmos DSP ni el firmware.

[TestStudio.java](TestStudio.java) prueba gestos, estados, persistencia, límites y eventos de Score y Live. [Resultados](evidence/gui/tests.log). Se ejercitan las rutas de interfaz con Android virtual, incluidas entradas de punteros simultáneos y cancelaciones. El transporte se prueba con estado y cabezal de ensayo. La prueba de deslizadores inyecta descriptores neutros. La [prueba C independiente](evidence/gui/native.log) verifica las escrituras y lecturas de parámetros en cuatro partes sin arrancar el sintetizador. [Auditoría del paquete](evidence/gui/audit.log), [ELF y DEX](evidence/gui/abi.log) y [firma](evidence/gui/signature.log).

### Límites y protocolo físico pendiente

1. Instalar sin borrar NS006 y abrir un proyecto anterior. Guardar una copia, reiniciar y comparar pistas, E, notas, velocidad, WAV y FX. Comprobar la legibilidad en horizontal y las capturas visuales. La iconografía se dibuja en Android y falta comprobar su correspondencia física con la referencia.
2. Bajar el volumen. Probar vista previa, notas breves, teclas solapadas, acordes y cancelación de gestos. Mantener, pausar, detener, mandar a segundo plano y reanudar. Verificar que no persisten notas y distinguir las colas naturales de los FX. El monitor aplica una puerta mínima de 36 bloques al toque breve y un cierre de seguridad a 5200 bloques. No se ha medido la latencia del primer arranque.
3. Probar edición gráfica y los dos modos de DRUM. Contrastar los ocho carriles en los cuatro kits. Cambiar parámetros en reposo, escuchar y verificar persistencia. El editor trata los acordes insertados como bloques. Las notas concurrentes del mismo tono y pista comparten puerta en monitor y se rechazan si se solapan en la secuencia.
4. Combinar cuatro pistas nativas y una PCM. Probar grabación de teclado, límites, bucles, cierre y reinicio a 60, 120 y 180 BPM. Tamaño de bloque de 128 frames a 44100 Hz. El registro usa la figura seleccionada, sin medir la duración física de la pulsación. Los proyectos mantienen 32 compases a 4/4 y hasta 16 pistas. El sampler admite WAV PCM16 estéreo 44100 Hz de cabecera canónica, hasta 8 MiB por archivo y 32 MiB activos.
5. Medir estabilidad durante diez minutos por carga, CPU, PSS, p99, cortes, robos y sincronía. No se ha validado la salida física ni se acredita equivalencia acústica. Permanecen pendientes las [210 regresiones locales](../sqst-ns-pilot/tablet-tests.zip) y su [protocolo](../sqst-ns-pilot/R1.md). No publicar audio.

## Reconstrucción

Adaptación experimental independiente de SEQTIK del 27 de diciembre de 2026 bajo GPL-3.0-only. Felucca © 2026 Leo Kuroshita, Hügelton Instruments. Se mantienen los avisos originales en assets/licenses, KOTLIN-LICENSE y [fuentes originales](../sqst-ns-pilot/upstream.zip). Conservar el árbol completo de la revisión con [contrato JNI](../sqst-ns-001/src/), [adaptaciones del host](../sqst-ns-pilot/), catálogo y scripts. Ver [NS006](NS006.md) para procedencia de los componentes de Studio.

Linux, JDK 21, GCC, Python 3 con Pillow y fontTools, zip y unzip. Definir NDK r27d, SDK Android 36 con Build Tools 35.0.0, KLIB para lib de Gradle 8.11.1 y KEYSTORE y STOREPASS para la firma propia. DEPS debe contener Robolectric 4.16.1, JUnit 4.13.2 y dependencias, ROBO_SDK debe contener android-all-16-robolectric-13921718.jar. Desde research/ns-studio en árbol limpio, sin ejecutar audio.

```bash
export PATH="$SDK/build-tools/35.0.0:$PATH"
sha256sum -c SHA256SUMS
bash build.sh --classes
bash test.sh
bash build.sh
python3 audit.py
```

La clave propia cambia la firma y requiere instalación separada en una tablet de pruebas sin proyectos que conservar.
