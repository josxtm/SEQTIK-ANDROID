# SQST-GUI-002 · SEQTIK STUDIO GUI R2

Base exacta: 9488caa76e55c4c127ed9b5cebb74449ca570844. DIRECTIVA de Dirección: [SYNC #5, 8133738826](https://github.com/josxtm/SEQTIK-ANDROID/issues/5#issuecomment-8133738826).
Rama de trabajo propia: research/sqst-gui-002. Desarrollo diferencial; no merge. R1 no se reemplaza.
Fecha: 28/12/2026 (Europe/Madrid). Coste adicional cero.

## Uso

- **Pistas**: selección por fila/nombre, colores por pista, 8 compases iniciales. El botón 32 restablece la vista completa; −/+ mantiene el zoom entre 1 y 32. Las líneas de compás y de pulso siguen visibles al seleccionar una pista (hasta 8 compases, a escalas más lejanas se muestran compases).
- **FX**: plegar/desplegar el panel inferior. Arrastrar verticalmente Filtro, Resonancia, Drive y Decay; tocar o arrastrar horizontalmente Delay, Reverb y Chorus. El valor se ve al lado del control; «…» indica una solicitud pendiente del hilo de audio. Un gesto cancelado no deshace valores ya aceptados.
- Durante PLAY seleccionar una pista nativa activa (no silenciada/ausente) y ajustar sus controles disponibles. No se reinicia el transporte. No se permite cargar preset/editar notas/mutar durante PLAY salvo las rutas REC previas. En pausa/preparación los cambios en vivo se rechazan; los valores no se inventan. El propietario debe comprobar el efecto audible en la tablet.
- El panel muestra N/D en PCM o funciones no expuestas por un motor; los menús de parámetros avanzados siguen reservados para reposo. El acceso a parámetros completos continúa al tocar el espectro en reposo o mediante Instrumento.
- Las acciones duplicadas de la antigua matriz inferior se conservan una sola vez: transporte y bucle en cabecera, edición/figuras/snap/zoom/crear pista en herramientas, Mute/Solo y selección en filas, selección de pista/preset en pestañas, archivar/abrir/nuevo/CPU y ajustes en cabecera/menú. Plegar no elimina acciones. El selector de tema colorea los diálogos de la aplicación; el selector SAF depende de Android.

## G03: propiedad y seguridad

`LiveParams` es un buzón acotado de 16×16, coalescente por pista/parámetro. Cada movimiento publica el último valor con serial. UI no invoca JNI. `Output.applyChanges` consume al inicio del ciclo de 128 frames, antes de despachar eventos y pedir el siguiente bloque. Mismo propietario DSP y mismas partes, sin relanzar select/boot/release. El recibo de escritura aceptada actualiza tanto la instantánea del transporte como el proyecto; un rechazo no cambia el valor persistido. El fin/cancelación cierra el buzón y descarta lo no aplicado. Solo se permite cambiar pistas activas con identidad coincidente. No hay automatización grabada; los cambios se guardan en la pista al guardar proyecto tras detener.

El JNI `liveControl` añade una lista cerrada de campos: ANALOG E4/E5, TRIO E5/E6, NOISE E2/E3, DRUM E3 (Decay); P_DEC en motores no oneshot; P_DIST/P_CHOR/P_DLY/P_REV. Valida ns_ready, parte, descriptor original de 0–127, param_fit y enum_orig. Escribe el campo original, como edit_param en ui_input.c, sin cambiar el algoritmo, voces ni gate. La API general de R1 conserva sus guardas de reposo y las restricciones FM6/kit. El ring interno del host puede introducir una demora; no se atribuye latencia de cambio ni resultado acústico hasta medir. Un cambio de decay de batería puede manifestarse en notas venideras, según la semántica original.

## Conservación

- 10 motores / 62 presets del mismo catálogo: ANALOG, FM6, PHASE, LOFI, VOICE, TRIO, WHEEL, PHYS, NOISE, DRUM. SAMPLE/GRAIN/SLICE no admitidos.
- Un solo DSP Felucca 1.8.4 original, cuatro partes, ocho voces nativas compartidas; PCM 24; mezclador y secuencia Score v2/TIK 960/Runtime sin cambios de algoritmo. No se tocó código fuente de Felucca ni emulador.
- Piano Roll, Drum Grid, teclado multitáctil, acordes, REC, copiar/pegar/cortar, undo/redo en reposo, notas/velocidad, zoom, proyectos y captura visual preservados. La lectura de proyectos R1 (hash exacto de biblioteca) y NS006 acepta parámetros 8 o 16; salida R2 lleva la huella de su biblioteca. Guardar con nombre nuevo para conservar la posibilidad de volver al formato anterior.
- APK GUI R1 original SHA256 e8d5f66b839d545a3a3b46f0f444366659cd95a81de627bdaabe84f618b0646a permanece intacta. NS006 y pilotos nativos conservados. No cambios en R9 ni F04.
- Sin generación sonora fuera de FM1-TABLET-REF-001. No nuevos permisos, no backup/sincronización, no captura interna de salida de audio. No conexión FM1, tablet física ni CODEXJOS.

## Firma y actualización

El código conserva el manifiesto original `org.mwave.seqtik.nativestudio`, versión 4 (3.0-gui2). La firma R1 conocida es SHA256 23b06e3da1b4ed1043e079e49d161591883730f75c21d36561df6f3efa84a218. En el entorno de DOTJOS no está disponible la clave original; no se recupera una clave privada de una APK firmada. `build.sh` rechaza una firma distinta si se compila el manifiesto de actualización. Se entrega exclusivamente la candidata con variante de manifiesto `packaging/AndroidManifest.qa.xml`, paquete separado `org.mwave.seqtik.nativestudio.r2`, etiqueta **SEQTIK Studio R2 (QA)**, firma QA distinta. Instalar al lado de R1. **No desinstalar R1**. Android aísla los proyectos y WAV privados de ambos paquetes: la lectura de formato es compatible y comprobada, pero una migración directa de almacenamiento privado requiere recompilar/firmar con clave R1 o una transferencia local explícita autorizada; no se promete acceso automático. La APK QA no sirve como actualización en el mismo paquete.

## Reproducción

Herramientas: JDK 21, Android NDK r27d 27.3.13750724, SDK API 36, Build Tools 35.0.0, Kotlin de Gradle 8.11.1, Robolectric 4.16.1 con Android API 36 y JUnit 4.13.2. SDK/NDK descargados de Google; checksum oficial SHA1 verificado. Fuentes/identidad de catálogo del árbol fijado. El host original genera solamente cabeceras gráficas, tablas matemáticas y presets, sin bytes de samples: `resources.h` conserva la barrera de acceso a recursos excluidos. No ejecutar el sintetizador en CI o laboratorio cloud.

```bash
# Directorio research/ns-studio en la rama R2, entorno y firma privados.
# Ver build-env.example. DEPS incluye dependencias Robolectric y classes.jar de AAR,
# ROBO_SDK contiene android-all-16-robolectric-13921718.jar.
export PATH="$SDK/build-tools/35.0.0:$PATH"
bash build.sh --classes
bash test.sh
python3 verify_visual.py
javac --release 17 -d out/mailbox src/LiveParams.java TestLiveParams.java
java -cp out/mailbox org.mwave.seqtik.soundlab.TestLiveParams
# Solo con keystore R1 para actualización, o MANIFEST=packaging/AndroidManifest.qa.xml
# y clave QA para paquete separado:
bash build.sh
python3 audit.py
sha256sum -c GUI-R2-SHA256SUMS
```

La matriz R1 y SHA256SUMS anteriores son evidencia histórica de la revisión de base; R2 tiene su manifiesto nuevo. Consulte el informe de resultados y capturas reales de Canvas en `evidence/gui-r2/`. El código correspondiente y avisos GPL-3.0-only/MIT/MPL/Apache están en el árbol, conservando el paquete fuente upstream.zip y sus hashes. No publicar audio ni claves.

## Validación física pendiente

En la T60 Pro, instalar la candidata independiente, crear un proyecto de prueba (no borrar ni mover R1), cuatro pistas nativas y una PCM local, bajar el volumen, probar Filtro/Reson./Drive/Decay y tres FX durante PLAY y verificar cabezal, voces, cortes, persistencia y recuperación. Probar ambos temas, plegado, multitáctil, REC, guardado y reapertura. Comprobar especialmente el significado audible de decay, la latencia y el ring; 10 minutos por carga con CPU/PSS/p99/underruns. Las pruebas API 36 virtuales no certifican audio ni tablet. No publicar grabaciones de audio. 
