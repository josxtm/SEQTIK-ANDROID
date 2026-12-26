# SQST-CJ-004 · Informe de ejecución R1

2026-12-26 UTC · CODEXJAV · [SYNC #5](https://github.com/josxtm/SEQTIK-ANDROID/issues/5)
· Código `4f8f9bfca99aee3eb4cd9ecfe038c5e4607a4b18`.
[Maestro R1](https://github.com/josxtm/SEQTIK-ANDROID/blob/980eac4086040c0bbf6d547f6d69483152350901/docs/seqtik-studio/SEQTIK-STUDIO-MASTER-R1.md).

## Entradas verificadas

- #67 `af6a1e02572312962cd7f6f8e72a6e7e1f283e36` sobre #66
  `bacbf3814ec29d29a88e6cbe94ed96fc069bb406`. DJ003 R1, 7741767 bytes,
  `cadf87d844520f4149f724c1ea0ab436b51010f35b591c7177191f70a8b5d245`.
  33 CRC y 32 entradas de manifiesto. JNI Java/C/Rust, cabecera, banco PCM y perfil
  STOCK AUDIO R1 recuperados. La admisión Linux/WASM sigue inactiva.
- DJ002 R1 `b208ec64ad3febef2e8d374d2a4f58452f7706fd16e8deff86346c463bf3233e`.
  Cotejo de 39/39 archivos contra el inventario de
  [fm1-emu STOCK 0.6.0](https://github.com/joakimeriksson/fm1-emu/tree/6aa022580b3f264b58ff60a73896436c0775c5e8).
  Sin recompilar el motor. Estática DJ003 de 31958718 bytes,
  `6771b107d0683eff681bdc18152eeacfc28c0d1625adea4efb25f43cba368d6b`.
- Felucca 1.8.4 original de 610286 bytes,
  `fdc33af18a8af69a5c4a490afe94e116a5b486608ebb0a17ecb6e539ee3c4ebe`.
  Solo lectura, comprobación y exclusión del paquete.
- Project Core multipista, configuración Gradle y Runtime.kt de #65
  `b56de23c445e8ea62d856882b1abe1ed15654f84` desde Git porque el ZIP CJ002
  no figuraba en el listado CJ. Runtime.kt SHA-256
  `49a927993459910294069ecd7fe39544bcb430414afb318f24edafb8db3bebe7`.
  Se importó solo la superficie de contrato y aritmética que necesita el banco.

## Arquitectura

NDK 27.2.12479018 y aarch64-linux-android31-clang. SHA-1 del ZIP oficial
`090e8083a715fdb1a3e402d0763c388abb03fb4e`, cotejado con repository2-3.xml
de Google. Véanse [instrucciones y SHA-256](README.md).
La única adaptación del C generado conserva códigos negativos de render de Rust.
El enlazador requiere símbolos resueltos, limita exportaciones a los cinco JNI y
activa RELRO, NOW y pila no ejecutable. Segmentos LOAD alineados a 16 KiB sin RWX.
[Informe ELF](evidence/elf.txt). Bridge comprueba el digest, serializa el handle
y permite cierre idempotente. El intérprete usa jit=false.

LabFactory verifica identidad, formato y generación. Una exclusión por proceso
protege la instancia y el hilo dueño ejecuta la creación, MIDI, render y cierre.
La cola acepta hasta 64 eventos por frontera. Sin FRAME_OFFSET ni sincronía
UART demostrada. Sync comprueba tick racional a 960 PPQN para tempo constante,
sin transporte multipista conectado. No hay snapshots ni presets.

Rust convierte i16 a F32 intercalado L/R dividiendo por 32768. AudioTrack solicita
44100 Hz y comprueba la tasa aceptada del puerto. Se rechazan formatos distintos.
El intérprete puede entregar cero durante el arranque en la misma Window acotada
a 64 intentos. Un bloque parcial corta el ensayo. Se limitan los writes a bloques
completos con reintento parcial no bloqueante y plazo de espera de 1 s. Duración
máxima solicitada de 15 s PCM en bloques enteros. Control cooperativo de 60 s de
render y 60 s de espera de Play. No interrumpe por la fuerza una llamada JNI en curso.
El presupuesto del contrato describe el buffer y no reserva la RAM del invitado.

## Regresiones e incidencias

- Un lint preliminar del esqueleto detectó Activity todavía ausente. Se añadió
  LabActivity y se repitió sobre la aplicación completa.
- [H14](https://github.com/josxtm/SEQTIK-ANDROID/issues/5#issuecomment-8087826751)
  y [H15](https://github.com/josxtm/SEQTIK-ANDROID/issues/5#issuecomment-8087842697).
  Se corrigió el riesgo de perder la cola al final natural mediante drenaje
  acotado a 1500 ms y cursor unsigned con contabilidad de purgas.
- [Revisión complementaria](https://github.com/josxtm/SEQTIK-ANDROID/issues/5#issuecomment-8087862132)
  y [H16](https://github.com/josxtm/SEQTIK-ANDROID/issues/5#issuecomment-8087899309).
  Precarga de un bloque antes de Play y tras Panic. FULL queda bloqueado hasta
  nueva sesión, limpia teclas y ordena Panic y cierre. Contador compartido volatile.
- [Build offline](evidence/build.txt) PASS. [Lint](evidence/lint.txt) 0 errores,
  17 advertencias por localización, icono, reglas de backup, AGP fijado y ABI
  exclusiva. [JUnit](evidence/test.xml) 6/6 PASS, entradas inválidas, admisión
  denegada y liberación de exclusión, ventanas, generación y overflow, cursor con
  purga y aritmética del medidor. Sin ejecutar el motor. No se repitió SQST-002.
- [Verificación final](evidence/verification.txt) PASS. APK debug v2,
  org.mwave.seqtik.instrumentlab, API 31–35 como mínimo y destino respectivamente,
  única ABI arm64-v8a, sin permisos solicitados. Comparación de la biblioteca
  empaquetada y exclusión de bytes completos de firmware en cada entrada.

## Estado

G03A y G03B PASS estático. APK 6031357 bytes SHA-256
`37aa66adc047409cbd83d1c1e020f481463b7b9bc1db9121e4d9c7b03619ec51`.
libsqst.so 3520536 bytes SHA-256
`56bc73fa1b3fdb16def03b3167bcb1e5fa15e8b4ff93de8361cc42ca753bf4e0`.
No hay Android ARM64 admitido en este host. G04 BLOCKED. Carga dinámica,
pruebas instrumentadas, G05–G08 y G10 NOT_TESTED. Sin métricas reales de
audio, latencia, continuidad, termalidad ni CPU. El monitor de RMS y pico es
previo al volumen y acumulativo. Rail cuenta extremos digitales, sin atribución
de clipping acústico. Los intervalos de render incluyen espera entre bloques.
Heap y CPU de hilo no representan PSS ni CPU global. La posición de AudioTrack no
prueba audición. No avanzar a dos instancias, F04 o F10–F17.
G09 se comunica en SYNC tras descargar y comparar los expedientes.
