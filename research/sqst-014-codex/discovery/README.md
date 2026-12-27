# SQST-017B · Felucca 1.8.4

**13 motores activos y 71 presets de fábrica navegables.** El FWSC fijado por SOUND LAB incluye 14 posiciones de motor y 72 filas de preset. La posición 1 está retirada. SAMPLE 1 es una copia de SAMPLE 0. Se cuentan identidades seleccionables, sin afirmar que cada par produzca audio distinto.

[Catálogo JSON](felucca-1.8.4.json) · [Resultado estático](evidence/static.log) · [Fuentes cotejadas](evidence/source-sha256.json) · [Pruebas](evidence/check.log) · [Perfil de arranque R7](../DISCOVERY.md)

| ID | Motor | Filas | Seleccionables | Observación |
|---:|---|---:|---:|---|
| 0 | ANALOG | 12 | 12 | ACID es el estado de arranque de P1 |
| 12 | FM6 | 8 | 8 | F1–F8, PAD en P2 |
| 2 | PHASE | 6 | 6 | |
| 3 | LOFI | 5 | 5 | PULSE LD en P3 |
| 4 | SAMPLE | 4 | 3 | IDs 0 PIANO, 2 FLUTE y 3 SAX |
| 5 | VOICE | 4 | 4 | Implementación formant |
| 6 | TRIO | 5 | 5 | |
| 7 | WHEEL | 5 | 5 | |
| 8 | GRAIN | 4 | 4 | Usa FLUTE, SAX y PIANO incluidos |
| 9 | PHYS | 9 | 9 | HAND DRUM y TOMS pertenecen a PHYS |
| 11 | NOISE | 4 | 4 | |
| 13 | SLICE | 2 | 2 | CHOP y STUTTER usan BREAK incluido |
| 10 | DRUM | 4 | 4 | DRUM KIT en P4, DEEP KIT, TIGHT KIT y PERC KIT |
| | Total | 72 | 71 | |

## Procedencia y alcance

[Release oficial v1.8.4](https://github.com/hugelton/Felucca/releases/tag/v1.8.4) · [árbol fuente](https://github.com/hugelton/Felucca/tree/a099e112dafc1654127ad5c9e560257dd0d31159) · [registro de motores](https://github.com/hugelton/Felucca/blob/a099e112dafc1654127ad5c9e560257dd0d31159/firmware/src/engines.c) · [protocolo](https://github.com/hugelton/Felucca/blob/a099e112dafc1654127ad5c9e560257dd0d31159/web/EDITOR_PROTOCOL.md)

El generador coteja los SHA-256 de los tres artefactos publicados y 287 archivos del árbol extraído contra el tarball. El inventario acredita procedencia. La revisión funcional se concentra en las implementaciones y rutas de catálogo, compilación, selección y carga. No se recompiló el firmware. Los tres hashes, las revisiones de fuente y motores y todos los desplazamientos constan en el JSON.

1. El método de empaquetado oficial de tools/build.py y tools/fm1pkg_make.py aplicado al APP publicado reproduce exactamente 518 556 bytes del FWSC a partir del byte 17 716. El pin completo del FWSC de 610 286 bytes coincide con SoundContract.
2. En la APP, firmware/app.ld sitúa XIP en 0x02000120. El vector en 0x4283c apunta a descriptores engine_t. Se comprueban nombre, páginas, puntero de tabla (+172), número de filas (+176), puntero de render (+192) y orden de navegación. Cada preset_t ocupa 24 bytes. Se leen nombre y E0…E7 y se contrastan los nombres en orden con los 12 módulos y tools/gen_samples.py para SAMPLE. Las categorías proceden de firmware/src/category.c. Los offsets solo son válidos para estos hashes.
3. firmware/src/core.h y engines.c, junto al vector real, acreditan la variante con SLICE, sin FM4 activo y sin ADPCM. Las tablas de las variantes excluidas no amplían la lista. Los ocho DIGITAL históricos se convierten a FM6 OWN mediante fm4_convert.c y ui.c, conservando una referencia FM6. El ID 1 del vector contiene «-» y cero presets.
4. ui.c (preset_orig, preset_rank, preset_shown, apply_preset_to y midi_pc_load) omite el alias retirado TRANH. Las dos filas PIANO coinciden byte a byte. El antiguo preset SAMPLE 4 PERC deriva a DRUM. SET/SRC 4 deriva a PIANO. Las fuentes incluidas tienen 5, 3 y 3 zonas respectivamente y BREAK tiene 44 100 frames. El catálogo describe dependencias sin exportar audio. No se acredita la calidad de las muestras mediante esta inspección.
5. eng_drum.c y params.c distinguen 9 valores KIT canónicos entre 12 posiciones. HAND, CYM y H+CYM se convierten a 66, 10 y 77. Los kits y las piezas por nota no se suman a los cuatro presets. eng_fm6.c y fm6_vbank.c separan OWN y las 32 voces B1–B32. upreset.c admite 32 presets locales, enumerables con UP_LIST 16 y recuperables mediante UP_LOAD 20. Los tres slots USR, el banco FM6 y los presets locales dependen del contenido del dispositivo. Se desconoce su ocupación y quedan excluidos del catálogo de fábrica.

## Selección y comprobación

El identificador estable combina SHA-256 del FWSC, engineId y presetId. Los nombres repetidos en motores distintos permanecen separados. Program Change usa el ordinal visible desde cero dentro del motor activo. Por ejemplo, PC 1 de SAMPLE carga FLUTE, ID 2. DRUM cambia solo KIT. FM6 acepta PC 0–7 de fábrica y 8–39 para voces válidas del banco. No se usa PC para cambiar de motor.

El selector de R7 incorpora **Catálogo de fábrica · comprobar** tras importar el FWSC. Permite casillas individuales, motores completos acumulables, todos y ninguno. La selección de diagnóstico se conserva en memoria durante la sesión. Al abrir el catálogo se desmarca la selección de arranque para evitar capturas accidentales. Worker exige la admisión local, vuelve a leer y verificar el archivo y valida el pin del catálogo y la biblioteca JNI. Un firmware desconocido se rechaza. Cada nuevo formato requiere perfil, evidencia y transporte propios.

**Cargar y comprobar** crea una máquina STOCK 0.6.0 temporal, intérprete a 240 MHz, USB virtual de fm1-soc. En firmware/src/editor.c, INFO 1 identifica versión, dimensiones y motores. NAMES 10 devuelve nombres crudos y páginas de cada motor activo. TRACK 27 fija la pista 0. Para cada par solicitado PRESET 8 cambia motor y preset y TRACK_DUMP 29 relee pista, IDs y 114 parámetros. Se cotejan E0…E7 del volcado v14 con la tabla. ui.c aplica el sonido conservando ajustes de pista. El acuse por sí solo resulta insuficiente. La sesión termina sin persistir el estado. No envía notas, ni interactúa con puertos reales, ni exporta PCM. Error, timeout, reset o discrepancia impiden confirmar el plan. El servicio conserva su límite de 180 segundos y la cancelación.

El estado BINARY_VERIFIED_DEVICE_PENDING certifica exclusivamente evidencia estática. La prueba de protocolo usa respuestas de control construidas en memoria. Falta ejecutar el transporte en la tablet, verificar los tiempos y acreditar la carga efectiva. El plan de diagnóstico aún no alimenta la extracción WAV. Las cuatro rutas R7 y la puerta SQST-015 continúan separadas. Sin APK nueva. El empaquetado está bloqueado en esta rama hasta asignar la identidad R8 y actualizar su prueba de inventario, manteniendo intacta la de R7.

## Reproducción sin APK

Desde research/sqst-014-codex, usar el tarball oficial extraído con un nivel de directorio eliminado, el checkout STOCK fijado en native.sh, NDK r27c, Rust con destino aarch64-linux-android y dependencias locales, SDK 36, JDK 17 y android-all de API 36. R7_CLASSES_ROOT apunta al directorio out de clases acreditadas R7 con classes y stdlib.jar. ROBO_SDK contiene el JAR indicado en check.sh.

```sh
python3 discovery/catalog.py "$SOURCE_DIR" "$SOURCE_TAR" "$APP_BIN" "$FWSC"
bash native.sh --discovery-only
bash discovery/check.sh "$FWSC"
sha256sum --quiet -c SHA256SUMS
```

El hash ELF del registro identifica solo el adaptador de prueba. No se adjuntan binarios, firmware ni archivos sonoros.

## Validación física pendiente para R8

En la tablet admitida sin sincronización, importar el FWSC fijado y abrir el catálogo. Comprobar 71 casillas. Cargar SAMPLE 2 y comprobar el retorno de FLUTE. Repetir con FM6 PAD y DRUM DEEP KIT juntos, después con dos motores completos y finalmente con todos. Registrar resultado, tiempo y cualquier discrepancia. Cancelar un intento y verificar reintento limpio. Confirmar que no han aparecido WAV, que las muestras históricas se conservan y que EMPEZAR exige volver a elegir y confirmar una parte. Mantener SQST-015 antes de cualquier extracción masiva.
