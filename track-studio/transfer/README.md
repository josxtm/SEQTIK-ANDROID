# TS-FM1-TRANSFER-001 · candidata aislada V0.1

**GO para laboratorio sintético virtual. NO-GO para envío físico y aceptación de producto.** Base ratificada RP01 `7366ca8ea87b704603ef0763cb8ad879f2b0a073`. Autorización del propietario 23/12/2026. No fusionar, ni promover esta candidata.

## Uso

Desde `track-studio/`, Node 24, sin dependencias nuevas:

```sh
node transfer/build.mjs
node --test transfer/planner.test.mjs transfer/lab-adapter.test.mjs
node --test tests/ingress.test.mjs
node rp/test-exact-admission.mjs
QA_OUT=/ruta/privada/qa CHROMIUM=/ruta/chromium node transfer/browser.cjs
```

El build original sigue generando `dist/track-studio.html` sin modificaciones. El build optativo genera `dist/track-studio-fm1-transfer.html`. Abre el nuevo HTML directamente, offline; pestaña **FM1 → Transferencia FM1**. Programa una frase de práctica o carga la frase QA; elige secciones A/B y pistas 1/2, firmware y tempo. Aplica la edición de cada paso antes de previsualizar. La interfaz muestra el número de notas y pérdidas explícitas, bloquea planes por exceso de capacidad y emite JSON con SHA-256. El botón «Enviar al dispositivo» permanece desactivado; la descarga **no** es un archivo de backup del FM-1 ni un comando listo para hardware.

La prueba es una zona de composición manual independiente, porque el TRACK STUDIO actual aún es un visor de un fixture sintético y no proporciona un editor nativo de composición autorizada ni un contrato de exportación de notas reales. No se convierte ninguna observación de MUSIC ANALYZER, ni siquiera si se ha admitido en Comparar. No se leen sus notas para poblar el borrador. En el escenario MA se muestra bloqueo. La sesión se restablece al recargar. No se publica una nueva versión de producto. No se añaden permisos, servicios, APIs MIDI, USB, Bluetooth, audio ni red.

## Ámbito de perfiles y resultados

- Felucca 1.8.4 / SKIFF 2.8 / SLOOP 2.8.5: hasta 2 pistas melódicas, 2 secciones de un compás, 16 pasos por sección, máximo 3 notas simultáneas acreditadas en piloto. El almacenamiento y la selección se adaptarán individualmente: SONG 33, pool LIST2 82, objetos SLOOP 34–36/orden PER3 respectivamente.
- JIANT FM V10.9.61: ámbito de prueba más reducido, una pista melódica (mapeo lógico a T2 de la WASM auditada), una sección, 16 pasos y una nota por paso. Gestor selectivo de proyectos; cinco objetos verificados. No se presume capacidad total de la arquitectura.
- Rejilla explícita de 960 PPQN, 4/4, un paso = 240 ticks. Tempo entero 40–240 admitido como previsualización, únicamente 126 BPM verificados en esta candidata. Duración acústica, gate, preset, timbre y efectos permanecen desconocidos. No se altera ni se ajusta retrospectivamente la rejilla.
- El compilador de laboratorio `lab-adapter.mjs` convierte bytes JSON válidos en rejilla semántica; comprueba el SHA, campos, geometría, origen declarado y pines. La integridad no es autenticación ni permiso. El compilador **no** acepta notas del adaptador de observaciones; no admite salida física ni produce SysEx. Los archivos externos pueden declarar su origen falsamente, por lo que solo se deben usar en el laboratorio aislado.
- Reutilización sin duplicar implementación: ejecutar el grid por medio del kit FM1-TRANSFER-LAB-MULTIFIRMWARE-PILOT-001.zip (SHA 6c1cc38dd695b4535f26b93553f86bc51f011c423009da2394aeaad013560799) y de FM1-JIANT-SEQUENCER-AUDIT-001.zip (SHA 02352c8d92f1aab7b2a6783a99e91a172ced04649d985f9502c9b5c5238c1d14). Ambos privados. El runner que consume el grid se incluye en el expediente de evidencia, no como dependencia del producto. No se incluyen binarios de firmware/WASM ni flash. Antes de ejecutar, comprobar los originales y el aislamiento de cada laboratorio.

## Frontera de seguridad

Plan y envelope son artefactos de previsualización, SIN TX. Se mantienen los módulos RP y sus fuentes byte a byte; los flags `confidence:null`, `BLOCKED_FOR_SELECTION` y `exportable:false` de observaciones no se tocan. No se cambia RP05, ARTIST LAB ni otros módulos. La generación de un plan se invalida al cambiar el borrador o la selección; el usuario puede elegir una subparte explícita y se muestra qué queda fuera. No se reintentan escrituras. No se ha implementado almacenamiento del borrador; los JSON descargados son evidencias, no importación.

## Siguiente fase (requiere revisión independiente)

Una vez autorizada: integrar un modelo de composición editada de TRACK STUDIO que permita distinguir edición explícita de inferencia. Introducir vistas de capacidad por firmware, transportador compartido LINK con identidad y generación de dispositivo, copia de seguridad previa, exclusión de escritores, journal y verificación de recibos/lectura; prohibir reintento ambiguo, preservar slots ajenos y reconciliar escritura parcial. No desbloquear envío al hardware hasta prueba controlada con permiso del propietario. Las pruebas sobre WASM/USB virtual no certifican el hardware ni la fidelidad acústica.

## Resultado de esta entrega

19/19 pruebas nuevas (14 del editor/planificador, 5 del compilador de grid), 42/42 del ingreso histórico, P01–P08 de RP01 y 28/28 regresiones de navegador originales en la candidata final; 2/2 recorridos nuevos directos file:// a 1024×768 y 1440×900. Los planes descargados Felucca de ambas resoluciones en la versión final son binariamente idénticos al plan efectivamente ejecutado en el laboratorio.

Se ejecutaron los planes nuevos y no el fixture histórico: Felucca (plan descargado por la GUI, primera nota modificada a 64), SKIFF y SLOOP (planes del mismo código planificador), cada uno 28/28 notas, 64/64 celdas, 126 BPM; 476/476 respuestas USB virtuales. Arreglos de Felucca y SKIFF releídos; para la candidata SLOOP se han comprobado las dos secciones guardadas y su lectura; el arreglo PER3 de SLOOP se verificó en el piloto anterior, no se reejecutó en esta entrega. JIANT (plan del planificador, una pista) 8/8 notas y 16/16 celdas, 126 BPM, cinco objetos selectivos verificados y cero cambios fuera del proyecto en dos memorias independientes del WASM oficial. 92 identidades en cuatro destinos, alcances diferentes; no porcentaje de reconocimiento de música.

RESULTS.json fija los hashes de planos, fuentes, versiones, binario emulado/WASM y recibos. Evidencias privadas, sin música comercial. El GUI de revisión MA real no se abrió; sus originales siguen fuera de alcance. Ningún acceso físico; pruebas de laboratorio y regresión, no autorización de envío físico. 
