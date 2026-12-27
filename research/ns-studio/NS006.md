# SEQTIK Studio · SQST-NS-005 y NS-006

[APK de prueba ARM64](SEQTIK-STUDIO-NS006-arm64.apk) · [SHA256](SEQTIK-STUDIO-NS006-arm64.apk.sha256) · [Evidencias](evidence/) · [Fuentes y avisos del motor](../sqst-ns-pilot/)

**Piloto integrado para T60_Pro_EEA. Validación física y normalización visual pendientes.** Se instala junto a los pilotos anteriores como org.mwave.seqtik.nativestudio. No requiere conectar el FM1. No genera ni extrae WAV para instrumentos nativos. Sin permisos, red, backup ni captura de audio. Se permiten capturas visuales. Desactivar micrófono y sincronización de galería. Usar material propio local.

## Integración

- Base Native 26cf913f304bf6a5ee94ef88ccbe08df15885745. Biblioteca, licencias y catálogo extraídos del paquete firmado y comparados byte por byte. Una instancia, un hilo propietario, cuatro partes, ocho voces nativas compartidas con restricciones adicionales por preset. Se asigna una parte por pista nativa audible con notas. Los proyectos pueden tener 16 pistas, visibles de seis en seis. No se reparten automáticamente pistas entre instancias. La admisión rechaza excesos de teclas pulsadas, solapes del mismo tono en la misma pista y duraciones que colapsan al cuantizar. Las colas y el robo de voces dependen del núcleo.
- [Studio R9](https://github.com/josxtm/SEQTIK-ANDROID/tree/cbcf08bc90453dd2d9556530cd36e84554ebe09d/research/sqst-014-codex). Multi.kt y Rational.kt sin cambios. ScoreInput y Runtime usan un perfil de mezcla a 128 frames sin FRAME_OFFSET. El proyecto local .seq guarda los datos de edición y las asignaciones, incluidas las identidades engine/preset, huella DSP, modificaciones E, raíz y SHA de PCM, mute y solo. Al reproducir se construye un Score v2 en memoria con TIK 960 PPQN. El formato local no es un importador general de proyectos R9.
- Un reloj de 44 100 Hz, 4/4, 30–300 BPM, 32 compases. Cada borde se redondea al bloque más cercano tras la conversión absoluta de Multi, con Note Off antes de Note On. Resolución de 2,902 ms. La posición visual sigue el cabezal de AudioTrack. La mezcla común suma R2 a 0,5 y PCM a 0,42 con saturación S16 estéreo. La reproducción sin bucle deja dos segundos para colas. La parada interrumpe la salida y libera las notas. Antes de una nueva preparación nativa se drenan las voces en las cuatro partes. Comprobar físicamente los residuos de FX.
- Sampler.java conserva interpolación, envolvente, asignación, robo y límite PCM de 24 voces de R9. El adaptador de muestra propia usa una raíz por pista y velocidad de referencia 127. Se admite un WAV PCM16 estéreo 44 100 Hz con cabecera canónica de 44 bytes por pista, hasta 8 MiB y 32 MiB activos en total. SAF restringido a almacenamiento interno primario, copia privada por huella y reverificación al reproducir. No se toca la biblioteca histórica. No hay intérprete JieLi ni SAMPLE, GRAIN o SLICE.

## Uso y límites de la interfaz

La imagen del propietario guía la disposición horizontal, transporte, cuadrícula, seis filas, panel inferior, medidores y leyenda. El catálogo inferior es una leyenda con selector de tema. Las notas y el espectro corresponden a datos reales del proyecto y la reproducción. El proyecto arranca vacío. No hay secuencia de demostración.

1. Pulsar el nombre de pista para elegir entre 10 motores y 62 presets o importar PCM. M silencia y el auricular activa solo. El menú permite cambiar de grupo de pistas. Elegir parámetros desde el selector o tocando el espectro con la reproducción detenida.
2. Usar lápiz, tocar una posición y escribir notas MIDI separadas por comas, velocidad y duración en ticks. El ajuste inicial es negra. Ampliar con + y tocar la barra para desplazar. Para copiar o eliminar, seleccionar primero la nota con la flecha. Cortar dentro de una nota. Guardar con el disquete. Guardar con el mismo nombre reemplaza el proyecto de forma atómica.
3. REC registra pulsaciones de fila con duración de rejilla y velocidad 96. En reposo añade pasos al final. Con base musical, armar antes de Play y tocar durante el pase. Los cambios se escuchan al volver a reproducir. Sin entrada MIDI externa ni grabación de audio.
4. CPU muestra la media del hilo. Tocar el indicador para ver PSS, p99 del trabajo por bloque, cortes y voces nativas. La pausa se incluye en el tiempo de sesión. El espectro es orientativo.

**Parcial**. La iconografía es una aproximación dibujada en Android y no se ha cotejado píxel a píxel en la tablet. Los controles abren editores numéricos de los parámetros E expuestos por R2. ANALOG ofrece CUT, RES, DRV y KTR. La escala gráfica de edición usa 0–127 y el diálogo informa del rango real. La leyenda de procesamiento de la referencia no garantiza esos parámetros en cada motor. El JNI de R2 no expone setters independientes de decay, delay y reverb. Se conservan los FX de fábrica. No se ha añadido un segundo DSP para simularlos. Falta representación de forma de onda PCM por pista. La validación virtual no certifica el acabado visual, la equivalencia acústica ni la latencia.

## Pruebas y protocolo físico único

Cinco pruebas Robolectric API 36 sin cargar el motor ni generar sonido. Cubren correspondencia de bordes PCM/nativo, tempo, propiedad y orden de cierre, límites y silencios, persistencia, catálogo completo, rechazo de WAV inválido, creación de la vista, REC por pasos e historial. Ver TestStudio.java y evidence. Firma v3, CRC, DEX, ABI, alineación y paridad de recursos verificadas. No se ejecutó audio fuera de la tablet.

1. Verificar SHA y abrir en T60 Pro a bajo volumen. Comprobar pantalla, iconos, captura y vídeo sin micrófono. Guardar, cerrar y abrir un proyecto con asignaciones y cambios E.
2. Probar primero una pista. Recorrer motores y presets, velocidad y liberación. Validar luego cuatro pistas nativas, acordes y notas contiguas del mismo tono. Probar ocho teclas y comprobar rechazo de la novena. Una quinta pista nativa con notas debe requerir silenciar otra.
3. Añadir una pista PCM propia y comparar ataques simultáneos a 60, 120 y 180 BPM. Probar solo, mute, pausa, bucle, parada sobre acorde, segundo plano, reinicio y cambio de preset. Verificar ausencia de notas colgadas, colas indebidas, desfase acumulado y recortes.
4. Registrar CPU, PSS, p99 de bloque, cortes y voces cada minuto durante diez minutos por carga. Objetivo de p99 inferior a 2,902 ms y cero cortes estables. Las observaciones comunicadas de R1/R2 con tres voces son referencia inicial únicamente.
5. Se mantienen pendientes [122 + 88 regresiones locales](../sqst-ns-pilot/tablet-tests.zip) con el [procedimiento R1](../sqst-ns-pilot/R1.md). El arnés C no acredita por sí solo JNI, mezcla ni reproducción. No subir sonidos ni capturas sonoras.

## Fuentes correspondientes

Adaptación experimental independiente de SEQTIK del 27 de diciembre de 2026 bajo GPL-3.0-only. Felucca © 2026 Leo Kuroshita, Hügelton Instruments. Se mantienen avisos y licencias originales en assets/licenses, KOTLIN-LICENSE, [fuentes originales](../sqst-ns-pilot/upstream.zip) y [contrato JNI](../sqst-ns-001/src/). Conservar el árbol completo de la revisión. Para reconstruir el núcleo consultar R1.md y sustituir out/lib/arm64-v8a/libns.so después de unzip en build.sh. La auditoría de entrega exige el binario acreditado sin modificaciones.

Desde research/ns-studio con JDK 21, Linux, Python 3, zip y unzip. Definir SDK para API 36 y Build Tools 35.0.0, KLIB para lib de Gradle 8.11.1, KEYSTORE y STOREPASS para firma propia. DEPS debe contener Robolectric 4.16.1, JUnit 4.13.2 y sus dependencias. ROBO_SDK debe contener android-all-16-robolectric-13921718.jar.

```bash
export PATH="$SDK/build-tools/35.0.0:$PATH"
sha256sum -c SHA256SUMS
bash build.sh --classes
bash test.sh
bash build.sh
python3 audit.py
```
