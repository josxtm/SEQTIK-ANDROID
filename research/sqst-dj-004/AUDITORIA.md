# Contraste DJ-D · una instancia

## Alcance e identidades

Maestro R1.0 `980eac4086040c0bbf6d547f6d69483152350901`, CJ002 #65
`b56de23c445e8ea62d856882b1abe1ed15654f84`, DJ002 #66
`bacbf3814ec29d29a88e6cbe94ed96fc069bb406`, DJ003 #67
`af6a1e02572312962cd7f6f8e72a6e7e1f283e36`. Motor STOCK 0.6.0
`6aa022580b3f264b58ff60a73896436c0775c5e8`. Relectura del ZIP privado,
manifest 32/32, CRC 33/33. Se cotejaron bytes de la estática ARM64 con
puente, firmware exacto y seis fuentes del expediente con #67. Véase
[evidencia de entradas](evidence/dj003.txt).

## Contrato y revisión del código

- CJ004 importa las declaraciones de Session y la especialización
  InstrumentFactory/InstrumentSession. Runtime.kt cotejado byte a byte con #65,
  SHA-256 `49a927993459910294069ecd7fe39544bcb430414afb318f24edafb8db3bebe7`.
  H06 sigue bloqueando el pin WASM. El contrato nativo declara otra imagen
  de backend y otro layout. No se da por aceptado mediante ese cambio.
- LabFactory comprueba igualdad de la solicitud con la identidad, generación
  creciente por fábrica y exclusión con AtomicBoolean. Bridge.afterAdmission
  copia y verifica tamaño y digest antes de nCreate. El pin compilado del
  motor requiere contraste independiente con el fichero en APK y firma.
  Un callback de admisión por sí solo no aísla el firmware.
- Bridge.java serializa el handle. NativeSession vincula el hilo. JNI toma
  puntero opaco convertido a jlong, no un registro de tokens. La validez depende
  del encapsulado y cierre único de Java. La implementación Rust usa
  Machine::from_package y jit=false. Errores de máquina o MIDI no equivalen a
  una entrega silenciosa válida. Los negativos se conservan en render.
- Cola acotada a 64, generación obsoleta rechazada y desbordamiento provoca
  limpieza y petición de Panic. Solo canal 0 y offset 0. Note Off por nota
  seguida de CC120 y CC123 no garantiza limpieza de voces. La UART virtual y
  el audio ya encolado añaden retardo. Sin promesa de precisión de muestra.
- Sync comprueba tick racional exacto en 960 PPQN con posición del host a
  44100 Hz. La interacción táctil se recoge en fronteras de bloque. No se
  observó transporte multipista ni prueba de sincronía musical de TIK.
- DJ003 Rust produce muestras i16 divididas por 32768, F32 intercalado
  estéreo y distingue cola rellenada de frames válidos. Output exige
  PCM_FLOAT estéreo a la tasa pedida y escribe fuera de la UI, con búfer
  limitado y comprobación de avance. No mide ni ajusta la tasa interna.
  En cero inicial se reutiliza la misma ventana con límite 64. Ante
  parcial el llamador corta la sesión. La duda previa del
  [SYNC](https://github.com/josxtm/SEQTIK-ANDROID/issues/5#issuecomment-8087784527)
  queda resuelta por inspección del llamador.
- El monitor acumula datos anteriores a la ganancia. Su RMS global no
  aísla respuestas de velocity. CPU del hilo y heap JVM/nativo no son CPU
  y PSS de proceso. El contador de writes aceptados no mide presentación.
  El jitter máximo entre inicios de render incluye espera de AudioTrack.
  La aplicación no demuestra latencia de altavoz.
- Riesgo de cola final. Al terminar por duración, pause/flush puede desechar
  frames aceptados sin presentar. Comparar cursor de presentación y escritos
  en el último bloque. Para Stop y Panic la purga es intencional. No certificar
  15 s oídos. Los plazos del bucle cooperativo no interrumpen un JNI en curso.
  Exigir supervisor externo. No se acreditan tiempos de parada sin Android.
- La recuperación crea una sesión nueva con generación superior y cierra la
  anterior. La prueba física debe confirmar que no reaparecen eventos y que no
  quedan recursos. Presets, snapshots, stems y FRAME_OFFSET no se habilitan.

## Actividad, cierre y recuperación

LabActivity selecciona un documento local, rechaza esquema ajeno a content,
lee acotadamente en el worker y exige aceptación explícita. Antes de
System.loadLibrary("sqst") contrasta el SHA del miembro lib/arm64-v8a/libsqst.so
con ENGINE_SHA y comprueba proceso de 64 bits. El contador de generación es local
al proceso. En onPause solicita cancelación, desbloquea la espera de Play y
en onDestroy invalida lecturas y apaga el executor. La sesión se cierra con
use y AudioTrack se libera en finally. Un dispositivo deberá comprobar
File Picker, extracción/carga del SO, UI, desactivación de teclas, bloqueo del
segundo arranque, cancelación real y ausencia de audio residual.

## Resultado H15 del candidato H14

Candidato CJ `6b5c2736e31a590e02b2fd2427b10de9980fef49` confirmado por
[SYNC #5](https://github.com/josxtm/SEQTIK-ANDROID/issues/5#issuecomment-8087826751).
APK 6 028 413 bytes y SO 3 520 536 bytes. Resultado
[estático completo](evidence/static.json) sobre firma debug, CRC, alineación
ZIP y LOAD de 16 KiB, ELF64 AArch64, RELRO, pila no ejecutable, cinco símbolos
JNI, imports fuertes versionados contrastados con stubs API 31 del NDK r27c
y exclusión de la secuencia exacta de bytes del firmware. El motor y el UID
de ejecución no se prueban mediante esta inspección. Logs de CJ leídos con
lint 0 errores y 16 warnings. No se duplicaron builds.

G03A y G03B PASS estático. Sin incidencia bloqueante de enlace o empaquetado.
CONDITIONAL GO para preparar un ensayo en la tablet del propietario tras
admisión expresa y registro de aislamiento y cuotas. NO GO para acreditar
función instrumental o F04. No instalar en teléfono según
[aclaración SYNC](https://github.com/josxtm/SEQTIK-ANDROID/issues/5#issuecomment-8087814359).
