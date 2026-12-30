# HYBRID GUI R1 · Matriz 128
Base QA10 f65be57201c83306bf5a2a3202fc23af7194d01a · directiva #8229796073.

HOST = prueba JVM/estructura explícita; CODE = código revisado/compilado, sin acreditar GUI física; PARTIAL = límite/validación pendiente indicada. Ninguna aceptación física acreditada. Las referencias de custodia quedan solo en el índice privado. Mejoras 2.0, incluido Routing Lab, reservadas.

| # | Requisito | Estado | Evidencia y alcance |
|---:|---|---|---|
| 001 | identidad HYBRID | CODE | Desk: navegación y rail; SmartTheme/HybridTheme: tokens compartidos |
| 002 | minimalismo+groovebox+hardware | CODE | Desk: navegación y rail; SmartTheme/HybridTheme: tokens compartidos |
| 003 | reducir bordes | CODE | Desk: navegación y rail; SmartTheme/HybridTheme: tokens compartidos |
| 004 | tipografía uniforme legible | CODE | Desk: navegación y rail; SmartTheme/HybridTheme: tokens compartidos |
| 005 | iconos antes que texto redundante | CODE | Desk: navegación y rail; SmartTheme/HybridTheme: tokens compartidos |
| 006 | superficies suaves/radios | CODE | Desk: navegación y rail; SmartTheme/HybridTheme: tokens compartidos |
| 007 | marca universal sin FM1 en nombres estilos | CODE | Desk: navegación y rail; SmartTheme/HybridTheme: tokens compartidos |
| 008 | todos módulos normalizados | PARTIAL | Revisión diferencial de componentes; faltan píxeles/gestos Android y revisión completa de todas las ventanas |
| 009 | relieve/sombra sutil | CODE | Desk: navegación y rail; SmartTheme/HybridTheme: tokens compartidos |
| 010 | iluminación discreta. | CODE | Desk: navegación y rail; SmartTheme/HybridTheme: tokens compartidos |
| 011 | navegación superior cinco vistas | CODE | Desk: navegación y rail; SmartTheme/HybridTheme: tokens compartidos |
| 012 | transporte cápsula compacta | CODE | Desk: navegación y rail; SmartTheme/HybridTheme: tokens compartidos |
| 013 | posición musical/tiempo digital real | HOST | HybridLayout.time + posición de Output/roll; prueba 219 |
| 014 | BPM directo | CODE | Tempo existente mediante acceso directo al selector; modificación durante STOP |
| 015 | Play/Stop/REC/Loop distinguibles | CODE | Desk: navegación y rail; SmartTheme/HybridTheme: tokens compartidos |
| 016 | barra lateral contextual herramientas por vista, overflow accesible para restantes | CODE | Desk: navegación y rail; SmartTheme/HybridTheme: tokens compartidos |
| 017 | eliminar duplicados no funciones | CODE | Desk: navegación y rail; SmartTheme/HybridTheme: tokens compartidos |
| 018 | ayuda long press sin ejecutar acción | CODE | Desk: navegación y rail; SmartTheme/HybridTheme: tokens compartidos |
| 019 | STOP/Panic siempre accesibles | CODE | Desk: navegación y rail; SmartTheme/HybridTheme: tokens compartidos |
| 020 | estado/recursos reales sin datos ficticios. Referencia: navegación arriba, herramientas lateral compacta, transporte centrado abajo, sin colisión con Dock ni área edición | CODE | Desk: navegación y rail; SmartTheme/HybridTheme: tokens compartidos |
| 021 | cabeceras pistas compactas | PARTIAL | Revisión diferencial de componentes; faltan píxeles/gestos Android y revisión completa de todas las ventanas |
| 022 | número/icono/nombre/instrumento | CODE | Desk.lanes: índice, icono, nombre, instrumento, M/S, medidor solo si Frame real; color del tema o override local |
| 023 | color individual | CODE | Desk.lanes: índice, icono, nombre, instrumento, M/S, medidor solo si Frame real; color del tema o override local |
| 024 | Mute/Solo/parámetros | CODE | Desk.lanes: índice, icono, nombre, instrumento, M/S, medidor solo si Frame real; color del tema o override local |
| 025 | nivel real por pista si disponible | CODE | Desk.lanes: índice, icono, nombre, instrumento, M/S, medidor solo si Frame real; color del tema o override local |
| 026 | bloques musicales bordes suaves | CODE | Desk.lanes: índice, icono, nombre, instrumento, M/S, medidor solo si Frame real; color del tema o override local |
| 027 | miniatura notas reales derivadas del score, no inventar clips ni audio | CODE | Desk.lanes: índice, icono, nombre, instrumento, M/S, medidor solo si Frame real; color del tema o override local |
| 028 | formas onda solo audio real disponible | PARTIAL | Sin formas de onda inventadas; no se añadió vista de onda por pista. Identidad de parte en recursos/mixer existente, no nueva identificación por parte en pista |
| 029 | identificación partes existentes | PARTIAL | Sin formas de onda inventadas; no se añadió vista de onda por pista. Identidad de parte en recursos/mixer existente, no nueva identificación por parte en pista |
| 030 | contraste partes/vacío | CODE | Desk.lanes: índice, icono, nombre, instrumento, M/S, medidor solo si Frame real; color del tema o override local |
| 031 | cuadrícula limpia compases/pulsos reconocibles | CODE | Desk.lanes: índice, icono, nombre, instrumento, M/S, medidor solo si Frame real; color del tema o override local |
| 032 | máxima área composición. | PARTIAL | Revisión diferencial de componentes; faltan píxeles/gestos Android y revisión completa de todas las ventanas |
| 033 | Piano Roll profesional | PARTIAL | Revisión diferencial de componentes; faltan píxeles/gestos Android y revisión completa de todas las ventanas |
| 034 | cursores circulares ambos ejes | PARTIAL | Revisión diferencial de componentes; faltan píxeles/gestos Android y revisión completa de todas las ventanas |
| 035 | sensibilidad vertical configurable QA10 (0.6 inicial), horizontal intacto | HOST | QA10: controles de ScrollCursor y VelocityGesture, arrastre relativo, conservación de editor avanzado; regresiones TestQa10 |
| 036 | knob VEL compacto arrastre un dedo | HOST | QA10: controles de ScrollCursor y VelocityGesture, arrastre relativo, conservación de editor avanzado; regresiones TestQa10 |
| 037 | NO carril VEL permanente ni divisor blanco, conservar editor flotante avanzado | HOST | QA10: controles de ScrollCursor y VelocityGesture, arrastre relativo, conservación de editor avanzado; regresiones TestQa10 |
| 038 | notas color pista | CODE | Roll: color de pista, Drum Grid, teclas y markers existentes; transformaciones comunes |
| 039 | Drum Grid groovebox | PARTIAL | Revisión diferencial de componentes; faltan píxeles/gestos Android y revisión completa de todas las ventanas |
| 040 | pasos activos color correspondiente | CODE | Roll: color de pista, Drum Grid, teclas y markers existentes; transformaciones comunes |
| 041 | mapas reales/preescucha | HOST | TestQa9Gui, TestFixExpanded, TestQa10: mapas originales, selección/zoom/edición y geometría histórica |
| 042 | teclado realista superficie máxima | PARTIAL | Revisión diferencial de componentes; faltan píxeles/gestos Android y revisión completa de todas las ventanas |
| 043 | iluminación momentánea teclas | CODE | Roll: color de pista, Drum Grid, teclas y markers existentes; transformaciones comunes |
| 044 | mixer consola | PARTIAL | Revisión diferencial de componentes; faltan píxeles/gestos Android y revisión completa de todas las ventanas |
| 045 | faders verticales/pan knobs | CODE | Roll: color de pista, Drum Grid, teclas y markers existentes; transformaciones comunes |
| 046 | medidores reales/master diferenciado | CODE | Roll: color de pista, Drum Grid, teclas y markers existentes; transformaciones comunes |
| 047 | acceso parámetros por pista | CODE | Roll: color de pista, Drum Grid, teclas y markers existentes; transformaciones comunes |
| 048 | preservar edición/selección/zoom/herramientas. | HOST | TestQa9Gui, TestFixExpanded, TestQa10: mapas originales, selección/zoom/edición y geometría histórica |
| 049 | panel FX inferior reducir altura ~60% respecto QA10 (captura ocupaba ~20% pantalla) | HOST | HybridLayout FX_HEIGHT=54 vs 134; TestHybrid confirma reducción 59.7% y no invasión de transporte |
| 050 | una sola franja compacta | CODE | Desk.panel: una franja con siete controles de parámetros, arco/arrastre relativo y acceso a parámetros; L/R según Frame |
| 051 | knobs un dedo | CODE | Desk.panel: una franja con siete controles de parámetros, arco/arrastre relativo y acceso a parámetros; L/R según Frame |
| 052 | Delay/Reverb/Chorus knobs | CODE | Desk.panel: una franja con siete controles de parámetros, arco/arrastre relativo y acceso a parámetros; L/R según Frame |
| 053 | espectro ventana flotante opcional, datos reales sin simulación | CODE | HybridSpectrumView: vista opcional, solo datos reales, actualiza al estar visible; icono de acceso |
| 054 | acceso icono | CODE | HybridSpectrumView: vista opcional, solo datos reales, actualiza al estar visible; icono de acceso |
| 055 | L/R compacto real | CODE | Desk.panel: una franja con siete controles de parámetros, arco/arrastre relativo y acceso a parámetros; L/R según Frame |
| 056 | FX ocultable completamente | CODE | Desk.panel: una franja con siete controles de parámetros, arco/arrastre relativo y acceso a parámetros; L/R según Frame |
| 057 | recuperar área pistas. | CODE | Desk.panel: una franja con siete controles de parámetros, arco/arrastre relativo y acceso a parámetros; L/R según Frame |
| 058 | editor DSP estilo hardware | CODE | ParameterPanel.DialTile: arcos, valor, arrastre y commit único; síntesis y FX; ayuda detalle |
| 059 | knobs arco/valor | CODE | ParameterPanel.DialTile: arcos, valor, arrastre y commit único; síntesis y FX; ayuda detalle |
| 060 | agrupación por función | CODE | ParameterPanel.DialTile: arcos, valor, arrastre y commit único; síntesis y FX; ayuda detalle |
| 061 | síntesis/FX separados | CODE | ParameterPanel.DialTile: arcos, valor, arrastre y commit único; síntesis y FX; ayuda detalle |
| 062 | rangos y tipos originales (selectores discretos donde corresponda) | HOST | TestQa9Gui: rango, selectores originales y rutas válidas; biblioteca DSP intacta |
| 063 | ayuda parámetros | CODE | ParameterPanel.DialTile: arcos, valor, arrastre y commit único; síntesis y FX; ayuda detalle |
| 064 | Pad HYBRID | PARTIAL | Revisión diferencial de componentes; faltan píxeles/gestos Android y revisión completa de todas las ventanas |
| 065 | fondo oscuro suave/bordes individuales | CODE | PerformancePad: oscuro, bordes y texto con contraste; estado momentáneo y controles compactos conservados |
| 066 | iluminación momentánea | CODE | PerformancePad: oscuro, bordes y texto con contraste; estado momentáneo y controles compactos conservados |
| 067 | menos redundancia sin perder nota/MIDI/instrumento | CODE | PerformancePad: oscuro, bordes y texto con contraste; estado momentáneo y controles compactos conservados |
| 068 | REC/OD/cuanti/bancos compactos | CODE | PerformancePad: oscuro, bordes y texto con contraste; estado momentáneo y controles compactos conservados |
| 069 | cualquier entero 4–16, filas incompletas centradas sin scroll | HOST | TestQa10: 156 geometrías 4–16, filas incompletas centradas; TestLivePadR7/QA9: contactos, bancos y retrigger |
| 070 | asignación compacta sin recortes | PARTIAL | Revisión diferencial de componentes; faltan píxeles/gestos Android y revisión completa de todas las ventanas |
| 071 | nombres auto/custom | HOST | TestQa10: 156 geometrías 4–16, filas incompletas centradas; TestLivePadR7/QA9: contactos, bancos y retrigger |
| 072 | retrigger/multitouch/bancos/preescucha QA10 intactos. | HOST | TestQa10: 156 geometrías 4–16, filas incompletas centradas; TestLivePadR7/QA9: contactos, bancos y retrigger |
| 073 | cabeceras paneles uniformes | PARTIAL | Revisión diferencial de componentes; faltan píxeles/gestos Android y revisión completa de todas las ventanas |
| 074 | Dock cápsula | CODE | PanelDock: cápsula, iconos diferenciados, tres bordes y estado real; recursos restaurados sin modal |
| 075 | iconos distintos | CODE | PanelDock: cápsula, iconos diferenciados, tres bordes y estado real; recursos restaurados sin modal |
| 076 | tres posiciones (abajo centro, izquierda centro, derecha centro) | CODE | PanelDock: cápsula, iconos diferenciados, tres bordes y estado real; recursos restaurados sin modal |
| 077 | indicadores activo/minimizado | CODE | PanelDock: cápsula, iconos diferenciados, tres bordes y estado real; recursos restaurados sin modal |
| 078 | mover/resize/restaurar | CODE | PanelDock: cápsula, iconos diferenciados, tres bordes y estado real; recursos restaurados sin modal |
| 079 | ocultar padre al navegar hijo, atrás restaura | CODE | PanelDock: cápsula, iconos diferenciados, tres bordes y estado real; recursos restaurados sin modal |
| 080 | no modal sin dim salvo diálogos críticos/SAF | CODE | PanelDock: cápsula, iconos diferenciados, tres bordes y estado real; recursos restaurados sin modal |
| 081 | ajustar tamaño contenido, no cortar controles | PARTIAL | Revisión diferencial de componentes; faltan píxeles/gestos Android y revisión completa de todas las ventanas |
| 082 | XCHORD/Arpeggiator/Swing/Humanizer | CODE | PanelDock: cápsula, iconos diferenciados, tres bordes y estado real; recursos restaurados sin modal |
| 083 | Arranger/automatización/biblioteca/conexiones y demás herramientas existentes | PARTIAL | Revisión diferencial de componentes; faltan píxeles/gestos Android y revisión completa de todas las ventanas |
| 084 | ayuda contextual/Atrás. Ocultar Dock vacío, sin franja reservada gigante. | PARTIAL | Revisión diferencial de componentes; faltan píxeles/gestos Android y revisión completa de todas las ventanas |
| 085 | HYBRID DARK predeterminado (fondo #10191e panel #26353e acento #ff9b76 texto #dce9ec) | HOST | TestHybrid: 9 tokens de fábrica, 72 contrastes y acento independiente; round-trip v1 |
| 086 | GROOVEBOX (#d9dddf/#eef1f2/#ff783c/#28333a) | HOST | TestHybrid: 9 tokens de fábrica, 72 contrastes y acento independiente; round-trip v1 |
| 087 | NEON DARK (#0f1013/#24272d/#bbff00/#e7e9ed) | HOST | TestHybrid: 9 tokens de fábrica, 72 contrastes y acento independiente; round-trip v1 |
| 088 | VINTAGE AMBER (#181710/#302b1d/#efb552/#e9d1a0) | HOST | TestHybrid: 9 tokens de fábrica, 72 contrastes y acento independiente; round-trip v1 |
| 089 | ORGANIC (#e5dfcf/#c5cabb/#c67760/#344d40) | HOST | TestHybrid: 9 tokens de fábrica, 72 contrastes y acento independiente; round-trip v1 |
| 090 | INDUSTRIAL (#323638/#494e50/#eaa044/#e4e6e5) | HOST | TestHybrid: 9 tokens de fábrica, 72 contrastes y acento independiente; round-trip v1 |
| 091 | MONOCHROME (#e7e7e7/#c7c7c7/#222222/#222222) | HOST | TestHybrid: 9 tokens de fábrica, 72 contrastes y acento independiente; round-trip v1 |
| 092 | CYBER NEON (#091724/#162b40/#42d9ff/#c4ecfa) | HOST | TestHybrid: 9 tokens de fábrica, 72 contrastes y acento independiente; round-trip v1 |
| 093 | RETRO STUDIO (#e4dfcd/#c4bfad/#c84535/#30322e). Valores referencias ajustables por contraste, una arquitectura/componentes/tokens compartidos, no nueve implementaciones. No sustituir preferencias existentes al migrar | HOST | TestHybrid: 9 tokens de fábrica, 72 contrastes y acento independiente; round-trip v1 |
| 094 | estilo y acento independientes | HOST | TestHybrid: 9 tokens de fábrica, 72 contrastes y acento independiente; round-trip v1 |
| 095 | ocho rápidos lima #BBFF00 azul #619BFF turquesa #67DAC6 violeta #B59DE5 naranja #FF9B76 rojo #FF626C esmeralda #35C98B plata #BFC8D0, conservar también todas paletas anteriores | HOST | TestHybrid: 9 tokens de fábrica, 72 contrastes y acento independiente; round-trip v1 |
| 096 | rueda cromática compacta | PARTIAL | Revisión diferencial de componentes; faltan píxeles/gestos Android y revisión completa de todas las ventanas |
| 097 | anillo matiz táctil directo | PARTIAL | Revisión diferencial de componentes; faltan píxeles/gestos Android y revisión completa de todas las ventanas |
| 098 | zona interior 2D saturación/luminosidad o brillo HSV coherente con conversión | PARTIAL | Revisión diferencial de componentes; faltan píxeles/gestos Android y revisión completa de todas las ventanas |
| 099 | eliminar barras horizontales de color | CODE | HybridColorPicker: rueda/HEX, muestra, recientes/favoritos, compartida con temas, paleta de pista y pads; no deslizadores de color |
| 100 | HEX/RGB opcional | CODE | HybridColorPicker: rueda/HEX, muestra, recientes/favoritos, compartida con temas, paleta de pista y pads; no deslizadores de color |
| 101 | muestra pequeña | CODE | HybridColorPicker: rueda/HEX, muestra, recientes/favoritos, compartida con temas, paleta de pista y pads; no deslizadores de color |
| 102 | favoritos/recientes | CODE | HybridColorPicker: rueda/HEX, muestra, recientes/favoritos, compartida con temas, paleta de pista y pads; no deslizadores de color |
| 103 | común temas/pistas/pads | CODE | HybridColorPicker: rueda/HEX, muestra, recientes/favoritos, compartida con temas, paleta de pista y pads; no deslizadores de color |
| 104 | fondos/textos/iconos/cuadrículas/notas personalizables | CODE | HybridColorPicker: rueda/HEX, muestra, recientes/favoritos, compartida con temas, paleta de pista y pads; no deslizadores de color |
| 105 | transparencia/densidad/tamaño texto independientes | PARTIAL | Revisión diferencial de componentes; faltan píxeles/gestos Android y revisión completa de todas las ventanas |
| 106 | preview inmediato reversible cancelar | PARTIAL | Revisión diferencial de componentes; faltan píxeles/gestos Android y revisión completa de todas las ventanas |
| 107 | migrar todos temas previos | HOST | TestHybrid 16 variantes legacy; TestSmartGui y TestThemePublish conservan .seqtheme v1 |
| 108 | importar/exportar/guardar .seqtheme compatible, validar entradas. 72 combinaciones 9x8, probar contraste y semántica REC/error/mute/solo no dependiente solo color. Rueda real táctil no dibujo inerte. | HOST | TestHybrid 16 variantes legacy; TestSmartGui y TestThemePublish conservan .seqtheme v1 |
| 109 | QA10 protegida | HOST | Base QA10 SHA exacto, ocho blobs base, catalog/producción y regresiones; solo GUI modificada |
| 110 | 14 motores/66 sonidos | HOST | Base QA10 SHA exacto, ocho blobs base, catalog/producción y regresiones; solo GUI modificada |
| 111 | libns/libsq_dsp008 byte exactas | HOST | Base QA10 SHA exacto, ocho blobs base, catalog/producción y regresiones; solo GUI modificada |
| 112 | arquitectura secuenciador intacta | HOST | Base QA10 SHA exacto, ocho blobs base, catalog/producción y regresiones; solo GUI modificada |
| 113 | proyectos/bancos/config preservados (bancos v1/v2) | HOST | Base QA10 SHA exacto, ocho blobs base, catalog/producción y regresiones; solo GUI modificada |
| 114 | edición PLAY/LOOP | HOST | Base QA10 SHA exacto, ocho blobs base, catalog/producción y regresiones; solo GUI modificada |
| 115 | ownership/cuotas y protección hot swap | HOST | Base QA10 SHA exacto, ocho blobs base, catalog/producción y regresiones; solo GUI modificada |
| 116 | auditoría gráfica todas vistas/paneles | PARTIAL | Revisión diferencial de componentes; faltan píxeles/gestos Android y revisión completa de todas las ventanas |
| 117 | táctil/resize/densidades, targets >=48dp y textos legibles | PARTIAL | Revisión diferencial de componentes; faltan píxeles/gestos Android y revisión completa de todas las ventanas |
| 118 | contraste nueve estilos | HOST | TestHybrid 16 variantes legacy; TestSmartGui y TestThemePublish conservan .seqtheme v1 |
| 119 | migración | HOST | TestHybrid 16 variantes legacy; TestSmartGui y TestThemePublish conservan .seqtheme v1 |
| 120 | rendimiento GUI sin afectar DSP (no trabajo gráfico en callback audio, no render espectro oculto) | PARTIAL | Revisión diferencial de componentes; faltan píxeles/gestos Android y revisión completa de todas las ventanas |
| 121 | regresiones agrupadas, preservar knob VEL selección/undo, auto partes, Pad redobles/REC/OD/multitouch, STOP/Panic, bancos/SAF, persistencia, temas/Dock | HOST | Base QA10 SHA exacto, ocho blobs base, catalog/producción y regresiones; solo GUI modificada |
| 122 | única APK experimental SEQTIK-STUDIO-HYBRID-GUI-R1-arm64.apk | HOST | APK final SHA, 43 CRC, firma experimental, ARM64 SDK31/36, ELF+ZIP 16KiB y validación pin instalada; 15 controles. |
| 123 | firma auto independiente ARM64 SDK31–36 16KiB sin Termux | HOST | APK final SHA, 43 CRC, firma experimental, ARM64 SDK31/36, ELF+ZIP 16KiB y validación pin instalada; 15 controles. |
| 124 | anteriores/F00C intactos | HOST | Base QA10 SHA exacto, ocho blobs base, catalog/producción y regresiones; solo GUI modificada |
| 125 | Central Archive v1.4 | PARTIAL | Custodia final se acredita fuera del ZIP mediante recibos de relectura y registro privado; no afirmar antes de comprobar |
| 126 | APK + ZIP continuidad en Dropbox /FM1_FILES/SEQTIK y respaldo autorizado, índice maestro actualizado, ruta/id/nombre/tamaño/SHA/enlace, relectura y verificación cruzada antes de cierre | PARTIAL | Custodia final se acredita fuera del ZIP mediante recibos de relectura y registro privado; no afirmar antes de comprobar |
| 127 | sin merge ni cambios permisos | CODE | Rama propia; sin merge, permisos ni mejoras 2.0; sin render/audio; descargas oficiales gratuitas |
| 128 | sin audio fuera tablet, coste adicional 0€. | CODE | Rama propia; sin merge, permisos ni mejoras 2.0; sin render/audio; descargas oficiales gratuitas |

