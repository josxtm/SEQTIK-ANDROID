# DSP-LAB-005 · Puente JNI de laboratorio · ARM64_BUILT

[Directiva](https://github.com/josxtm/FM1-USB-MULTIBOOT-/pull/276#issuecomment-8180942157) · [Biblioteca arm64-v8a](arm64-v8a/libsq_lab005.so) · [Clase Java](src/LabBridge.java) · [Manifiesto](SHA256SUMS) · [Campaña física pendiente](campaign/README.md)

Una biblioteca Android para cuatro identidades, sin catálogo ni Output real. Solo se ejecutaron controles y simulaciones sin audio. El [cierre de admisión](src/admission.c) devuelve siempre cero en una unidad compilada sin LTO. [Desensamblado](evidence/gate.txt). No hay propiedad, método ni ajuste de usuario para abrirlo. render0 está registrado, compilado y sin ejecutar. No se cargó el ELF en Android ni ART. Sin muestras, APK, integración en producción, AOT ni merge. Coste adicional cero.

## Qué se comprobó

| Ejecución | Alcance | Resultado |
|---|---|---|
| QEMU user ARM64 | Objetos NDK de entrega, controles, propietarios, generaciones, cuatro contextos y 32 tamaños de planificación | 459 comprobaciones |
| VM simulada ARM64 | Mismo jni.o, errores de GetEnv, FindClass y RegisterNatives, cinco firmas y cuatro entradas ejercitadas | 62 comprobaciones |
| QEMU ARM64 y Linux x86_64 | UBSan fatal o trap sobre puente C y controles, DSP previo fuera del alcance nuevo de UBSan | 459 en cada entorno |
| JVM Linux con -Xcheck:jni | Registro real de la variante de host, controles, hilo ajeno y ByteBuffer centinela de 8192 bytes | 106 comprobaciones |

[Registro con objetos reutilizados](evidence/run.log) · [Reconstrucción sin caché](evidence/clean.log) · [ELF](evidence/elf.txt) · [Mapa de enlace](evidence/link.map). Las series se solapan y no se suman. Las pruebas enlazan [trampas de aborto](tests/guards.c) para los cuatro despachos DSP. probe solo recorre la planificación y nunca recibe una función de síntesis. Los centinelas quedaron intactos. Se comprobó la identidad de la biblioteca frente a una reconstrucción independiente desde los archivos versionados, además del doble enlace en cada ejecución.

## ABI y límites

- NDK r27c 27.2.12479018, Android API 24 arm64-v8a, Clang 18.0.3. ELF64 DYN little endian con cuatro LOAD de alineación 16 KiB, NOW, RELRO y pila NX. Dependencias libc y libdl. [Lista de exportaciones](exports.map) cerrada a JNI_OnLoad. [Registro](src/jni.c) de cinco métodos de org.mwave.seqtik.lab005.LabBridge. El host privado debe preservar nombre y firmas de la clase. No se enlaza el NativeSynth JNI de BASS303 ni el de Felucca.
- [Banco](src/bench.c) con hasta cuatro slots. Cada open recibe clave, frecuencia 44100 y programa 0. Devuelve un long positivo o error negativo. Cada contexto se reserva al abrir, fuera del trabajo de bloque, y conserva su dirección hasta close. Los handles tienen generación monotónica de 55 bits, clave de 6 bits y slot de 2 bits. Se comprueba el token completo y se rechaza el agotamiento de generaciones. Son identificadores locales a una carga en proceso, sin garantía entre procesos. No exponen punteros.
- Un hilo nativo de plataforma por banco, desde el primer open hasta el último close. Se comprueba la marca local del hilo en cada acceso, con exclusión atómica sin espera. Un segundo hilo no hereda propiedad por reutilización del identificador del SO. Si el propietario sale sin cerrar, descartar el proceso. Al cerrar se invalida el handle antes de liberar. release baja gates y no garantiza silencio instantáneo.
- Estados 0 OK, −1 BAD, −3 BUSY, −4 UNSUPPORTED, −5 CLOSED, −6 OWNER, −7 SEALED y −8 RESOURCE. Las notas y velocidades de ataque usan 1..127. La clave exigida por cada control tiene que coincidir con la del handle. La clave 1 queda fuera del laboratorio.
- probe admite entre uno y cuatro handles distintos y vivos. ByteBuffer directo, escribible, orden nativo, alineación float, posición cero y límite mínimo de 8 × frames. Rechaza antes de despachar si la lista o el buffer no son válidos. La clase Java comprueba orden, límite y escritura. El código C verifica dirección, alineación y capacidad. No compartir ni cambiar el buffer durante una llamada.
- Se aceptan 32..1024 frames en múltiplos de 32, sin relleno ni redondeo. BASS303 usa tramos de hasta 256 y los otros motores bloques de 32. Para una instancia de cada uno, probe devuelve 13 pasos con 128 frames y 25 con 256. La ruta cerrada prevé acumulación mono centrada en float estéreo, divisor provisional 32768 para enteros y 1/4 fijo por parte. Es una hipótesis pendiente de calibración. No hay limitador, validación acústica ni garantía de polifonía conjunta.

## Identidad y reutilización

| Clave | Fuente | Perímetro |
|---|---|---|
| 2 | [X0X BASS303 1.1.0](../dsp-lab-002/README.md) | 12 potenciómetros, mono por instancia, accent ≥100, slide por solape y protección ante off atrasado |
| 5 | [SLOOP 2.8](../dsp-lab-004/README.md) | 16 descriptores de ensayo, tune16/decay/crush. Sin kits PCM |
| 3 | MELODEE 1.4.5 Prophet | Solo INIT, ocho offsets de F04 |
| 4 | MELODEE 1.4.5 CZ-1 | Solo INIT, E0..E7 devuelven UNSUPPORTED |

El [registro anterior](../dsp-lab-003/providers.json) permanece inactivo e intacto. [inputs.sh](inputs.sh) compara [huellas de binarios, evidencias y licencias](prior.sha256), los manifiestos previos, tablas y SHA-256 de los cuatro objetos con los logs aceptados. Se reutilizó core.o desde [1317d83](https://github.com/josxtm/SEQTIK-ANDROID/tree/1317d83dc04f1ae672bdf3b1d731105c10522fd6/research/dsp-lab-002) y sloop.o, prophet.o y cz.o desde [4077345](https://github.com/josxtm/SEQTIK-ANDROID/tree/4077345e22e81df1ecdffb13f01910368c72cd55/research/dsp-lab-004). No se repitieron sus campañas F04.

El singleton previo de BASS303 se sustituye por [un adaptador por contexto](src/bass.c). Los tres ELF previos no exponen private_block32. En copias de los objetos de enlace se renombran esas entradas locales y se hacen visibles únicamente al enlazador mediante llvm-objcopy. El [adaptador tipado](src/adapter.c) conserva la declaración track_t del motor correspondiente. [Comparación ELF previa al enlace](tests/sections.py) de las secciones asignables, incluidos código y datos. Coinciden 7/7 para SLOOP, 10/10 para Prophet y 7/7 para CZ. Los símbolos se vuelven locales al enlazar la biblioteca común. Estos cambios de enlace no modifican las fuentes ni los ELF de F04.

## Licencias y reproducción

GPL-3.0-only para el conjunto. Se mantienen los [avisos de BASS303, MIT de Open303 y NOTICE de schwung-303](../dsp-lab-002/licenses) y los [avisos de MELODEE y SLOOP](../dsp-lab-004/NOTICE.md), incluidos [BSD-3-Clause uPD933 y Apache-2.0 MSFA](../dsp-lab-004/licenses). Los textos GPL coinciden. El árbol de este commit contiene las fuentes correspondientes, las adaptaciones de 29/12/2026 y el procedimiento de compilación. Conservar estos directorios al redistribuir. No incluye bancos Sequential/Casio ni kits grabados.

Para reproducir desde un checkout del mismo commit, conservar research/dsp-lab-002, research/dsp-lab-003/providers.json y research/dsp-lab-004 junto a este directorio. Linux x86_64, Bash, NDK r27c, Python 3, GCC con UBSan, qemu-aarch64 y JDK 21. Definir ANDROID_NDK_HOME, JAVA_HOME y opcionalmente QEMU. Ejecutar aquí

```sh
sha256sum -c SHA256SUMS
bash build.sh
```

El script no descarga componentes. Si no existen los objetos en caché, los reconstruye a partir de las fuentes anteriores y exige los hashes originales. Los productos de réplica quedan en out/. El código Java de pruebas usa la JVM de host con source/target 8. La compatibilidad con el host privado, SDK y ART queda pendiente.
