# SQST-017 · Perfil de arranque

R6 y la confirmación de su funcionamiento general en [SYNC](https://github.com/josxtm/SEQTIK-ANDROID/issues/5#issuecomment-8119090868) son la base. [SQST-008](https://github.com/josxtm/SEQTIK-ANDROID/tree/b527afe3b463fe4a0ad8858fc8e509f317f75bc0/research/catalog-selector) y [SQST-009](https://github.com/josxtm/SEQTIK-ANDROID/issues/5#issuecomment-8091089049) son documentales. No se asigna Program Change a etiquetas de familia. [EMU-CJ-004](https://github.com/josxtm/FM1-USB-MULTIBOOT-/blob/ec7ea14f3c18e4c8ec4b75cd1da2f06454b3bbee/fm1-practice/knowledge-base/emulator/headless/evidence/EMU-CJ-004/profiles.json) y [Studio multifirmware](https://github.com/josxtm/FM1-USB-MULTIBOOT-/blob/eb08427431408950665527a7766701a446e82d23/research/studio-multifirmware-004/lab_contract_candidate.py) distinguen FWSC de APP_WASM. Tether, Workbench, Melodee y JIANT carecen aquí de la cadena completa de pin, ruta, captura y verificación en tablet.

Felucca 1.8.4 se identifica por el SHA256 ya fijado en SoundContract. [TRK_DEF](https://github.com/hugelton/Felucca/blob/a099e112dafc1654127ad5c9e560257dd0d31159/firmware/src/engines.c#L202-L204) y [felucca_init](https://github.com/hugelton/Felucca/blob/a099e112dafc1654127ad5c9e560257dd0d31159/firmware/src/main.c#L51-L71) aportan los siguientes valores internos.

| Parte y canal | Motor | Preset interno | Nombre en fuente |
|---|---|---|---|
| 1 | 0 | 4 | ANALOG ACID |
| 2 | 12 | 4 | FM6 PAD |
| 3 | 3 | 0 | LOFI PULSE LD |
| 4 | 10 | 0 | DRUM KIT |

[ROUT por defecto](https://github.com/hugelton/Felucca/blob/a099e112dafc1654127ad5c9e560257dd0d31159/firmware/src/params.c#L218) y [midi_track](https://github.com/hugelton/Felucca/blob/a099e112dafc1654127ad5c9e560257dd0d31159/firmware/src/seq.c#L1292) vinculan CH1-4 a partes. [midi_pc_load](https://github.com/hugelton/Felucca/blob/a099e112dafc1654127ad5c9e560257dd0d31159/firmware/src/ui.c#L1461-L1488) depende del motor y salta alias. R7 no lo invoca. Solo se eligen partes de fábrica. Se exige confirmación del estado y ruta. Las huellas de flash y LCD deben coincidir en ambas tomas. La LCD sola no acredita el timbre. El nombre describe el valor esperado de fábrica, también en bibliotecas anteriores de canal 1. La salida sigue siendo estéreo, sin aislamiento de stems.

El adaptador adicional cambia exclusivamente el canal de Note On y Off para partes 2–4 en una copia del contrato offline. Se conserva el binario de parte 1 y su identidad histórica. La selección de varios perfiles no autoriza su extracción masiva. Falta contraste físico individual y SQST-015.

La nota piloto de DRUM KIT es 36, bombo según [el mapa GM](https://github.com/hugelton/Felucca/blob/a099e112dafc1654127ad5c9e560257dd0d31159/firmware/src/engines.c#L191). R7 rechaza transponer percusión entre notas. Las partes melódicas usan la nota 60.
