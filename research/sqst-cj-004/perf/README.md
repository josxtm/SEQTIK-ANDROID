# SQST-011 · Instrument Lab ARM64

Experimento derivado de [H16](https://github.com/josxtm/SEQTIK-ANDROID/tree/8d607070c59ffb42c08b629740c6e5bcc4ca7c15/research/sqst-cj-004). Mantiene el intérprete STOCK 0.6.0, Felucca 1.8.4 local con pin, una instancia, estéreo F32 44100 Hz y bloques de 128–1024. APK debug separada `org.mwave.seqtik.instrumentlab.perf011`. Solo para el ensayo supervisado del propietario. [Procedimiento A/B](PROTOCOL.md). F04 NO GO.

## Diagnóstico

El ensayo del propietario con 128 frames dio **11169 f/s** (25,33 % del objetivo), hilo 95,8 %, render 10,68 ms de media, máximo 264,13 ms, jitter máximo 281,78 ms, 197 underruns. Heap nativo 93 MiB y JVM 14 MiB. RMS 0,02286, pico 0,1969 y cero descartes MIDI. Usamos estos datos como referencia comunicada y no como captura local.

El intervalo implícito es 11,46 ms por bloque. El render ocupa aproximadamente 93,2 % si ambas medias representan la misma ventana. Incluso eliminando toda espera y trabajo exterior solo daría unos 11985 f/s. La prioridad es reducir el coste dentro del render al menos 3,68×. Para el conjunto hacen falta 3,95×. La media agregada por sí sola no distingue arranque, CPU del invitado, MMIO o JNI. La nueva instrumentación separa los tiempos de [régimen](PROTOCOL.md) sin trazar instrucciones, bloquear el GC con arrays críticos ni registrar eventos por muestra. Dos lecturas del reloj monotónico por llamada de 20000 unidades y dos por render en Rust. No se descuentan del resultado las perturbaciones del propio instrumento.

## Revisión y decisiones

- Revisados EMULATOR LAB [headless](https://github.com/josxtm/FM1-USB-MULTIBOOT-/tree/36ce168056372541a617f70a419a45ee482d95ec/fm1-practice/knowledge-base/emulator/headless) y [evaluación 0.6.1](https://github.com/josxtm/FM1-USB-MULTIBOOT-/tree/ac1e8da66009d1ea49fe6491af206b099b580cb3/fm1-practice/knowledge-base/emulator/headless/evidence/FM1-EMU-UPGRADE-061). Sus adaptadores USB/PCM24, WASM y resultados de otros hosts no acreditan una ventaja en este intérprete. Conservamos [6aa02258](https://github.com/joakimeriksson/fm1-emu/tree/6aa022580b3f264b58ff60a73896436c0775c5e8).
- STOCK ya usa bloques decodificados, microoperaciones simples y cuidadosas, invalidación de código en RAM, tick y límites de interrupción, atajo de cuenta atrás, sondeo de bucles y espera inactiva. Se mantienen los tres crates sin cambios en src, los accesos a RAM y MMIO, cuotas, slices de 1024, avance de 20000, DMA, 240 MHz y política de errores. Solo se suprime la emisión de cfg(native_jit) en el build.rs generado del núcleo. H16 lo compilaba con la opción de ejecución apagada. No se fuerza un modelo de CPU, alineación, fast-math ni extensiones opcionales.
- El workspace DJ003 omitió el LTO del Cargo.toml original. H16 usa release Rust con opt-level=3, sin LTO global explícito. PERF usa opt-level=3, LTO completo y una unidad de generación. Ambos usan NDK r27c Clang -O2 para el C JNI, destino AArch64 API 31, secciones no usadas descartadas, RELRO/NOW, pila no ejecutable y alineación de 16 KiB. Gradle debug empaqueta la biblioteca optimizada. La compilación no es una medición en Android.
- Cola preasignada para 16384 muestras. Conversión por los dos tramos contiguos sin reordenar ni rellenar frames válidos. El desensamblado muestra SSHLL y SCVTF vectoriales con escala 2⁻¹⁵. Se preserva una copia acotada JNI, sin mantener memoria Java fijada mientras corre el intérprete. El destino FloatArray se envía directamente a AudioTrack, suprimiendo dos pasadas de copia (2048 bytes por bloque de 128, 705600 bytes/s de carga copiada a tasa nominal). La API ByteBuffer permanece disponible.
- El diagnóstico reutiliza seis long por sesión, leídos inmediatamente por el hilo propietario. Se mantienen exclusión, validación de generación, sincronización de cierre, cola de órdenes, Panic y drenaje. Se ajusta el volumen solo al cambiar y se actualiza el texto cada 500 ms y al final, antes cada 250 ms. Sin cambios en LabActivity ni controles. El máximo de jitter histórico mide separación entre inicios de render y también puede incluir espera de salida.

## Reproducción en Linux x86_64

Desde research/sqst-cj-004 con JDK 21 completo, Gradle 8.11.1, SDK 35 y Build Tools 35.0.0, NDK r27c, Rust 1.100.1 con std aarch64-linux-android, GNU patch, gcc y Python 3. Exportar JAVA_HOME, ANDROID_HOME y ANDROID_NDK_HOME. Mantener el objeto Git b56de23c445e8ea62d856882b1abe1ed15654f84 de #65 disponible. El checkout externo aporta solo los tres crates del commit indicado, sin firmware. El script comprueba la huella de la estática PERF antes del enlace. El APK debug local dependerá de la clave de firma.

```bash
git clone https://github.com/joakimeriksson/fm1-emu.git /tmp/fm1-stock-011
bash perf/native.sh /tmp/fm1-stock-011 ref
bash perf/native.sh /tmp/fm1-stock-011 lto
bash prepare.sh /tmp/fm1-stock-011
bash perf/audit.sh
(cd generated/perf && cargo test --offline --locked --release -p sqst-bridge --lib)
gradle assembleDebug testDebugUnitTest lintDebug
bash verify.sh
bash perf/jni.sh
python3 perf/compare.py
```

[Auditoría de flags y ELF](results/audit.txt) · [símbolos](results/elf.txt) · [PCM](results/pcm.txt). La estática de referencia y el SO de referencia reproducen exactamente los dos pines de H16. `llvm-size` reporta text 3087478 → 3008155 → 2828627 bytes (ref, LTO, PERF). Este cambio de tamaño no es una medida de velocidad. Las dos advertencias Rust de STOCK al omitir native_jit se refieren a una variable y dos métodos de perfil sin uso. El símbolo más próximo en el desensamblado del ELF despojado es nClose, no identifica la función interna de conversión.

## APK experimental y controles

**SEQTIK-SQST-011-arm64.apk** · 5745677 bytes · SHA-256 `6558a2a0dad812b80f1dd6caaee966dbbf0eaf9156753bf5d6ee5f3ea0e273d4`. [Recibo](results/SEQTIK-SQST-011-arm64.apk.sha256). [Verificación](results/verification.txt) de firma debug v2, ZIP, alineación 16 KiB, biblioteca ARM64 única, cinco JNI, pin en DEX, sin permisos solicitados ni recursos de firmware. Sin comparación con bytes privados del firmware. El SO mide 3252928 bytes frente a 3520536 en H16. No hay segmentos W+X ni importación de mprotect. Se mantiene mmap de libc. La revisión estática no certifica el estado del proceso en ejecución.

Pasaron [6 controles JVM heredados](results/TEST-org.mwave.seqtik.lab.InstrumentTest.xml) y [2 nuevos](results/TEST-org.mwave.seqtik.lab.TimingTest.xml). Los nuevos comprueban separación de arranque, plazos, acumulación de underruns, cuatro bloques y un déficit de 11169 f/s. La [regresión Rust](results/pcm.txt) recorre las 65536 entradas i16 con comparación bit a bit contra la conversión anterior, incluye cruce de cola, parcial y vacío. No arranca firmware. No se generó sonido ni se utilizó hardware.

El primer intento Gradle encontró solo JRE. Se completó el JDK 21 con el paquete Debian de la misma versión. SDK Platform-Tools ausente, sin aceptar licencias adicionales ni usar adb. Esto no afecta a las comprobaciones estáticas del APK.

[Gradle](results/gradle.txt) 52 tareas ejecutadas, [lint](results/lint.txt) 0 errores y 16 avisos (ABI ChromeOS, manifiesto y textos de la actividad). Sin emulador Android ni prueba física.

## Comparación controlada de CPU

Linux x86_64, Intel Xeon Platinum 8573C compartido. [Datos brutos](results/compare.txt). Tres rotaciones de orden, una pasada inicial descartada para tiempo y cinco medidas por rotación. Mediana de 15 tiempos de pared en ms por 400 llamadas de 20000 unidades. Los programas mínimos de instrucciones PI32v2 usan la misma Machine, sin paquete musical, DAC ni JIT. Las 162 firmas de control concuerdan con la secuencia de referencia (PC, registros, contador de instrucciones y ciclos acumulados cada 20000 unidades). No cubren todo el estado del chip ni equivalencia de un arranque real.

|Prueba|H16 ref|LTO y una unidad|PERF 011|Reducción de tiempo respecto a ref|
|---|---:|---:|---:|---:|
|Suma y salto|66,21|61,18|57,56|13,1 %|
|Suma, escritura y lectura RAM|66,45|61,60|61,92|6,8 %|
|Suma y lectura GPIO|139,30|131,69|131,75|5,4 %|

En estas cargas el acceso al periférico cuesta más que la ruta de RAM. No conocemos la frecuencia de esos accesos en Felucca. La dispersión del host impide interpretar las pequeñas diferencias de LTO frente a PERF como ganancias fiables. Se elige PERF por excluir el backend JIT, reducir tamaño y mantener las firmas. Las pruebas invocan la máquina directamente, sin incluir el cronometraje del adaptador.

[JNI aislado](results/jni.txt) con OpenJDK 21 -Xint, C real y operación de memoria neutra en lugar de la máquina. Medianas de nueve series de 50000 pares render+diag, 263/389/462/625 ns para 128/256/512/1024. Incluye validaciones de longitud, propagación del error y centinela. No incluye ART ni AudioTrack. No justifica arriesgar la semántica ampliando los pasos de la máquina o la latencia predeterminada.

**Resultado**. Se entrega una candidata medible. La magnitud observada en el banco no permite pronosticar la mejora de 3,95× requerida. La tasa ARM64 real, los underruns en régimen, la continuidad musical y la división exacta del coste en Felucca siguen pendientes del propietario. Coste adicional 0 €. Sin fusión ni apertura de F04.
