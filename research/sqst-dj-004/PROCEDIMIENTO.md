# SQST-DJ-004 · prueba privada de una instancia

## Admisión previa

Solo en la tablet del propietario, nunca en un teléfono. Exigir Android ARM64 nativo con API 31 o superior, perfil de pruebas
sin datos de producción, sin rutas USB/MIDI externas y con el altavoz local a volumen
mínimo. No conectar FM1 físicos. El equipo debe tener controles de aislamiento y cuota
admitidos, supervisión externa de la ejecución y capacidad de terminar el proceso
independientemente del hilo de audio. Un límite programado dentro de la propia APK
no equivale a ese supervisor. Registrar quién autoriza, SHA, modelo, ABI, SDK,
parche, estado térmico, límites, canal privado de retorno y fecha UTC. No desactivar
protecciones ni habilitar permisos o workflows. Si falta autorización, detenerse en
la inspección estática. No importar perfiles Linux como autorización de Android.

1. En un equipo Linux de confianza y sin subir datos a servicios públicos, recuperar
   desde el archivo privado la APK, la biblioteca, manifiestos y firmware. Verificar
   SHA-256 contra el H14/H16 final y el inventario DJ. Verificar los dos ZIP con
   `unzip -t` y los ficheros extraídos con sus manifiestos. No abrir una versión de
   nombre parecido. Requiere Python 3.10+, GNU readelf, dexdump y Build Tools 35.0.0, JDK 21
   y ANDROID_NDK_HOME apuntando a NDK r27c.
2. Ejecutar `python3 inspect_lab.py "$APK" "$SHA_APK" "$SHA_SO" --firmware "$FW"`
   y comparar el certificado con el publicado. El análisis compara el contenido de
   cada entrada ZIP descomprimida con los bytes de la imagen. No excluye otras
   transformaciones. No se carga el binario. Detenerse ante toda diferencia.
3. En la tablet comprobar en Ajustes o con ADB ya autorizado, solo si está disponible,
   `adb -s "$SERIAL" shell getprop ro.product.cpu.abilist64` y
   `adb -s "$SERIAL" shell getprop ro.build.version.sdk`. No usar traducción de ABI.
   Registrar también el tamaño de página con getconf PAGE_SIZE cuando sea posible. Confirmar que no existe otro paquete `org.mwave.seqtik.instrumentlab` a conservar.
   Instalar la candidata debug con el instalador autorizado o
   `adb -s "$SERIAL" install "$APK"`, sin forzar ni sustituir. Desconectar redes y
   Bluetooth, usar únicamente el almacenamiento local y el control táctil.
4. Si el perfil aprobado no cubre el procedimiento completo, registrar los pasos
   pendientes. Probar primero el rechazo de un fichero local inocuo de tamaño distinto.
   Debe permanecer sin máquina, audio ni excepción no controlada. Sin modificar el
   original, seleccionar Felucca 1.8.4 desde el selector y comprobar SHA-256
   `fdc33af18a8af69a5c4a490afe94e116a5b486608ebb0a17ecb6e539ee3c4ebe`,
   610 286 B. No copiar al repositorio, adjuntar a incidencias ni transmitir.
5. Con el supervisor activo, marcar «Dispositivo y ensayo autorizados» solo tras
   acreditarlo, elegir tamaño y pulsar Inicializar una vez. Registrar backend, generación,
   resultado del enlace, tiempo de creación, diagnóstico de máquina y progreso.
   Una apertura sin excepción solo acredita creación de sesión. El arranque necesita
   evidencia de ejecución del intérprete y reacción de firmware. No inferirlo del hash.

## Ventana de observación

Aplicar la campaña a 128, 256, 512 y 1024 frames en ese orden, cada tamaño en su
propia sesión limpia y solo dentro del número de ensayos admitido. Una sola instancia.
Si un tamaño no está disponible, marcarlo NOT_TESTED. Respetar los límites autorizados
y el corte de 15 s. No ampliar tiempo para ocultar arranque lento. Registrar también
los bloques iniciales sin respuesta.

| Paso | Operación | Evidencia solicitada |
|---|---|---|
| 1 | Play sin notas durante 2 s | Nivel de base, avance del reloj, estado y ocupación |
| 2 | Tecla D (MIDI 62), velocity 64, 1 s. Soltar y esperar 1 s | Note On, Note Off, onset y cola de liberación |
| 3 | Tecla A (MIDI 69), igual velocity, 1 s. Soltar y esperar 1 s | Cambio de altura medido con la misma referencia temporal |
| 4 | Primera tecla, velocity 112, 1 s. Soltar y esperar 1 s | Cambio de RMS o envolvente. Si no responde, investigar el patch sin cambiar el catálogo |
| 5 | Primera tecla 3 s, Panic, soltar y observar 1 s | Continuidad, caída de nivel, no reactivación de nota |
| 6 | Stop antes del límite y observar sin interacción | Cancelación, salida inactiva y recursos liberados |
| 7 | Marcar la autorización de nuevo y volver a Inicializar, tocar una tecla y detener | Generación nueva, sin eventos anteriores. Repetir salida al fondo si está cubierta |

Evitar una melodía. Pulsos aislados con silencios, sin sintetizadores auxiliares.
Registrar el instante real de cada acción. Si la máquina no arranca, hay error,
evento rechazado, desbordamiento, distorsión, temperatura elevada, bloqueo o
pérdida de control, cancelar la prueba. No declarar fallo funcional por una métrica
ausente. Clasificar por separado evidencia incompleta y resultado incorrecto.

## Medición y límites

- Registrar tasa solicitada, tasa de AudioTrack y salida negociada con Android por
  separado. Para tasa efectiva de consumo usar dos posiciones de presentación y
  marcas temporales monótonas válidas del mismo reloj, sin seek ni discontinuidades.
  Dividir diferencia de frames por segundos. Esto no establece la tasa efectiva de
  la máquina. Para esa tasa hacen falta tiempo virtual de alta precisión, producción
  real y profundidad de cola al inicio y final. Etiquetar aproximaciones.
- Registrar pico y RMS por bloque y canal, volumen, frames pedidos y válidos,
  discontinuidades, starvation del backend y delta de underruns de AudioTrack.
  Excluir el relleno de ceros del análisis. Escala completa no prueba clipping
  analógico. Medir frecuencia sobre la zona estable solo con evidencia de salida
  privada autorizada. Un contador o una tecla resaltada no prueba sonido.
- Comparar duración de render con el presupuesto nominal de bloque. Recoger latencias
  de despacho y onset por separado y en el mismo dominio de reloj. No atribuir
  latencia acústica a la llamada de escritura. Si no hay marcas pareadas, dejar
  latencia y jitter musical sin medir. Registrar número de muestras al informar
  percentiles. Recoger tiempo CPU de proceso por intervalo y memoria PSS/RSS antes,
  durante y tras cierre. ADB autorizado permite `dumpsys meminfo org.mwave.seqtik.instrumentlab`.
- El monitor visual no proporciona una traza completa. Si existe captura diagnóstica
  privada admitida, ejecutar fuera del callback
  `python3 review_trace.py bloques.jsonl 44100 128 --pcm captura.f32le`, ajustando tasa y tamaño.
  Un JSON por bloque con enteros generation, frame (inicio absoluto desde 0), valid,
  start_ns y end_ns (render monótono), underruns y discontinuities (deltas). Un único
  tamaño y generación por fichero. PCM opcional F32_LE estéreo intercalado con solo
  las muestras válidas, sin cabecera. La utilidad no escribe sonido ni lo reproduce.
  Jitter de intervalos de despacho frente al periodo de bloque no equivale al de
  eventos musicales. Esta entrada es opcional, no se presupone que la APK la exporte.
  No reconstruir muestras a partir del monitor. Conservar datos y hashes únicamente
  en privado. Una traza ausente deja sus mediciones NOT_TESTED.

## Parada, recuperación y dictamen

Usar Panic y Stop. Si no responden, finalizar desde Ajustes o con
`adb -s "$SERIAL" shell am force-stop org.mwave.seqtik.instrumentlab`. Confirmar
proceso inactivo, sin audio residual ni procesos descendientes. Conservar métricas
y errores saneados, después retirar solo la app experimental si procede. La
desinstalación descarta datos privados del laboratorio. No restaurar instantáneas
ni reintentar sin admisión. Mantener el original del firmware en su almacén.

Registrar por cada acción el resultado observado, PASS, FAIL, BLOCKED o NOT_TESTED,
hora, evidencia y versión. No convertir la prueba de una instancia en autorización de
dos. No realizar campañas de cuatro u ocho, F04, RP05 ni F10–F17.

## Caso adicional H16 · final natural

Si el perfil acepta otra ventana de una sola instancia, dejar finalizar Play sin
pulsar Stop. Comprobar el resultado terminal. Esperar que el cursor más los
frames descartados explícitamente sumen los enviados. Registrar cualquier
agotamiento del drenaje, errores de cursor o silencio. Al repetir con Panic,
comprobar la purga, la vuelta del contador a cero tras flush y la posición
acumulada. Repetir con Stop durante el drenaje solo si sigue autorizado.
El cursor de AudioTrack no equivale a confirmación acústica.
