# DSP-LAB-004 · F04 · tres bibliotecas Android ARM64

**ARM64_BUILT** para SLOOP DRUM SYNTH, MELODEE PROPHET INIT y CZ-1 INIT. [Encargo](https://github.com/josxtm/FM1-USB-MULTIBOOT-/pull/276#issuecomment-8179201691) · [Plan anterior](../dsp-lab-003/NEXT.md) · [Procedencia y licencias](NOTICE.md) · [SHA-256](SHA256SUMS).

| Biblioteca descargable | Entrada C única | Bytes por contexto | Voces por contexto | QEMU con objeto de entrega | QEMU UBSan | Host UBSan |
|---|---|---:|---:|---:|---:|---:|
| [SLOOP 2.8](arm64-v8a/libsq_sloop.so) | sq_slds_f04 | 1936 | 6 | 3247 | 3247 | 3247 |
| [Prophet 1.4.5](arm64-v8a/libsq_prophet.so) | sq_melp5_f04 | 1576 | 5 | 1992 | 18377 | 18377 |
| [CZ-1 1.4.5](arm64-v8a/libsq_cz.so) | sq_melcz_f04 | 1944 | 8 | 198 | 202 | 202 |

Las tres columnas finales cuentan comprobaciones de controles superadas en cada configuración. Hay solapamiento entre ellas. El ejecutable estático NDK bajo qemu-aarch64 usa el mismo .o que el enlace del .so. La segunda variante ARM64 usa UBSan en modo trap. La tercera usa GCC y UBSan fatal bajo Linux x86_64. Ambas variantes instrumentadas incluyen controles internos adicionales para Prophet y CZ y barreras de aborto para impedir render. No se cargaron las bibliotecas mediante el enlazador Android ni ART. Sin certificación acústica, mediciones de carga, audio, muestras, APK, integración ni merge. Coste adicional cero.

## Evidencias

| Motor | Pruebas y compilación | ELF | Mapa | Secciones del objeto |
|---|---|---|---|---|
| SLOOP | [log](evidence/sloop.log) | [ELF](evidence/sloop.elf.txt) | [map](evidence/sloop.map) | [secciones](evidence/sloop.sections.txt) |
| Prophet | [log](evidence/prophet.log) | [ELF](evidence/prophet.elf.txt) | [map](evidence/prophet.map) | [secciones](evidence/prophet.sections.txt) |
| CZ-1 | [log](evidence/cz.log) | [ELF](evidence/cz.elf.txt) | [map](evidence/cz.map) | [secciones](evidence/cz.sections.txt) |

ELF64 little endian DYN AArch64 para API 24. Tres LOAD por biblioteca con alineación 0x4000, RELRO, NOW y pila NX. Dependencias libc y libdl. Solo .data.rel.ro para la tabla de funciones en las secciones de datos reubicables de cada objeto. Sin estado DSP mutable global, JNI ni altas de proveedor. Se comprueba cada exportación con llvm-nm. Los mapas conservan private_block32 y los núcleos correspondientes, algunos integrados por el optimizador en esa función. Los mapas omiten el directorio absoluto de los objetos de arranque del NDK.

## Contrato de laboratorio

[control.h](src/control.h) define una tabla versión 1. Cada entrada devuelve una vista constante. El llamante reserva bytes con la alineación indicada, en una dirección estable por parte y con un único hilo propietario. No copiar estados vivos. Solo preset 0. init inicializa o reinicia, set_e valida, note_on y note_off usan números 1..127 y velocidades de ataque 1..127. release baja gates, close limpia e invalida el contexto. Reiniciar exige init explícito. No hay cargador, puente Java, registro ni salida pública. El bloque privado de 32 frames a 44100 Hz permanece fuera de la tabla y no fue invocado.

- **SLOOP**. E0 afinación en dieciseisavos de semitono de −384 a 384, E1 índice de decay 0..7, E2 byte de crush 0..255. Se aplican al siguiente golpe. Se comprobaron los 16 destinos, semillas, robo del más antiguo y choke de 46 por 42 o 44. El off retira el gate lógico y no trunca una percusión de disparo único.
- **Prophet**. INIT de 133 bytes y ocho offsets con signo. E2/E3 admiten ±24 y el resto ±63. Se comprobaron caché de controles, reutilización en legato, límite serial de cinco voces y, en pruebas internas, los 16384 códigos de bend. El bend no es un setter público. No hay edición de programas externos.
- **CZ-1**. INIT de 144 bytes, dos líneas y seis envolventes. E0..E7 devuelven UNSUPPORTED. No hay selector de bancos ni entrada de tonos. Se comprobaron la validación del formato interno, reset, retrigger y gates. La prueba interna cambia un campo en RAM para verificar la caché y el fin de las dos líneas.
- Los [ensayos](tests/controls.c) modifican cada uno de cuatro contextos y contrastan byte a byte los restantes. La asignación local de voces y el robo son de laboratorio. No se ha medido polifonía sostenida ni probado colas, escalado o continuidad de salida. Los resultados no autorizan la activación del registro ni sustituyen el ensayo posterior en tablet.

## Reproducción offline

Linux x86_64 con Android NDK r27c 27.2.12479018, GCC con UBSan, qemu-aarch64, Python 3 y Bash. Definir ANDROID_NDK_HOME y, si QEMU no está en PATH, QEMU con su ruta. Ejecutar en este directorio.

```sh
sha256sum -c SHA256SUMS
bash build.sh
```

[build.sh](build.sh) genera exclusivamente tablas matemáticas desde [src/tables.py](src/tables.py), compila con Clang 18.0.3 C11 -O2 sin fast-math ni contracción FP y enlaza dos veces por motor. Exige coincidencia binaria entre enlaces y con los ELF publicados si están presentes. Los productos de réplica se guardan en out/. Solo los ejecutables de control se lanzan durante la prueba. El script no necesita SDK, red ni acceso a las fuentes completas de firmware.
