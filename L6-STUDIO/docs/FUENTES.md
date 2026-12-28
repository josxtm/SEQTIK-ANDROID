# F02–F05 · Registro de contraste

## Evidencia del operador

ZOOM LiveTrak L6 original con firmware oficial 1.20. V0.1 funciona en la tablet con Android USB MIDI nativo, tres RX y tres TX. La ruta comprobada es OUT1 → RX e IN1 ← TX, numeración desde cero, canal MIDI 1. Se recibieron múltiples CC, en particular CC93 con 0 y 127 y LEVEL CC83. CC93=127 activó MUTE de CH1 y su LED rojo. El operador vio LEVEL 117 junto al deslizador 0. En esa tablet Companion por Chrome falla. No se repitió la investigación de Chrome.

V0.1 guardaba el valor recibido en observed, pero display() solo escribía en feedback. El SeekBar se inicializaba a cero y nunca leía observed. V0.2 dibuja desde Studio.get(48) tanto el valor como la posición del fader de CH1. El estado inicial es −1 (desconocido). Las pruebas instrumentadas emplean una inyección local, sin hardware.

## Auditoría acotada a las revisiones citadas

| Referencia | Material contrastado | Uso y licencia |
|---|---|---|
| [L6 Companion d97fb14](https://github.com/philmillman/zoom-l6-companion/tree/d97fb1498df50ac80d9c4fb1ae49f73d513a94c7) | [Protocolo](https://github.com/philmillman/zoom-l6-companion/blob/d97fb1498df50ac80d9c4fb1ae49f73d513a94c7/docs/PROTOCOL.md), midiConfig.ts, ccMapping.ts, stateSnapshot.ts, editorSession.ts, pruebas y capturas 01-connect. Vista channel-full, ParamKnob, EffectParams, AdvancedSettings y LFOControl. | MIT © 2025 philmillman. Se adaptan tablas, orden, decodificación y dos mensajes de prueba de editor-captures.json. Aviso en [assets](../assets/Companion-MIT.txt) y APK. UI nativa propia. |
| [L6 Hacks 53140b6](https://github.com/derekstavis/zoom-l6-hacks/tree/53140b677bde83db8aaf99cffdb87d41f149726e) | docs/firmware/README.md incluye perfil L6 1.20. El archivo patches/api/firmware/l6/midi.rs distingue cable 0 I/O y cable 1 Mixer Control en 1.20. Sus 54 entradas internas de usuario no se equiparan a los 66 campos de la instantánea del editor. La referencia l6-panel-headless orienta el orden físico. mixer-midi.md describe L6max y un parche. | GPL-3.0-or-later salvo excepciones de NOTICE.md, QEMU GPL-2.0-or-later e iconos con avisos propios. Sin importar código, imágenes, firmware, petición CC127 ni parches. |
| [L6Desk b4763a2](https://github.com/l6desk/l6desk/tree/b4763a2da44f0dabdf6e16dfbe9f0632f79e121b) | README, AndroidMidiTransport.kt, L6maxLayout.kt y docs/images/desk.png. Comparación de apertura de puertos y legibilidad de tiras. | GPL v3. L6max usa ocho tiras y LEVEL desde 81. Se excluye esa tabla. Sin copiar implementación o gráficos. |
| [AutoFonic 4388373](https://github.com/francescorizzo-cyber/autofonic-mixer/tree/438837339cc15e4b9fee694833526966f7a7de2a) | README, PROVA_L6.md y presentación visual 01_mixer_L12next.png. La captura es de otro modelo. El árbol revisado no contiene el código de la app para auditarlo. | Licencia de uso propietaria, © Francesco Rizzo. Sin reutilización. |
| [Manual L6 ES](https://zoomcorp.com/manuals/l6-es/) y [ayuda/editor](https://zoomcorp.com/help/l6) | El proxy denegó ambas URL con HTTP 403. No se pudo cotejar directamente el editor oficial, su versión ni las capturas del fabricante. | Ningún recurso importado. El contraste con el editor es indirecto mediante las capturas de Companion. |

El perfil 1.20 de Hacks no certifica que las capturas de Companion en L6 1.00 sean idénticas a 1.20. Se separan verificación estructural y aceptación física. No se cambia la licencia del repositorio ni se incorporan dependencias web.

## Contrato de puerto

| Índice | Función y límites |
|---|---|
| 0 | I/O físico. Solo inventario. |
| 1 | Mezcla nativa. CC, notas y Program Change. Compatible con el par demostrado en V0.1. |
| 2 | Editor abierto únicamente a petición. Identidad universal y sesión de lectura. Solo perfil original, fabricante 52h, familia 72h, miembro 0Bh, layout 03h de 133 bytes. |

Mapa por defecto, decimal y en orden de instantánea. Cada grupo cubre seis tiras.

| HIGH | FREQ | MID | LOW | AUX1 | AUX2 | EFX | PAN | LEVEL | MUTE |
|---|---|---|---|---|---|---|---|---|---|
|1–6|11–16|21–26|33–38|43–48|53–58|63–68|73–78|83–88|93–95, 102–104|

MONO 3/4 usa 109/110, USB de 5/6 usa 113/114, FX 117 y COMP 119. FX transmite 1/26/51/80/105 para Hall/Room/Spring/Delay/Echo. PC 0/1/2 para recuperar escenas. Los pads requieren nota leída y habilitada. No se da por hecho que el mapa en una unidad sea el predeterminado.

## Barreras de seguridad

El puerto 2 admite Identity, apertura 2B, heartbeat 31 0B y lectura 46 02 para nombres. Los únicos cambios emitidos están enumerados en Snapshot.edit. Son ajustes individuales 31 04, 06, 07, 0F, 13 y 14 documentados por Companion. Se requiere acción explícita, revisión de valor, confirmación, identidad con versión ASCII 1.20, lectura reciente y coincidencia del valor previo. Después se exige ACK del identificador y relectura. No hay reintento de escritura. Sin confirmación de lectura puede haberse aplicado el cambio. Comprobar la mesa antes de repetir. No se escriben fecha, CC map, firmware, archivos ni comandos genéricos 45. La lectura de nombres no garantiza caracteres no ASCII por incertidumbre del empaquetado MSB.
