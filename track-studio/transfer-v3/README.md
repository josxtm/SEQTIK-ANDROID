# TS-FM1-TRANSFER-003 — FM1 Transfer Lab V0.3
**Alcance:** ampliación de V0.2 con tres firmwares originales, composiciones propias y laboratorio virtual aislado. Base exacta `18958155a4a784acfdf3d892ea9d1adcfd484612`. No modificar V0.2, build original, RP01/RP05 ni las otras ramas. Autorización propietario 23/12/2026. GO laboratorio virtual; NO-GO físico.

## Fuentes fijadas / licencias
| Perfil | Fuente exacta y versión | Original (SHA-256) | Tamaño |
|---|---|---|---:|
| sloopDX | [v4.0.2](https://github.com/zvenson/dxsloop/tree/23304e509ace95bc5448ba431df7c515ef4c6282) | `286ef5db0b3c683b6a4994cce921d467a338b904b82fe34a94a200eadf48fc16` | 610154 |
| Melodee | [v1.6.1](https://github.com/keremimo/melodee/tree/165d177a425944f3d30b0b669255a6ed0050c3a5) | `8555dc54670a9e39b352e228cf5fb5ecc877fc2b702f19631f155dd85e58ba66` | 668948 |
| X0X | [v1.3.1](https://github.com/charlesvestal/fm1-x0x/tree/37dbb026c7445a04f01b1c77e23fbdf8d362450e) | `bf42d520804739ce298ebbfdb13176731851b85f95c4c451ce646bc31f91d07b` | 609682 |

Se descargaron archivos FWSC sin modificar desde Releases oficiales, se compararon tamaño y digest publicado; los tags se resolvieron a commits exactos. sloopDX y X0X presentan sufijo BE/BETA en INFO, aun cuando son los binarios de las versiones indicadas, no se cambió su etiqueta. Melodee usa la estable 1.6.1, no beta 2.0.0. Código upstream GPL-3.0-only con excepciones/activos de licencias separadas según sus LICENSING.md. Los binarios, iconos, fuentes, muestras, flash y código upstream no se redistribuyen aquí. La integración usa el protocolo documentado y herramientas originales como dependencias locales; los hashes, no los archivos, se publican. El pequeño wrapper de compilación de layout usa encabezados GPL de X0X.

## Uso
Desde track-studio, Node 24:
```sh
node transfer-v3/build.mjs
node --test transfer-v3/generated/project.test.mjs transfer-v3/extension.test.mjs
node --test tests/ingress.test.mjs
node rp/test-exact-admission.mjs
```
El overlay genera localmente código de V0.2 con extensión estricta de perfiles, sin copiarlo al repositorio ni modificarlo. Los planes viejos se preservan byte a byte en 4 perfiles (prueba de paridad). Abrir directamente `dist/track-studio-fm1-transfer-v3.html`, FM1 → Transferencia FM1. Conserva guardado local, JSON con huella, importación de MIDI propio, 16/32/64 pasos, dos secciones y dos pistas en el editor, validación de datos y abstención. No hay un modo de exportar notas de MUSIC ANALYZER, ni siquiera desde comparación; RP05 no se altera. En los tres perfiles añadidos sólo se admite una sección por transferencia, a 126 BPM en el ejecutor. No se convierte una sección de 64 pasos en cuatro de 16.

- **sloopDX 4.0.2 / Melodee 1.6.1**: hasta 2 pistas melódicas, 3 alturas simultáneas, 16/32/64 pasos, una sección. Mapeo por FL INFO/DESC/GET/SET/TRACK_PARAM/TRACK_STEP/PROJECT. Se comprueba identidad, límites LEN, DIV=1/16, BPM; escribe cada paso, SAVE virtual, muta el primer paso RAM a un valor distinto, verifica mutación y LOAD; relee todas las notas, rests, flags y velocidad común. No se afirma que el sonido sea el mismo ni se copian presets, bancos DX7 ni automatizaciones.
- **X0X 1.3.1**: una pista monofónica 303A, 16/32/64 pasos, nota 12..108 según código, rango parcial probado. La documentación general FL NO acredita comandos de pista: el editor.c real sólo INFO/PING/muestras, y la prueba binaria confirma falta de respuesta a GET/DESC/TRACK_STEP. No se reutiliza el adaptador FL. V0.3 emula las pulsaciones y giros del panel en un **FM-1 virtual nuevo**, ajusta 126 BPM, ALGORITHM 303A, SEQ, LEN, OCT+ página, activa notas blancas y ajusta KNOB1 manteniendo pulsado; SAVE; recibe backup oficial X0XB de lectura (0x42/0x43), verifica CRC/orden/tamaño usando lector upstream exacto, descomprime el stream según el formato publicado y comprueba campos de layout compilados desde el encabezado real. Todos los otros patrones/sonido/datos crudos iguales, sólo cambia BPM previsto. No emite RESTORE (0x41), no escribe flash bruto, no activa generador, no usa SysEx desconocido. Los tres primeros ensayos fallaron por soltar teclas antes de vaciar el giro del encoder; se conservan. Se corrige el tiempo de pulsación y se verifican las celdas, no se acepta una coincidencia visual. Se confirma reapertura independiente de flash virtual de 64 pasos, backup idéntico.
- X0X carece de velocidad MIDI por nota en su formato de patrón; se contabiliza cada velocidad no representable y se exige aceptación de pérdida. No se infiere accent/slide de velocidad; permanecen sin activar. Duración MIDI se conserva en proyecto, no se certifica gate ni duración acústica de ningún destino. Predeterminado de X0X no se presenta como preset identificado musicalmente.

## Ejecutor de laboratorio
El HTML sigue siendo offline y sólo descarga el plan, no accede al motor. `execute.mjs` admite los tres perfiles nuevos, recalcula SHA, valida esquema, recomputa rejilla, comprueba ámbito/tempo y crea un directorio nuevo. Invoca el laboratorio privado preparado explícitamente, no un servicio remoto ni el hardware. No reintenta automáticamente. Para los perfiles V0.1/V0.2 usa los ejecutores anteriores, preservados.

Preparar un directorio privado de prueba nuevo (p.ej. `lab-parent/transfer-lab-v3`); copiar los cuatro archivos de `transfer-v3/lab/` a él. Reutiliza el aislamiento de MULTIFIRMWARE-PILOT-001: el directorio hermano `lab-parent/jiant/runtime/` debe contener `isolation.py` y el motor original `fm1-emu-0.6.1-linux-x86_64/fm1-live` (SHA `83ce9f97758d795c629aceef2340d4816d60c78accb6bc212fc8ba86c6fa308a`), con la ruta de su original de preflight existente; no debilitar el sandbox. `wire.py` comprueba hash de motor y FW, y ejecuta preflight fresco por proceso: sin sockets, sin /dev/snd ni /dev/bus/usb, RO para el original, cero capacidades, FDs sin sockets. Bubblewrap namespaces FS/user/PID/IPC/UTS y seccomp; no namespace net (seccomp deniega sockets). Límites ya acreditados: AS 1 GiB, CPU 170 s, wall 210 s, archivo 64 MB. No codec ni dispositivo físico.

Descargar los originales desde:
- https://github.com/zvenson/dxsloop/releases/download/v4.0.2/felucca-4.0.2.fwsc → `originals/dxsloop.fwsc`
- https://github.com/keremimo/melodee/releases/download/v1.6.1/melodee-1.6.1.fwsc → `originals/melodee.fwsc`
- https://github.com/charlesvestal/fm1-x0x/releases/download/v1.3.1/x0x-1.3.1.fwsc → `originals/x0x.fwsc`

Verificar tamaño y SHA arriba antes de ejecución. Para X0X además recuperar fuente oficial en subdirectorio `x0x/` al commit fijado, incluido `tools/x0x_backup.py` (no habla con hardware en nuestro uso de sus funciones puras). Desde el lab:
```sh
cc -std=c99 -Wall -Wextra -Werror layout.c -o layout
./layout > layout.json
python3 x0x_panel.py # inicializa una instancia virtual nueva y obtiene backup DEFAULT
```
Esto genera `runs/x0x/saved-default/` con flash/copias privadas y evidencia; no se distribuye flash. No sustituir por backup de usuario. Para ejecutar:
```sh
node transfer-v3/execute.mjs PLAN.json /ruta/privada/transfer-lab-v3 /ruta/privada/salida-nueva
```
Se obtiene `grid.json` y `receipt.json`; el lab conserva las trazas y originales de salida. `node transfer-v3/generate.mjs /ruta/QA` genera los planes sintéticos de 16/32/64, no música real. Para browser: `QA_OUT=/ruta/QA CHROMIUM=/ruta/chromium node transfer-v3/browser.cjs`. Ejecutar V0.2 browser con la ruta del candidato V0.3 en una copia de test, no cambiar producto. Probar suite original con HTML candidato en directorio temporal `dist/track-studio.html`.

## Límites
El control de 303A se ha demostrado desde estado vacío aislado, no sobre un instrumento con composiciones vigentes; para otro destino hay que validar identificación, copia previa, intervención y readback. No se certifican tempo físico, acústica, velocidades de X0X, sincronía, todos los controles, 303B, tambores, canción multipatrón ni un protocolo general de backup. No hay inferencia MUSIC ANALYZER ni prueba del 95%. Sin modificación firmware/hardware, sin TX físico, sin merge. `confidence:null` y `BLOCKED_FOR_SELECTION`. No se abre otra fase automáticamente.

## Resultado de cierre
**276/276 identidades sintéticas de ataque/altura, 608/608 celdas, 12 casos virtuales positivos distintos**: sloopDX y Melodee cada uno 14/32 (16 pasos), 28/64 (32), 56/128 (64), y 8/16 prueba monopista con nota modificada; X0X 8/16,16/32,32/64, más 8/16 control con alturas 24 y 72. 1.132 intercambios FL request/reply y 120 mensajes USB de las cuatro pruebas X0X (no confundir fragmentos de backup con respuestas 1:1); una reapertura X0X adicional, no sumada a notas. Tres negativos iniciales X0X conservados y resueltos mediante espera de liberación de encoder y detentes lentos de LEN; no se modificó el firmware. Los nueve casos de longitud se ejecutaron con la candidata anterior al ajuste de un aviso; grid exacto igual al final. Los tres CLI adicionales ejecutaron planes del modelo final.

32/32 pruebas de modelo (19 históricas + 13 extensión/paridad), 42/42 ingreso, P01–P08, 28/28 regresión navegador con HTML final, 2/2 recorridos nuevos y 2/2 recorridos V0.2 con HTML final a 1024×768 y 1440×900. Los planes descargados por GUI coinciden entre resoluciones; su rejilla coincide con la ejecutada. Modelo y browser Linux x86-64, Node 24.24.0, Chromium 143.0.7499.0. No se repiten ni cuentan las 401 identidades V0.2. No es métrica de transcripción ni prueba física. Todos los originales y trazas restringidas fuera de GitHub.
