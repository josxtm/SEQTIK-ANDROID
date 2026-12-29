# DSP-LAB-006 · Candidato ARM64 para validación musical en tablet

**Compilado y reproducido. ART, render, escucha y rendimiento pendientes.** Continuación del [cierre 005](https://github.com/josxtm/FM1-USB-MULTIBOOT-/pull/276#issuecomment-8181171012). La [biblioteca 006](arm64-v8a/libsq_lab006.so) pesa 83224 bytes. SHA-256 `7b5d0ff78d87f9f9ad72cef989418ec087dca3d5f799a7cbe6175e321fb528d5`.

El [binario 005](../dsp-lab-005/arm64-v8a/libsq_lab005.so) sigue sellado, SHA-256 `f023ba8c493dfc06cfe59eb63b5c7fe6796b758111687afe3ee1e5ae28c4f05e`. Se verifica todo su manifiesto. El cambio está confinado a research/dsp-lab-006. Felucca, Native Synth, el registro, la aplicación y las cuatro compilaciones F04 se conservan. Sin bibliotecas de salida, reproductor, APK, integración ni merge.

## Revisión de escalas y suma

005 proponía dividir todos los enteros entre 32768 y aplicar 1/4. Los tres bloques ya suman voces y sus unidades difieren. [006](src/levels.h) toma como referencia nominal la parte completa. Para cada valor usa `(raw / referencia) × 0,125` en float, con idéntica ganancia en solo y MIX4. Estas referencias son hipótesis para medir, sin garantía de pico máximo ni equivalencia perceptiva.

| Clave y perfil | Referencia | Evidencia y límites |
|---|---:|---|
| 2 · X0X BASS303 | 1 | [Float mono](../dsp-lab-002/upstream/bass303.c#L681), 12 parámetros, accent desde 100, slide al solapar. Drive y resonancia exigen comprobación. |
| 5 · SLOOP DRUM SYNTH | 196608 | [32768 por voz](../dsp-lab-004/src/sloop.inc#L277) × 6. Solo 16 descriptores de ensayo F04. |
| 3 · MELODEE Prophet | 240000 | [2 × VOICE_FS](../dsp-lab-004/src/prophet.inc#L377) × 5 y acoplamiento DC tras la suma. INIT y ocho offsets. |
| 4 · MELODEE CZ-1 | 768000 | [4 × VOICE_FS](../dsp-lab-004/src/cz.inc#L269) × 8. INIT, setters bloqueados. |

[Modelo F04](../dsp-lab-004/src/model.h) con VOICE_FS de 24000 y [bloque común](../dsp-lab-004/src/provider.c). Cuatro referencias simultáneas del mismo signo suman 0,5 (−6,02 dBFS). Sin normalización dinámica, recorte ni limitador. Un valor no finito, una parte por encima de cuatro veces su referencia o una suma final fuera de ±0,5 anulan **todo** el bloque. Se borra el destino ya validado, se revoca la admisión y se exige cerrar todos los contextos tras FAULT. El rechazo por argumentos o permiso puede dejar datos previos. El host debe descartar cualquier resultado distinto de OK y silenciar la salida.

## Contrato de la sesión privada

- [Ocho firmas JNI](src/jni.c) en org.mwave.seqtik.lab006.LabBridge, SONAME propio. Carga explícita por un host privado de confianza, proceso limpio y clases sin renombrar. La biblioteca no abre dispositivos. [LabBridge](src/LabBridge.java) conserva controles y probe. Solo se entrega una sesión por proceso y un hilo de plataforma propietario. Cuatro slots con generación, clave y exclusión sin espera. Nunca compartir el búfer ni modificar el arreglo durante una llamada.
- [TabletConsent](src/TabletConsent.java) exige acción afirmativa del operador, actividad enfocada, Android ≥24, proceso de 64 bits y configuración ≥600 dp. Es una comprobación operativa. La identidad física de la tablet y del host debe verificarse aparte. El tamaño de pantalla no acredita hardware real. No cargar en emuladores ni en procesos ajenos. El host controla la autorización y puede sustituir clases, por lo que este diseño no protege frente a un host malicioso.
- Una confirmación dura 30 s y habilita un intento de arm. Se admite un solo motor o exactamente 2,5,3,4 con todos los handles vivos. [Caducidad nativa](src/admission.c) de 15 minutos con CLOCK_BOOTTIME. Pérdida de foco, pausa, destrucción, stop, apertura o cierre efectivos desarman la sesión. El host corta también la salida y la cola ante cualquier interrupción. Un bloque en curso puede haber avanzado estados internos. Desechar la sesión y reabrir desde INIT.
- [Planificador y render](src/bench.c) a 44100 Hz, programa 0, 32..1024 frames en múltiplos de 32. BASS303 en tramos ≤256, los demás en bloques de 32 sin avance adicional. Plan MIX4 de 13/25 pasos para 128/256. Antes del primer núcleo se verifica perfil, generación y destino. ByteBuffer directo, escribible, nativo, alineado a cuatro bytes, posición cero, límite y capacidad ≥8 × frames. La suma usa memoria mono preasignada y entrega float32 L=R intercalado solo tras verificar el bloque. Sin asignación explícita de memoria en el bucle C. JNI y el reloj forman parte del coste pendiente.
- meter(0) devuelve el pico acumulado de la mezcla en millonésimas, meter(2..5) el de cada contribución tras ganancia. meter(1) indica 0 limpio, 1 fallo de suma o 2..5 motor. Registrar tras parar y antes de cerrar. Los picos son diagnósticos, pueden incluir contribuciones de bloques descartados y no cuantifican el exceso rechazado.
- El control final no detecta necesariamente desbordamientos o conversiones inválidas dentro de un núcleo. En particular revisar filtros, acumuladores y transitorios en tablet. La rama DN_CLAP de SLOOP desplaza un entero con signo y queda fuera de los descriptores actuales (src 0..4). No ampliar kits sin revisión. Ninguna prueba aquí acredita seguridad acústica, tiempo real o ausencia de fallos durante render.

## Evidencias y reproducción

[Registro con caché](evidence/run.log) y [réplica limpia](evidence/clean.log) con ELF, [mapa](evidence/link.map) e [informe](evidence/elf.txt) idénticos. Android NDK r27c API 24, AArch64 LE, segmentos LOAD alineados a 16 KiB, NOW/RELRO/NX. Solo JNI_OnLoad exportado. Dependencias libc y libdl. [Entradas](prior.sha256) y [manifiesto](SHA256SUMS). Reutilizados 4/4 objetos F04 por SHA. Secciones asignables idénticas tras renombrar símbolos privados de copias de enlace (7/7, 10/10 y 7/7).

- QEMU ARM64 pasó 527 comprobaciones de controles, propiedad, perfiles, centinelas y límites escalares. Repetición con UBSan en el banco ARM64 y 523 comprobaciones host. Ensayo separado de caducidad y fallo del reloj simulado.
- VM simulada ARM64 pasó 94 comprobaciones con permiso simulado, ocho firmas y siete entradas ejercitadas. JVM Linux con -Xcheck:jni pasó 110 controles y diez planes en seco. Compilación Java contra android.jar. Sin ejecución de Activity ni ART.
- [Trampas en pruebas](tests/guards.c) para el render y los núcleos. Sin invocar render0, generar audio, WAV ni muestras. [Campaña única](campaign/README.md) con [30 corridas NOT_RUN](campaign/performance.csv) y [acta vacía](campaign/receipt.json).

Desde este directorio en un checkout completo, Linux x86_64, Bash, Python 3, GCC con UBSan, qemu-aarch64 y JDK 21. Definir ANDROID_NDK_HOME (27.2.12479018), JAVA_HOME, ANDROID_JAR (platform-35_r02/android.jar, SHA verificado por el script) y opcionalmente QEMU. Ejecutar `sha256sum -c SHA256SUMS` y `bash build.sh`. El script trabaja sin red, reconstruye objetos ausentes exigiendo las huellas de F04 y compara el binario con el publicado. Los resultados locales quedan en out/.

GPL-3.0-only. Adaptación del puente 005 del 29/12/2026. Conservar fuentes y [avisos de BASS303 y Open303](../dsp-lab-002/licenses), [NOTICE de F04](../dsp-lab-004/NOTICE.md) y [licencias](../dsp-lab-004/licenses) MIT en 002, BSD-3-Clause y Apache-2.0 heredadas en 004. Sin bancos ni kits grabados.
