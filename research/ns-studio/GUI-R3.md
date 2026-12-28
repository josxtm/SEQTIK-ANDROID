# SEQTIK STUDIO — GUI R3 / SQST-GUI-003

Base immutable: `60d304289add6fbac3eec79c6511f19c8de77a2b` (R2).
Rama de entrega: `research/sqst-gui-003`. Coste adicional: 0 €. No se generó, almacenó ni reprodujo audio fuera de la tablet.

## Instalar sin perder datos

La clave privada de firma QA R2 no está disponible en este entorno (se usó una clave efímera en GUI R2). Por tanto la candidata se instala como **SEQTIK Studio R3 (QA)**, paquete independiente `org.mwave.seqtik.nativestudio.r3`, API mínima 31, target 36, arm64-v8a, versionCode 5. No desinstalar R1/R2. Sus APK y sus datos privados siguen intactos. Por el aislamiento Android, R3 no lee automáticamente los proyectos o WAV guardados en el sandbox de R1/R2. Acepta el formato de proyecto v2 histórico y sus pines de DSP, pero una migración real requiere acceso local autorizado al archivo; no hay migración automática ni copia cloud. La variante de manifiesto r3-update utiliza el paquete R2 y el script se niega a firmarla si el certificado no coincide exactamente con R2. La entrega QA no es la actualización in-place.

## Uso

- Nuevo proyecto: una pista DRUMS integra las ocho filas GM del kit. Las pistas independientes históricas permanecen intactas; se pueden añadir más pistas y elegir DRUM, o usar Ajustes → Añadir pista DRUMS.
- Pistas / Piano Roll / Drum Grid / Teclado / Mixer: pestañas al pie. Mantienen su posición/zoom por vista musical durante navegación.
- Zoom: −/+ cambian escala por factor 2, barra superior logarítmica continua, cifra pulsable reinicia 100%, icono de expandir o Todo muestra 25%. 25/50/100/200/400/800/1600% = 32/16/8/4/2/1/0,5 compases. Piano y DRUM comienzan en 800% para editar un compás; arreglo comienza en 100%. Pellizco anclado y deslizamiento a dos dedos sin cambios en notas. 16/32 en Drum Grid es resolución musical independiente, no zoom. El indicador Seg. se apaga mientras el usuario navega manualmente; pulsarlo vuelve a admitir seguimiento. Pulsar contador de compás o botón inicio devuelve la vista y solicita reinicio del transporte al propietario del DSP.
- Herramientas: cursor/lápiz/papelera/tijeras exclusivas; copiar y eliminar selección son acciones puntuales. Portapapeles en cabecera activa selección de destino, vuelve al cursor después de pegar. Guardar, abrir, nuevo, undo/redo son momentáneas. Snap, grid, loop, Mute, Solo y Seg. tienen estado separado; duración musical exclusiva. 
- Mixer: volumen 0–100% por pista relativo al valor stock, balance/pan −64..63, M/S, maestro, medidores reales. En PLAY los controles sólo son admisibles para pistas preparadas en cuatro partes nativas / presupuesto de voces / 32 MiB PCM; si el conjunto de pistas silenciadas excede esos límites se mantiene el subconjunto audible de R2. Cambios sólo en el propietario del DSP a frontera de bloque; la UI marca Aplicando… hasta consumir la cola. No se recompone el grafo durante PLAY. N/D indica ruta sin medición. Mute/Solo cortan el nuevo nivel/señal de pista, pero no prometen eliminar de inmediato colas del bus compartido. El medidor nativo lee `trk[p].peak` original antes de pan y buses; el PCM mide aportación real antes de maestro; el L/R y saturación común se derivan de la mezcla PCM final, no revelan clipping interno del DSP ni garantizan independencia de stems. Espectro calcula energías L y R por separado para evitar cancelación en antifase; no utiliza metadatos MIDI como señal.
- Bucle: último compás que contiene final de una nota/acorde, incluyendo compases intermedios vacíos y pistas silenciadas para facilitar la mezcla posterior. Sin bucle, dos segundos máximos de cola tras ese límite y parada automática. Con bucle, libera propietarios al límite, reinicia y conserva los efectos originales compartidos; el contador usa la posición real de escritura/lectura mapeada por épocas, no módulo de cabezal al pulsar loop. Los cambios de loop se consumen por bloque; la petición de inicio se aplica tras audio ya encolado. Proyecto vacío o sin ruta audible no reproduce indefinidamente. Edición estructural detenida; REC conserva la instantánea del transporte y nuevos eventos quedan para el siguiente PLAY, como en R2. Duración se recalcula al editar y comenzar nueva reproducción.
- Los módulos Score v2, TIK 960 PPQN, Runtime, Live, Edit y DSP original se conservan; se amplía sólo el adaptador, mezcla y GUI.

## Reproducción del build y validación

Linux x86_64; Android NDK r27d, SDK API 36 / Build Tools 35.0.0, JDK 21, Kotlin 2.0.20 (Gradle 8.11.1 lib), Robolectric 4.16.1 Android API36. Ver pines y hashes de herramienta en evidencia R2 (mismos paquetes SDK/NDK/Gradle y dependencias verificados). Desde research/ns-studio:
1. Configura SDK, NDK, KLIB, JAVA_HOME, PATH, DEPS, ROBO_SDK. Las fuentes upstream permanecen fijadas.
2. `bash build-r3.sh --classes` compila ARM64 y clases sin generar sonido.
3. `bash test-r3.sh` ejecuta las pruebas virtuales, produce PNG 1920×1200; no invoca AudioTrack ni render del sintetizador.
4. `javac -d out/view-test src/Viewport.java TestViewportR3.java; java -cp out/view-test org.mwave.seqtik.soundlab.TestViewportR3` valida geometría neutral.
5. Con un almacén de claves autorizado y contraseña en variable de entorno, `bash build-r3.sh` produce una sola APK R3. Usar MANIFEST=packaging/AndroidManifest.r3-update.xml únicamente con la clave exacta de R2. No publicar ni transmitir claves. `python3 audit-r3.py` verifica el paquete QA independiente.

## Prueba física mínima (pendiente)

En tablet T60 Pro ARM64, bajar el volumen antes de empezar. Instalar R3 en paralelo. Confirmar creación/guardado local, cargar un proyecto de prueba propio y construir kit con kick/snare/clap/hats. Probar 16/32 y ocho instrumentos; zoom +/−/barra/pellizco, pan y CANCEL en cada vista, sin pérdida de notas. Pistas con 1/2/4/8 compases, hueco y nota que atraviese barra: loop ON/OFF en PLAY, inicio, Pause/Stop y parada automática. Probar cuatro partes y ocho voces más PCM local, M/S/vol/pan/maestro y efectos R2 durante PLAY; verificar escucha, colas, saturación, L/R, espectro, temperatura, uso CPU/RAM, underruns y preservación de posición. Guardar y abrir; comparar ambos temas y verificar proyecto histórico sólo si se obtiene copia local autorizada. Mantener audio y derivados únicamente en tablet; sin copias automáticas. No declarar PASS acústico ni F04/SQST-015 desbloqueadas.

