# DSP-LAB-002 · F04 · X0X BASS303

**ARM64_BUILT** para Android arm64-v8a API 24. Proveedor de laboratorio aislado.
[Encargo R3](https://github.com/josxtm/FM1-USB-MULTIBOOT-/pull/276#issuecomment-8167434645).
[ELF](evidence/libns_bass303.so) · [Verificación](evidence/verification.txt) · [Cabeceras y símbolos](evidence/elf.txt) · [Adaptador](src/bass303_native.c)

Sin admisión en la app, ejecución en Android, render, audio, muestras, APK ni integración.
Las pruebas verifican controles y estado. Quedan sin evaluar la salida, los niveles, el comportamiento
temporal, las colas, el rendimiento y la carga por ART. Coste adicional cero.

## Contrato y alcance

- [Native Synth R2](https://github.com/josxtm/SEQTIK-ANDROID/tree/26cf913f304bf6a5ee94ef88ccbe08df15885745/research/sqst-ns-001/src).
  Copias exactas de native_contract.h, NativeSynth.java y native_jni.c, sin cargador automático.
  Único propietario en un hilo, sin bloqueos internos. Un singleton por biblioteca, cuatro partes
  monofónicas con cuatro bass303_t independientes de 752 bytes cada uno. No hay handles nuevos.
  Usar exclusivamente como proveedor alternativo aislado. No cargar junto al proveedor Felucca
  que comparte las nueve entradas Java. No se toca su catálogo.
- ns_boot una vez. ns_select(parte,303,0) aplica los valores iniciales del motor.
  303 es un ID local de prueba y 0 indica inicialización, sin banco. Seleccionar de nuevo requiere
  reposo y ninguna nota retenida. ns_ready exige selección previa. Índices de parte 0..3.
- ns_set_e admite los doce índices, también durante una nota, mediante bass303_set.
  Conserva las firmas y estados de Native Synth. A diferencia del adaptador Felucca limitado
  a E0..E7 en reposo, permite editar en vivo y no recorta entradas fuera de rango.
  Nombres y valores proceden de [params](upstream/bass303.c#L21-L34).

| Índice | Parámetro | Intervalo | Inicial |
|---|---|---|---|
|0|Cutoff|0..127|64|
|1|Reso|0..127|64|
|2|EnvMod|0..127|64|
|3|Decay|0..127|64|
|4|Accent|0..127|64|
|5|Wave|0..1 Saw/Sqr|0|
|6|Tune|0..127|64|
|7|Volume|0..127|96|
|8|Drive|0..127|0|
|9|DrvTyp|0..2 Off/Soft/RAT|1|
|10|Slide|0..127|21|
|11|AccDec|0..127|7|

- [Reglas MIDI X0X](https://github.com/charlesvestal/fm1-x0x/blob/27f6fac7e07ce97b5de158b45aec99f59a9e23fd/firmware/src/app/engine.c#L470-L478).
  Nota y velocidad 1..127 según Native Synth. Accent desde 100. Slide al solapar con gate abierto.
  Prioridad a la última nota sin recuperar la anterior. NS_BUSY si se repite una altura retenida.
  Un off anterior se consume sin cortar la actual. Un off sin pareja devuelve NS_BAD.
  ns_release baja los gates y borra retenidas, sin forzar silencio inmediato. ns_close terminal.
- ns_render queda compilado para el contrato float estéreo intercalado a 44100 Hz,
  1..1024 frames en tramos de hasta 256, búfer mono preasignado y ganancia fija 1/4 por parte
  a ambos canales. Decisión de laboratorio sin calibrar. Sin cambios en la cadencia interna de
  cuatro muestras ni en el sobremuestreo 2x. Código sin ejecutar en F04.

## Procedencia y licencias

[Hashes de entradas](sources.sha256). Fuentes correspondientes incluidas. Distribución del conjunto bajo
[GPL-3.0-only](licenses/GPL-3.0.txt), mismo texto GPLv3 en X0X y en la raíz SEQTIK.
El contrato y el puente C indican GPL-3.0-only. La clase Java procede del mismo piloto GPL.
Conservar avisos, licencias, fuentes y procedimiento de compilación con cualquier redistribución.

- [X0X 1.1.0, Charles Vestal y colaboradores](https://github.com/charlesvestal/fm1-x0x/tree/27f6fac7e07ce97b5de158b45aec99f59a9e23fd/firmware/src/dsp).
  Solo los cuatro ficheros originales en upstream/, todos SPDX GPL-3.0-only.
  El [precedente Android](https://github.com/HolidayMan/fm1-android/blob/be7a89a2833c55a1f357d9d15035f1dbe92ff84a/Core/native/build_family.py#L13)
  identifica la unidad C. Sin importar su aplicación, motor completo ni recursos.
- Open303 de Robin Schmidt (2009), [MIT](licenses/Open303-MIT.txt), compatible conservando el aviso.
  Extensiones Devilfish, drive Soft y RAT de schwung-303, con atribuciones midilab/jc303 y
  Dave Mollen/dm-Rat. [NOTICE](licenses/schwung-303-NOTICE.txt) y licencia MIT copiados de
  [schwung-303](https://github.com/charlesvestal/schwung-303/tree/1c8e20381c1f23cbe20c618f248ac173b72d913e).
  El permiso MIT de Open303 no se extiende a todo el port.
- Adaptador y pruebas nuevos en DSP-LAB-002. Cambio de portabilidad F04 del 29-12-2026
  en la copia de trabajo generada por verify.sh. El diagnóstico inicial del host fue
  `upstream/fastmath.h:57:14: runtime error: left shift of negative value -2`.
  En fm_exp2_nf se reemplaza `b.i += n << 23` por `b.u += (uint32_t)n << 23`
  para hacer explícita la aritmética módulo 2^32. No se altera upstream/.
  La comparación binaria de ambos objetos ARM64 es obligatoria y pasó con este NDK.
  No implica equivalencia acústica ni generaliza a otros compiladores.

## Reproducción sin render

Linux x86_64 con Bash, Python 3, GCC con UBSan, JDK 21, QEMU user 10.0.13 y
Android NDK r27c 27.2.12479018 para Linux. Desde este directorio, con JAVA_HOME apuntando
al JDK, java en PATH y ANDROID_NDK_HOME al NDK, ejecutar `bash verify.sh`.
QEMU admite una ruta alternativa mediante la variable QEMU. No requiere red, Gradle ni dispositivo.
Escribe en out/. El script compara dos enlaces con el ELF de referencia y exige las nueve
exportaciones que genera javac -h. Clang 18.0.3 C11 -O2 -fno-fast-math -ffp-contract=off.
ELF64 little endian DYN AArch64, cuatro LOAD alineados a 16 KiB, RELRO, NOW y pila NX.
Dependencias libdl y libc. [Secciones del núcleo](evidence/sections.txt) y [símbolos](evidence/core.nm).
Los descriptores están en .data.rel.ro. No hay estado mutable global del DSP.

- Android NDK estático bajo qemu-aarch64 de usuario sobre Linux, 10656 comprobaciones.
  Ejecuta controles C y llamadas directas a las ocho entradas JNI de control sin JVM.
  Para el ejecutable estático Bionic se alineó TLS a 64 bytes con -fno-emulated-tls
  tras un rechazo inicial de alineación de 8 bytes. No afecta al .so.
- C en Linux x86_64 con UBSan, 10650 comprobaciones. Misma batería de valores y estado.
  Se recorren los 1285 valores válidos por parte, límites inválidos, estados, acento 99/100,
  destino y origen del slide, off atrasado, release y cierre. Se comparan byte a byte las
  otras tres partes tras modificar cada una.
- JVM Linux con -Xcheck:jni y biblioteca de host, 253 comprobaciones. Prueba los ocho
  métodos de control vía Java. render0 solo se verifica por firma y exportación.
  Las pruebas enlazan trampas para ns_render y bass303_render. Ninguna prueba llama a render.
  No se ha cargado el .so Android en un dispositivo ni en ART.
