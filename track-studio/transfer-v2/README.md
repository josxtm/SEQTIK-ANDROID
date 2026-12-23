# TS-FM1-TRANSFER-002 · V0.2
**Alcance:** candidata de laboratorio; composición propia, ni observaciones MA ni hardware. Base exacta V0.1 `26da4a37ab0409598caa638fd457b2fc2f290794`; código original, build por defecto y V0.1 no modificados. Autorización propietario 23/12/2026. GO laboratorio dentro del ámbito probado; NO-GO físico y de selección musical.

## Uso offline
Desde track-studio, Node 24:
```sh
node transfer-v2/build.mjs
node --test transfer-v2/project.test.mjs
node --test tests/ingress.test.mjs
node rp/test-exact-admission.mjs
```
Abre directamente `dist/track-studio-fm1-transfer-v2.html` → FM1 → Transferencia FM1. Dos secciones A/B, dos pistas, 16/32/64 pasos de semicorchea. Selecciona celda, escribe alturas MIDI (separadas por comas) y velocidad común y aplica. La edición sustituye duraciones/velocidades originales solo en esa celda. La reducción de longitud se bloquea si eliminaría ataques. El proyecto se guarda explícitamente en uno de tres espacios locales: guardar sobrescribe solamente el espacio elegido; el navegador puede borrar localStorage o no admitirlo en file://. Descarga el proyecto JSON con hash para respaldo portátil y ábrelo posteriormente. Importar o abrir sustituye el borrador después de validación. En el visor principal permanecen los datos de TS02; no son los del compositor. Los cambios de borrador, selección o edición pendiente invalidan el plan anterior.

## MIDI propio
SMF formato 0/1, PPQ, tempo constante, 4/4, hasta dos combinaciones pista/canal de notas. No se cuantizan ataques: se exige rejilla exacta a 960 PPQN (240 ticks/paso), incluida conversión de duración entera. Se conserva pitch, velocidad y duración de cada Note On/Off, orden de fuentes y SHA del archivo inicial, no el archivo completo ni una certificación de autoría. Editar celdas puede modificar la composición; el SHA identifica la fuente, no el proyecto editado. Se rechazan archivos truncados, SysEx/sistema, tempo variable, canales de batería, sustain/reset, dobles Note On solapados de misma altura, duración o ataques fuera de ámbito y geometría no representable. CC no relacionados con sustain, cambios de programa, presión y pitch bend son contabilizados como ignorados; otros metadatos aparte de tempo/compás se omiten. El MIDI propio o autorizado se confirma en el GUI; no es prueba criptográfica de derechos. No convertir exportaciones MA ni datos en cuarentena en composición autorizada.

## Transferencia experimental
Previsualizar y revisar las limitaciones; aceptar expresamente antes de descargar un plan que pierde información. El JSON de proyecto conserva las duraciones y las velocidades originales; el plan solo comunica ataques, alturas, una velocidad común, reposos y parámetros de rejilla. Se cuentan pérdidas de duración, velocidades individuales, controles, redondeo de tempo y notas fuera de selección; exceso de capacidad se bloquea. No se inventan gate, instrumento, efectos ni preset. Original de origen no se toca. Felucca 1.8.4 / SKIFF 2.8 / SLOOP 2.8.5: 1 sección de 16/32/64 pasos y hasta 2 pistas con hasta 3 notas simultáneas; 2 secciones de 16 pasos sólo con 2 pistas. JIANT V10.9.61: 1 sección/1 pista/una nota simultánea, en WASM oficial, no binario nativo. 126 BPM acreditados; otros tempos se previsualizan, no están admitidos por el ejecutor nativo de laboratorio. No se certifica el arreglo acústico, ni el instante de reproducción real.

El plan cuenta con SHA-256, validación de campos, origen declarado, alcance sin TX físico y recomputación íntegra de la rejilla. No es autorización; no es backup firmware. La interfaz descarga planes para un ejecutor local aislado y no invoca directamente el emulador: el navegador HTML offline no tiene acceso al servicio nativo. El botón físico está desactivado; la revisión MA no expone este editor.

```sh
node transfer-v2/compile.mjs PLAN.json GRID.json
# El ejecutor real reutiliza el kit previo privado, sin duplicar el transporte.
# Antes de iniciar, recuperar y verificar originales y ejecutar preflight de aislamiento:
python /ruta/laboratorio/jiant/runtime/isolation.py
python transfer-v2/run-native.py /ruta/laboratorio/transfer-lab /ruta/salida PLAN.json
# JIANT: ajustar las rutas relativas de los módulos originales verificados en run-jiant.mjs
# a la ubicación del kit oficial (ver expediente), sin sustituir el WASM ni su hash.
node transfer-v2/run-jiant.mjs /ruta/salida PLAN.json
```
El ejecutor nativo carga el Plan de MULTIFIRMWARE-PILOT-001, verifica original y motor, programa/guarda/recupera y contrasta todas las celdas y el tempo. El adaptador JIANT usa dos memorias WASM independientes; copia proyecto selectivamente y relee las 5 unidades, comprueba preservación de objetos ajenos. El usuario debe utilizar directorios de salida nuevos. Se mantiene la barrera original: Bubblewrap FS/user/PID/IPC/UTS y seccomp que deniega sockets; no se presume namespace de red ni servicio RPC. No hay hardware/audio físico/TX MIDI. No se incluyen binarios, flash ni música comercial. El runner no es un servicio de producción.

## Reproducción QA
`node transfer-v2/generate.mjs /ruta/salida` crea planes QA de 16/32/64 pasos; ejecutar uno por uno con los adaptadores. Para el navegador preparar el MIDI sintético exacto:
```sh
node --input-type=module -e "import {syntheticMidi} from './transfer-v2/fixture.mjs';import {writeFileSync} from 'node:fs';writeFileSync('/ruta/salida/owner-fixture.mid',syntheticMidi(64,{microseconds:476190}))"
QA_OUT=/ruta/salida CHROMIUM=/ruta/chromium node transfer-v2/browser.cjs
```
El fixture es generado, no música real. La GUI verifica 48 notas y 48 duraciones preservadas en proyecto, explícita pérdida de duración en el patrón, tempo 126 redondeado. Ejecutor prueba el plan descargado real de la GUI. La suite original de navegador se ejecuta en copia aislada donde el HTML candidato ocupa dist/track-studio.html; build original no cambia. Evidencias agregadas en RESULTS.json, originales de laboratorio en paquete privado aparte.

## Límites / coordinación
Sin fusión ni cambios de RP01, RP05, MUSIC ANALYZER, LINK, PRACTICE, firmware, bootloader o hardware. `confidence:null`, `BLOCKED_FOR_SELECTION`. RP05 continúa bloqueado. Cualquier envío físico requiere fase distinta: identificación de dispositivo, backup, confirmación, exclusión, journal/recibo, lectura y recuperación segura. No se prueba MIDI físico, reproducción de audio, ni toda la capacidad de los firmwares. Sin CI remoto declarado.

## Resultado
401/401 identidades de ataque/altura y 1.008/1.008 celdas releídas en 13 escenarios distintos, 1.991 intercambios USB virtuales y 1.001 interacciones del WASM; las últimas no equivalen a USB físico. Tres firmwares nativos: 15 notas/64 celdas en dos secciones de 16, 28/64 en una de 32, 56/128 en una de 64; JIANT 8/16, 16/32, 32/64 en una pista. Felucca adicional: MIDI importado desde GUI, 48/128. Ocho ensayos de 32/64 se ejecutaron con la candidata inmediatamente anterior a una mejora del aviso/guarda de alcance: se contrastó la igualdad exacta del grid final (sin la huella del plan), no se repitieron ni contabilizaron dos veces. El plan MIDI de la interfaz final a ambas resoluciones es idéntico byte a byte; ejecución final verificada. El primer recorrido MIDI previo no se suma nuevamente.

19/19 controles nuevos; 42/42 ingreso, P01–P08, 28/28 regresiones de navegador con HTML final y dos recorridos nuevos file:// a 1024×768 y 1440×900. Node 24.24.0, Chromium 143.0.7499.0. Ninguna identidad de transcripción inferida, no 95% de reconocimiento. Candidato estático SHA-256 en RESULTS.json, build estándar idéntico al de V0.1. No hubo ejecución hardware, no verificación acústica.
