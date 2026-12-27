# SQST-GUI-001 · Matriz de iconos

La vista de pistas sigue la imagen de referencia. Los ocho grupos inferiores contienen 45 acciones táctiles. El encabezado y la segunda barra siguen visibles en los editores. En Android 16 virtual, TestStudio envía MotionEvent a Desk, pulsa opciones y comprueba cambios de estado, datos y eventos. Las pruebas de sonido físico siguen pendientes.

| Icono o zona | Función y gesto | Implementación | Prueba automatizada y alcance |
|---|---|---|---|
| ▶ Play | Iniciar o reanudar | Studio.play, Output.play, Desk.lower 0 | lowerTransportGrid comprueba reanudación. clock comprueba el plan de inicio. Salida real pendiente |
| Ⅱ Pausa | Suspender el transporte | Output.pause, Live.flush | lowerTransportGrid y liveOwnership |
| ■ Stop | Interrumpir, desarmar y liberar | Studio.stop, Output.stream, release | lowerTransportGrid, keyboard, liveOwnership. Cola acústica pendiente |
| ● REC | Armar o desarmar por pasos o sobre base en marcha | Studio.arm, capture, Roll.touchKey | gui, keyboard, multiPointer. Sincronía física pendiente |
| ⇄ Bucle | Alternar repetición por compases | Studio.loop, Output.loop, Plan.period | lowerTransportGrid y clock |
| ↖ Selección, Multi | Elegir una o varias notas | Desk.tool 0, Edit.select | lowerTracksAndEdit y piano |
| ✎ Lápiz | Añadir tocando una celda | Desk.tool 1, Roll.up, Edit.add | piano y drums |
| ◇ Borrar | Tocar una nota para quitarla | Desk.tool 2, Edit.remove | piano |
| ✂ Tijeras | Tocar dentro para dividir. Mantener 500 ms para cortar selección al portapapeles | Desk.tool 3, Desk.onTouchEvent, Edit.split | piano y cutClipboardAndMappings |
| ▣ Copiar y ▤ pegar | Copiar selección y tocar destino, conservando intervalos | Desk.tool 4, Edit.copy y paste | lowerTracksAndEdit, piano y cutClipboardAndMappings |
| × Eliminar | Borrar el grupo seleccionado | Desk.tool 5 | piano y lowerTracksAndEdit |
| ↶ y ↷ | Deshacer y rehacer hasta 32 revisiones | Studio.history | piano, gui, quantizeAndUndo |
| Grid | Alternar líneas de subdivisión en Piano Roll y pistas | Desk.lower 2 y tools | lowerTransportGrid |
| Figuras 1/1, 1/2, 1/4, 1/8, 1/16 y 1/32 | Elegir 3840, 1920, 960, 480, 240 o 120 ticks | Studio.step | lowerTransportGrid, piano y captures |
| ◎ Snap y Q | Ajuste al editar. Q cuantiza inicios seleccionados sin alterar las duraciones | Roll.snap y Edit.quantize | piano y quantizeAndUndo |
| −, barra y + | Reducir, elegir tramo y ampliar. El centro inferior restablece los 32 compases | Roll.zoom y Desk.tools | lowerTransportGrid y piano |
| ‹ ›, Oct −/+, ↕ −/+ | Tramo anterior o siguiente, octava y escala vertical | Roll.nav, low, base y rows | piano, keyboard y quantizeAndUndo |
| Kick, Snare, Bass, Lead, Pad, Vox | Abrir la pista 1 a 6 en su editor según el instrumento asignado | Desk.lower 4 y Roll.lane | lowerTracksAndEdit recorre las seis |
| M y auriculares | Silencio y solo de la pista | Track.mute y solo, Plan.timeline | lowerTracksAndEdit y limits |
| + Pista | Añadir y asignar, máximo 16 pistas | Desk.tools y lower 4, Studio.instrument | lowerTracksAndEdit, selección de preset 3 |
| Filtro y resonancia | ANALOG CUT/RES, TRIO CUT/RES, NOISE FREQ/RES | Desk.fx, parameter y setE | processing y cutClipboardAndMappings |
| Drive | Distorsión de pista DIST | Desk.fx, control 4 | processing y prueba C de lectura/escritura |
| Decay | DEC de envolvente o DECY de DRUM | control 1 o setE 3 | processing y prueba C de exclusión ADSR en DRUM |
| Delay, Reverb y Chorus | Envíos DLY, REV y CHOR del núcleo original | control 6, 7 y 5 | processing para los dos primeros y prueba C de las ocho ranuras |
| Espectro / Parámetros | Abrir el listado E y ADSR/FX, ajustar con deslizador | Studio.inspect, parameters, slider, controls.c | processing prueba el diálogo con descriptores de ensayo. Consulta JNI física pendiente |
| ☰ Menú | Instrumentos, grupos de pistas, tema, rendimiento y ayuda | Desk.menu | lowerSystemPersistence activa cambio de tema |
| ⊞ Nuevo | Reiniciar tras confirmación | Desk.newProject | lowerSystemPersistence |
| Carpeta y disquete | Abrir proyecto local y guardar de forma atómica | Studio.files | lowerSystemPersistence guarda y restaura el JSON |
| CPU y medidor | Ver CPU, PSS, p99, cortes y voces | Studio.metrics | lowerSystemPersistence verifica estado sin lectura. Cifras reales pendientes |
| ⚙ Ajustes | Escucha, tema, velocidad, instrumento | Desk.settings | lowerTransportGrid y lowerSystemPersistence |
| Oscuro y Claro | Cambiar tema | Desk.lower 7 | lowerTransportGrid |
| ♪ Tempo | Ajustar 30–300 BPM | Studio.slider, Plan.timeline | lowerTransportGrid y clock |
| Pistas, Piano Roll, Drum Grid, Teclado | Cambiar vista, selector de pista y preset a la derecha | Roll.tabs | captures, lowerTracksAndEdit, quantizeAndUndo |
| Teclas verticales y Escucha | Preescucha, terminar al levantar o cancelar | Roll.down, Studio.preview, Live | quantizeAndUndo y liveOwnership. Audición en tablet pendiente |
| Bloque de nota y extremos | Arrastrar para transportar, mover, acortar o alargar | Roll.move y Edit.shift | piano incluye desplazamiento vertical fuera de rejilla y cancelación |
| VEL | Deslizar en la banda, ajustar valor numérico visible | Edit.velocity y Studio.slider | piano y quantizeAndUndo |
| 16 y 32 | Resolución de batería de un compás, pulsar paso o deslizar verticalmente | Edit.DRUM y drumName, Roll.up | drums verifica los ocho carriles y 16 eventos |
| Nota, Mayor, Menor, 7, Maj7, m7, Sus2, Sus4, Dim, Dim7 | Elegir intervalos para teclado y piano | Edit.chord | keyboard recorre las diez opciones |
| Insertar, Inicio, teclado | Añadir por figura desde cursor o volver al principio del tramo. Pulsaciones simultáneas comparten inicio | Roll.touchKey y cursor | keyboard y multiPointer. recordAgainstClock comprueba Inicio y registro sobre el cabezal neutro. Monitorización física pendiente.|

El contador, 4/4 fijo, etiquetas, escala de frecuencias y barras L/R son indicadores. N/D significa que el proveedor o motor carece de ese control. El selector FM6 SLOT permanece reservado. Las pruebas del mezclador y los controles no certifican interpretación ni sonido en tiempo real.
