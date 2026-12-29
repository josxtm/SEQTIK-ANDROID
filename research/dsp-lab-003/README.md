# DSP-LAB-003 · F05 preparada para tablet

[Revisión de Dirección](https://github.com/josxtm/FM1-USB-MULTIBOOT-/pull/276#issuecomment-8170875807) · [R3](https://github.com/josxtm/FM1-USB-MULTIBOOT-/pull/276#issuecomment-8167434645) · [F04 aceptada](https://github.com/josxtm/SEQTIK-ANDROID/tree/1317d83dc04f1ae672bdf3b1d731105c10522fd6/research/dsp-lab-002)

| Alcance | Resultado real | Pendiente |
|---|---|---|
| X0X BASS303 1.1.0 C directo | ARM64_BUILT heredado | ART, paridad, estabilidad, escucha |
| [Admisión y registro](ADMISSION.md) | [Sonda Java inactiva](art/ArtControls.java), modelo offline, active=null | Autorización y proceso exclusivo en tablet |
| [Protocolo musical y rendimiento](TABLET.md) | Casos, [acta vacía](receipt.json), [matriz vacía](performance-template.csv), evaluador | Todas las mediciones |
| [Preparación F04 agrupada](NEXT.md) | 29 archivos de referencia cotejados con sus pines, cortes y controles propuestos | Extracción, revisión de recursos y compilaciones independientes |

La [verificación F04](../dsp-lab-002/evidence/verification.txt) aporta 10656 comprobaciones QEMU, 10650 host UBSan, 253 JVM y 9 exportaciones. Se conserva sin repetir. En F05 se releyó el SHA del ELF como dato, sin cargarlo. No hay resultado ANDROID_TESTED, integración ni permiso de distribución de bancos. Sin audio, WAV, muestras, APK, merge ni gasto adicional.

## Verificación offline

Desde este directorio, con el árbol F04 adyacente y Python 3, ejecutar `python3 -B plan.py` y `python3 -B tests/offline.py`. El evaluador `python3 -B performance.py performance-template.csv` debe terminar en HOLD ante la plantilla vacía. Las cifras ficticias de las pruebas unitarias se crean únicamente en memoria y no representan lecturas. El modelo solo lee el ELF como datos y no accede al entorno Android.

La comprobación de sintaxis Java utilizó un directorio temporal y la clase exacta de F04. No se ejecutó ningún método de la clase F04. El guion se ensayó por separado contra un doble Java sin métodos nativos, con y sin fallo inyectado. El doble de tests/fake usa deliberadamente el mismo nombre de clase y jamás debe incluirse en tablet ni en un classpath de producción. Para repetir todas las comprobaciones offline, usar `bash offline.sh`. El JRE local no dispone de la plataforma `--release 8`, por lo que se usó `-source 8 -target 8` con las APIs del host. Falta validar contra el SDK Android. [Registro](evidence/offline.txt).

## Línea FM1EXXL

[Auditoría ya publicada](https://github.com/josxtm/FM1-USB-MULTIBOOT-/pull/276#issuecomment-8170982142) y [piloto diferido](https://github.com/josxtm/FM1-USB-MULTIBOOT-/blob/a99ab23e9de4381c74ef2d841476d362af45f7fe/docs/module-coordination/DSP-LAB-FM1EXXL-001/PILOTO-X0X.md). Mantener X0X C 1.1.0 como referencia. Si se autoriza AOT, comparar solo sus cuatro fuentes y sus controles, sin alta de instrumento duplicado. X0X 1.3 cambia estado y escala. El pack incluye riesgos de muestras y los módulos GNU/glibc no son bibliotecas Bionic. No se descargó el pack ni se compiló AOT.
