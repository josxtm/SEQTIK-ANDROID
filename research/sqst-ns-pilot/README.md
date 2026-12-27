# SEQTIK Native Synth · piloto R1 ARM64

Adaptación experimental independiente de Felucca 1.8.4 para la tablet de referencia. **Enlace y firma verificados. Audio, equivalencia, rendimiento y estabilidad física pendientes.** La aplicación independiente `org.mwave.seqtik.nativeprobe` no sustituye SOUND LAB ni usa el sampler PCM de SEQTIK. Sin permisos Android, bancos externos, firmware ejecutable, acceso FM1, intérprete JieLi ni persistencia de audio.

[APK firmada](SEQTIK-NATIVE-SYNTH-PILOT-R1-arm64.apk) · [SHA256](SEQTIK-NATIVE-SYNTH-PILOT-R1-arm64.apk.sha256) · [Evidencias](evidence/) · [Fuentes originales y licencias](upstream.zip) · [Pruebas ARM64 para tablet](tablet-tests.zip)

## Alcance final

| Motor | ID original | Presets |
|---|---:|---:|
| ANALOG | 0 | 12 |
| FM6 | 12 | 8 |
| PHASE | 2 | 6 |
| LOFI | 3 | 5 |
| VOICE | 5 | 4 |
| TRIO | 6 | 5 |
| WHEEL | 7 | 5 |
| PHYS | 9 | 9 |
| NOISE | 11 | 4 |
| DRUM | 10 | 4 |
| **Total** | | **62** |

El [catálogo histórico](../sqst-014-codex/discovery/felucca-1.8.4.json) de 71 identidades permanece intacto. Se comprueba su huella y se genera una proyección para Android. Los índices 4 y 8 se reservan sin presets ni callbacks DSP. SLICE queda fuera de compilación. No hay cargador de bancos, ni sustitución sonora. Los descriptores requeridos por los tipos comunes no contienen PCM. El acceso residual a material ausente se considera un fallo fatal. No se asigna a otro motor.

## Implementación y evidencia

- NS-002 · a45aeada45b548d7cdfeb3f81b4cb1b887c34d24. Base [NS-001](../sqst-ns-001/) en 89188385ef3961e9072d0e33981528fd3e1fbb31. Opción B, una unidad C derivada del anfitrión de Felucca. Adaptaciones en el árbol temporal mediante prepare.py. HAL desconectada, NOR volátil, ranuras vacías, alineación y plegado de identificadores visuales de puntero. Sin cambios en los DSP autorizados, ADSR, modulación, mezcla o FX. No se modifica la distribución original.
- NS-003 · 6a809979c57383cefa779f752c54c52964af23bb. Restricción de despacho y selectores. Se comprueban nombres, posiciones y E0–E7 frente al código. Prueba de tablas sin arranque, 62 entradas y 1280 combinaciones inválidas rechazadas. Las referencias se conservan byte por byte.
- NS-004 · piloto Android. Enlace con --no-undefined, 11 métodos JNI, protección RELRO/NOW, segmentos de 16 KiB, sin inttoptr en IR optimizado. Esta inspección estática no acredita seguridad dinámica. Robolectric API 36, dos pruebas de controles y contrato de búfer sin cargar JNI. Firma v3 con el certificado experimental existente de Sound Lab R3, paquete separado. CRC, ABI, ausencia de permisos y correspondencia del .so comprobados.
- Un hilo propietario, pista 1, límite original compartido de ocho voces sujeto a motor y modo. Teclado multitáctil con velocidad manual, edición en reposo de E0–E7 según descriptor salvo SLOT de FM6. Cola acotada con liberación por saturación. Salida F32 estéreo a 44 100 Hz en bloques de 128 frames. Eventos a frontera de bloque, sin precisión por muestra. No hay integración con el secuenciador. La validación interactiva detecta actividad, pico y liberación, sin identificar el timbre ni aislar una cola previa de FX.

## Protocolo físico pendiente

1. Comprobar la huella, instalar el APK en T60_Pro_EEA ARM64, sin grabación ni sincronización y con el volumen bajo. Activar y esperar a Listo. Si se detiene por error terminal, cerrar el proceso antes de reintentar.
2. Recorrer las 62 selecciones. Pulsar Validar en reposo y anotar nombre, velocidad, voz, señal y liberación. La nota de prueba es 60 o 36 para DRUM. Verificar manualmente otras notas y velocidades 1, 64 y 127. Silencio o cola no permiten inferir por sí solos un fallo del DSP.
3. Probar acordes, notas repetidas, Liberar, cambio ANALOG → DRUM → FM6 → ANALOG, parámetros en reposo, parada y segundo plano. Verificar que no persisten notas. Evaluar colas de FX. Anotar CPU del hilo, PSS, p99 de render de los últimos 256 bloques, pico y delta de underruns durante diez minutos. Comparar con 2,902 ms por bloque. Toque a cola es una estimación desde el encolado, sin latencia del altavoz.
4. Regresiones separadas en la misma tablet. Descomprimir tablet-tests.zip en un directorio nuevo. Desde ese directorio con ADB autorizado, ejecutar únicamente contra la tablet de referencia.

```sh
adb push . /data/local/tmp/seqtik-ns-r1
adb shell 'cd /data/local/tmp/seqtik-ns-r1 && chmod 700 fe_host regress && sh tablet.sh'
```

El script verifica producto, ABI y hashes, y borra sus resultados temporales al salir normalmente. Solo comunicar estados y métricas. Los 122 casos de Felucca-Engines cubren seis motores. Se utilizan 88 de las 98 referencias de Felucca, con 62 presets y 26 pruebas adicionales de percusión, modos, efectos y mezcla. Se omiten cuatro entradas SAMPLE incluido el alias, cuatro GRAIN y dos SLICE. El efecto rítmico SLICER es independiente. Se omiten además dos comprobaciones auxiliares que usan SAMPLE y se acota el sorteo de motores de routing. No se reescriben goldens. Los ejecutables prueban los arneses C, no la ruta JNI a AudioTrack. El contador de instrucciones de macOS no acredita presupuesto en Android. **No se han ejecutado renders en el entorno de desarrollo.**

## Código fuente correspondiente y reconstrucción

Modificaciones de SEQTIK del 27 de diciembre de 2026 bajo GPL-3.0-only. Felucca © 2026 Leo Kuroshita, Hügelton Instruments. Sin afiliación oficial. upstream.zip incluye fuentes originales, LICENSE, LICENSING.md, LICENSES y avisos BSP. Las adaptaciones de cabeceras BSP conservan MPL-2.0. Se incluyen avisos en assets/licenses. Conservar con ambos binarios las fuentes de este directorio, [contratos y adaptador](../sqst-ns-001/src/), [matriz](../sqst-ns-001/matrix.json), [huellas](../sqst-ns-001/evidence/source-sha256.json) y catálogo histórico de la misma revisión.

Felucca a099e112dafc1654127ad5c9e560257dd0d31159, Engines MIT 9a304aac5b2c29b14f38b8c7777f2dea5531bb92, BSP 9670b5d34082700d0a7413eb6264abe1756c0ece. bundle.py documenta la preparación original. Para reconstruir basta upstream.zip con los 138 hashes de NS-001 comprobados al preparar.

Desde este directorio en Linux con JDK 21, Python 3, Pillow, fontTools, gcc, binutils y zip. Definir SDK (Android 36 y Build Tools 35.0.0), NDK (r27d), KEYSTORE y STOREPASS para firma con clave propia de una sola entrada. Para la prueba opcional definir DEPS con JUnit 4.13.2, Robolectric 4.16.1 y dependencias, y ROBO_SDK con android-all-16-robolectric-13921718.jar. Una firma propia requerirá instalación limpia del piloto si ya existe con otra clave.

```bash
export PATH="$SDK/build-tools/35.0.0:$PATH"
sha256sum -c SHA256SUMS
bash generate.sh
bash native.sh
bash check.sh
bash tests.sh
bash android.sh --classes
bash ui-test.sh
bash android.sh
python3 audit.py
```

La firma y las fechas de empaquetado pueden cambiar la huella al reconstruir. Las pruebas de sonido solo se ejecutan en la tablet.
