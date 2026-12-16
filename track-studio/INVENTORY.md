# Inventario de TS-CJ-003

La aplicación usa el DOM, JavaScript, CSS, SVG propio y fuentes del sistema. El build solo usa la biblioteca estándar de Node y las fuentes locales fijadas de #47 y #58. Se eligió esta vía para prescindir de nuevas dependencias y conservar la revisión aislada. No se incluye React, TypeScript, código upstream de DAW, fuentes descargadas, medios, SDK, telemetría ni recursos de terceros.

| Elemento | Versión o referencia | Uso y licencia |
| --- | --- | --- |
| Proyecto | `seqtik-track-studio-lab@0.3.0`, privado | Controles propios bajo la [licencia del repositorio](../LICENSE), GPLv3 |
| Paquetes del proyecto | 0 directos, 0 transitivos, 0 de desarrollo | [Manifest](package.json) y [lock v3](package-lock.json) con una sola entrada raíz. Sin scripts de instalación |
| Fixture | #47 `c3a5a05b45b61b552c0b15e5ba41511702701cb4`, blob `641b41c805763ffa13cceebce06a3775e45b5501` | Mismo repositorio, datos sintéticos TS02, revisión ts02-r1 |
| Vista de alturas | [#54](https://github.com/josxtm/SEQTIK-ANDROID/blob/37d252d2478aa0264b83368c99df69abb4d05707/docs/track-studio/ts05-viewport/reference.mjs), blob `9ce0d69ac0b954b83e48b61f59a59f2c5f6dd467` | Adaptación de la geometría y los intervalos en [viewport.js](src/viewport.js) y [studio.js](src/studio.js). Mismo repositorio |
| Ingreso de DOTJAV | [#58](https://github.com/josxtm/SEQTIK-ANDROID/tree/070733fc898a97bc032d83c71b1bc0ada8d38ff8/docs/track-studio/ts-dj-003) | [Módulo](ingress.mjs), [ejemplo](tests/ingress-fixture.mjs) y [pruebas](tests/ingress.test.mjs) sin cambios. Mismo repositorio |
| Node.js y npm | 24.22.3 y 11.19.1 | Herramientas locales preexistentes, MIT y Artistic-2.0 respectivamente, con componentes bajo sus propias licencias |
| Playwright y playwright-core | 1.62.1 ambos, Apache-2.0 | Arnés QA externo preinstalado en Linux x64. El primero referencia al segundo. Opcional fsevents 2.3.2 de macOS ausente |
| Chromium | 156.0.8078.79 Debian | Navegador de prueba preinstalado, BSD y licencias de sus componentes |

Ninguna herramienta de la máquina se instala o redistribuye con el prototipo. El lock cubre los paquetes del proyecto. No acredita la cadena de suministro de las herramientas preexistentes. El inventario no habilita TS-04. El build comprueba el SHA-256 de la fuente antes de evaluar las declaraciones para obtener el fixture. No altera el oracle ni invoca sus suites anteriores. La prueba comprueba el digest de la instantánea, su congelación recursiva y el digest posterior a la navegación.

El HTML contiene un módulo con hash CSP, datos JSON embebidos y estilos locales. La política bloquea conexiones y cargas de recursos por defecto. El ensamblador verifica las huellas de ingress.mjs y su ejemplo antes de incorporarlos. Comprueba el reloj contra el proyecto y conserva el módulo ESM íntegro al inicio del script. La aplicación usa elementos nativos, atributos de nombre fijo y nodos de texto. El JSON incrustado escapa el carácter de apertura de etiquetas. No hay intérprete de HTML dinámico.

El lote de #58 se incluye como bytes en base64, junto al contexto sintético y un recibo separado. El pin SHA-256 es `bec41fc720ca9f6106488e75c3adc2b55c22bce8a178bf61fa5f163df0d3e452`. Se requiere Web Crypto para admitir el lote. Ante indisponibilidad o fallo de integridad se rechaza la operación. La comprobación de bytes no autentica al productor ni valida contenido multimedia. El usuario no aporta bytes, rutas, URL ni recibos. No hay parser de proyectos, selector de ficheros, reproducción, permisos, API de rutas, persistencia ni descubrimiento de dispositivos.

[Sumas SHA-256 de fuentes, lock y evidencias](evidence/SHA256SUMS). El HTML de evidencia es una copia exacta del resultado del build.
