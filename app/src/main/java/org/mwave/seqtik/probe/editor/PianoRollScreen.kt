package org.mwave.seqtik.probe.editor

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.*
import org.mwave.seqtik.editor.PhraseEditor

internal val pitchNames = listOf("C", "C♯", "D", "D♯", "E", "F", "F♯", "G", "G♯", "A", "A♯", "B")

internal fun pitchLabel(pitch: Int) = "${pitchNames[pitch % 12]}${pitch / 12 - 1}"

@Composable
fun PianoRollScreen(
    model: EditorViewModel,
    midiStatus: String,
    onBack: () -> Unit,
    onPanic: () -> Unit,
) {
    var help by rememberSaveable { mutableStateOf(false) }
    var details by rememberSaveable { mutableStateOf(false) }
    var scale by rememberSaveable { mutableStateOf(false) }
    val enabled = !model.busy
    val selected = model.selected
    DisposableEffect(model) { onDispose { model.cancelGesture() } }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Tool(
                    "‹",
                    "Volver",
                    onClick = {
                        model.cancelGesture()
                        onBack()
                    },
                )
                Text("PIANO ROLL", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                Tool("ⓘ", "Ayuda Piano roll", onClick = { help = true })
            }
        },
        bottomBar = {
            Surface(tonalElevation = 4.dp) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Edición · sin salida MIDI",
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Text(midiStatus, maxLines = 1, style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(onClick = onPanic, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("PANIC")
                    }
                }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 8.dp)) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Tool("✎", "Lápiz: añadir notas", enabled, model.tool == EditorViewModel.Tool.DRAW) {
                    model.tool(EditorViewModel.Tool.DRAW)
                }
                Tool(
                    "↖",
                    "Seleccionar y mover",
                    enabled,
                    model.tool == EditorViewModel.Tool.SELECT,
                ) {
                    model.tool(EditorViewModel.Tool.SELECT)
                }
                Tool("↔", "Cambiar duración", enabled, model.tool == EditorViewModel.Tool.RESIZE) {
                    model.tool(EditorViewModel.Tool.RESIZE)
                }
                Tool("✥", "Desplazar rejilla", enabled, model.tool == EditorViewModel.Tool.PAN) {
                    model.tool(EditorViewModel.Tool.PAN)
                }
                Tool("↶", "Deshacer", enabled && model.canUndo) { model.undo() }
                Tool("↷", "Rehacer", enabled && model.canRedo) { model.redo() }
                Tool("♬", "SMART SCALE", enabled && model.draft.notes.isNotEmpty()) { scale = true }
                Tool("⋯", "Más herramientas", enabled) { details = true }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Notas: ${model.draft.notes.size}",
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.labelMedium,
                )
                Text(
                    "${model.draft.bars} compás(es) · 1/16",
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            Text(
                when (model.tool) {
                    EditorViewModel.Tool.DRAW -> "Lápiz · toca para crear; arrastra para alargar"
                    EditorViewModel.Tool.SELECT ->
                        "Selección · arrastra una nota; borde derecho para duración"
                    EditorViewModel.Tool.RESIZE -> "Duración · arrastra una nota hacia los lados"
                    EditorViewModel.Tool.PAN -> "Mano · desplaza; pellizca con dos dedos para zoom"
                },
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
            )
            Roll(model, Modifier.fillMaxWidth().weight(1f))
            Text(
                selected?.let {
                    "${pitchLabel(it.pitch)} · ${it.endTick-it.startTick} ticks · Vel ${it.velocity}"
                } ?: "Sin nota seleccionada",
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
            )
            Text(
                model.status,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
            )
        }
    }
    if (details)
        AlertDialog(
            onDismissRequest = { details = false },
            title = { Text("Herramientas del editor") },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text("Paso ${model.cursorStep+1} · ${pitchLabel(model.cursorPitch)}")
                    fun invoke(action: () -> Unit) {
                        action()
                        details = false
                    }
                    val actions = mutableListOf<EditorMenuAction>()
                    fun addAction(label: String, allowed: Boolean, run: () -> Unit) {
                        actions.add(EditorMenuAction(label, allowed, run))
                    }
                    addAction("Añadir nota", enabled) { invoke(model::add) }
                    addAction("Mover aquí", enabled && selected != null) { invoke(model::move) }
                    addAction("Borrar", enabled && selected != null) { invoke(model::delete) }
                    addAction("Siguiente nota", enabled && model.draft.notes.isNotEmpty()) {
                        invoke(model::selectNext)
                    }
                    addAction("Paso −", enabled && model.cursorStep > 0) {
                        invoke { model.cursor(model.cursorStep - 1, model.cursorPitch) }
                    }
                    addAction("Paso +", enabled && model.cursorStep < model.draft.bars * 16 - 1) {
                        invoke { model.cursor(model.cursorStep + 1, model.cursorPitch) }
                    }
                    addAction("Nota −", enabled && model.cursorPitch > 0) {
                        invoke { model.cursor(model.cursorStep, model.cursorPitch - 1) }
                    }
                    addAction("Nota +", enabled && model.cursorPitch < 127) {
                        invoke { model.cursor(model.cursorStep, model.cursorPitch + 1) }
                    }
                    addAction("Octava −", enabled && model.cursorPitch > 0) {
                        invoke {
                            model.cursor(model.cursorStep, model.cursorPitch - 12)
                            model.viewport(model.firstStep, (127 - model.cursorPitch - 4).toFloat())
                        }
                    }
                    addAction("Octava +", enabled && model.cursorPitch < 127) {
                        invoke {
                            model.cursor(model.cursorStep, model.cursorPitch + 12)
                            model.viewport(model.firstStep, (127 - model.cursorPitch - 4).toFloat())
                        }
                    }
                    addAction("Duración −", enabled && selected != null) {
                        invoke { model.resize(-1) }
                    }
                    addAction("Duración +", enabled && selected != null) { invoke { model.resize(1) } }
                    addAction("Vel −", enabled && selected != null) { invoke { model.velocity(-8) } }
                    addAction("Vel +", enabled && selected != null) { invoke { model.velocity(8) } }
                    addAction("Cuantizar", enabled && model.draft.notes.isNotEmpty()) {
                        invoke(model::quantize)
                    }
                    addAction("Compás −", enabled && model.draft.bars > 1) {
                        invoke { model.bars(-1) }
                    }
                    addAction("Compás +", enabled && model.draft.bars < 8) { invoke { model.bars(1) } }
                    addAction("Zoom −", model.cellDp > 24) {
                        invoke {
                            model.viewport(
                                model.firstStep,
                                model.firstRow,
                                model.cellDp / 1.25f,
                                model.rowDp / 1.1f,
                            )
                        }
                    }
                    addAction("Zoom +", model.cellDp < 100) {
                        invoke {
                            model.viewport(
                                model.firstStep,
                                model.firstRow,
                                model.cellDp * 1.25f,
                                model.rowDp * 1.1f,
                            )
                        }
                    }
                    addAction("Guardar", enabled) { invoke(model::save) }
                    addAction("Recuperar", enabled) { invoke(model::load) }
                    val groups = listOf(
                        "Edición" to actions.subList(0, 4),
                        "Posición" to actions.subList(4, 10),
                        "Nota" to actions.subList(10, 15),
                        "Vista" to actions.subList(15, 19),
                        "Proyecto" to actions.subList(19, 21),
                    )
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val columns = if (maxWidth >= 280.dp) 2 else 1
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            groups.forEachIndexed { index, (heading, items) ->
                                if (index > 0) HorizontalDivider()
                                Text(
                                    heading,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                                items.chunked(columns).forEach { row ->
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        row.forEach { action ->
                                            Action(action.label, action.enabled, Modifier.weight(1f), action.run)
                                        }
                                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { details = false }) { Text("Cerrar herramientas") }
            },
        )
    if (scale && !model.busy)
        ScaleDialog(model.draft, model.selectedId, { scale = false }, model::applyScale)
    if (help)
        AlertDialog(
            onDismissRequest = { help = false },
            title = { Text("Ayuda Piano roll") },
            text = {
                Text(
                    "✎ Lápiz: toca una celda vacía para añadir; arrastra para elegir duración. ↖ Selección: toca y arrastra notas; el asa derecha cambia duración. ↔ Duración: toda la nota funciona como asa. ✥ Mano: desplaza sin editar. Dos dedos desplazan y hacen zoom en cualquier modo; cancelan una edición pendiente.\n\nLa silueta es una previsualización: al soltar se confirma en una sola operación de Deshacer. Límites MIDI y frase, rejilla 1/16. El teclado visual no envía notas. ⋯ conserva controles precisos, intensidad, compases y guardado. ♬ SMART SCALE ajusta alturas con vista previa y alcance explícito. No inicia reproducción ni transmite MIDI."
                )
            },
            confirmButton = { TextButton(onClick = { help = false }) { Text("Entendido") } },
        )
}

@Composable
private fun Roll(model: EditorViewModel, modifier: Modifier) {
    val density = LocalDensity.current.density
    val key = 52f * density
    val ruler = 24f * density
    val accent = MaterialTheme.colorScheme.primary
    val paint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = android.graphics.Typeface.DEFAULT_BOLD }
    }
    Canvas(
        modifier
            .testTag("piano-grid")
            .semantics {
                contentDescription =
                    "Piano roll táctil; teclado visual sin MIDI. Controles alternativos en Más herramientas."
                stateDescription =
                    "${model.draft.notes.size} notas; paso ${model.firstStep}; fila ${model.firstRow}; zoom ${model.cellDp}"
            }
            .pointerInput(model, density) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (model.busy) return@awaitEachGesture
                    val origin = down.position
                    val cell = model.cellDp * density
                    val row = model.rowDp * density
                    val step = floor((origin.x - key) / cell + model.firstStep).toInt()
                    val pitch = 127 - floor((origin.y - ruler) / row + model.firstRow).toInt()
                    val onGrid =
                        origin.x >= key &&
                            origin.y >= ruler &&
                            step in 0 until model.draft.bars * 16 &&
                            pitch in 0..127
                    val hits =
                        if (onGrid)
                            model.draft.notes.filter {
                                it.pitch == pitch &&
                                    (origin.x - key) / cell + model.firstStep >=
                                        it.startTick.toFloat() / PhraseEditor.STEP &&
                                    (origin.x - key) / cell + model.firstStep <
                                        it.endTick.toFloat() / PhraseEditor.STEP
                            }
                        else emptyList()
                    val hit = hits.find { it.id == model.selectedId } ?: hits.lastOrNull()
                    val right =
                        hit?.let {
                            key +
                                (it.endTick.toFloat() / PhraseEditor.STEP - model.firstStep) * cell
                        }
                    val resize = right != null && right - origin.x <= min(12 * density, cell * .3f)
                    var navigating = model.tool == EditorViewModel.Tool.PAN
                    if (onGrid && !navigating) model.beginGesture(step, pitch, hit?.id, resize)
                    else if (origin.x < key && origin.y >= ruler)
                        model.cursor(model.cursorStep, pitch.coerceIn(0, 127))
                    down.consume()
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.changes.any { it.isConsumed }) {
                                model.cancelGesture()
                                break
                            }
                            val pressed = event.changes.count { it.pressed }
                            if (pressed == 0) {
                                if (!navigating) model.commitGesture()
                                break
                            }
                            if (pressed > 1) {
                                model.cancelGesture()
                                navigating = true
                            }
                            if (navigating) {
                                val pan = event.calculatePan()
                                val zoom = if (pressed > 1) event.calculateZoom() else 1f
                                val center = event.calculateCentroid(useCurrent = false)
                                if (center.x.isFinite() && center.y.isFinite()) {
                                    val oldCell = model.cellDp * density
                                    val oldRow = model.rowDp * density
                                    val newCell = (model.cellDp * zoom).coerceIn(24f, 100f)
                                    val newRow = (model.rowDp * zoom).coerceIn(20f, 48f)
                                    val anchorX = (center.x - key).coerceAtLeast(0f)
                                    val anchorY = (center.y - ruler).coerceAtLeast(0f)
                                    val nextX =
                                        model.firstStep + anchorX / oldCell -
                                            (anchorX + pan.x) / (newCell * density)
                                    val nextY =
                                        model.firstRow + anchorY / oldRow -
                                            (anchorY + pan.y) / (newRow * density)
                                    model.viewport(
                                        nextX.coerceIn(
                                            0f,
                                            max(
                                                0f,
                                                model.draft.bars * 16 -
                                                    (size.width - key) / (newCell * density),
                                            ),
                                        ),
                                        nextY.coerceIn(
                                            0f,
                                            max(
                                                0f,
                                                128 - (size.height - ruler) / (newRow * density),
                                            ),
                                        ),
                                        newCell,
                                        newRow,
                                    )
                                }
                            } else if (onGrid) {
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                model.updateGesture(
                                    ((change.position.x - origin.x) / cell).roundToInt(),
                                    -((change.position.y - origin.y) / row).roundToInt(),
                                )
                            }
                            event.changes.forEach { it.consume() }
                        }
                    } finally {
                        model.cancelGesture()
                    }
                }
            }
    ) {
        val cell = model.cellDp * density
        val row = model.rowDp * density
        val rows = ceil((size.height - ruler) / row).toInt() + 1
        val startRow = floor(model.firstRow).toInt()
        fun label(text: String, x: Float, y: Float, color: Color = Color.White, font: Float = 11f) {
            paint.textSize = font * density
            paint.color =
                android.graphics.Color.argb(
                    (color.alpha * 255).toInt(),
                    (color.red * 255).toInt(),
                    (color.green * 255).toInt(),
                    (color.blue * 255).toInt(),
                )
            drawContext.canvas.nativeCanvas.drawText(text, x, y, paint)
        }
        drawRect(Color(0xFF101D27))
        clipRect(top = ruler) {
            for (r in startRow..min(127, startRow + rows)) {
                val pitch = 127 - r
                val y = ruler + (r - model.firstRow) * row
                val black = pitch % 12 in listOf(1, 3, 6, 8, 10)
                drawRect(
                    if (black) Color(0xFF14232D) else Color(0xFF1E323E),
                    Offset(key, y),
                    Size(size.width - key, row),
                )
                drawLine(Color(0xFF6A8490), Offset(key, y), Offset(size.width, y))
                drawRect(Color(0xFFE2EBED), Offset(0f, y), Size(key - 2, row - 1))
                if (black) drawRect(Color(0xFF18252D), Offset(0f, y), Size(key * .78f, row - 1))
                if (pitch == model.cursorPitch)
                    drawRect(accent.copy(alpha = .45f), Offset(0f, y), Size(key - 2, row - 1))
                label(
                    pitchLabel(pitch),
                    3 * density,
                    y + row * .68f,
                    if (black) Color.White else Color(0xFF11232C),
                )
            }
        }
        clipRect(left = key, top = 0f) {
            for (s in
                floor(model.firstStep).toInt()..min(
                        model.draft.bars * 16,
                        ceil(model.firstStep + (size.width - key) / cell).toInt(),
                    )) {
                val x = key + (s - model.firstStep) * cell
                drawLine(
                    if (s % 4 == 0) Color(0xFF68818C) else Color(0xFF6A8490),
                    Offset(x, ruler),
                    Offset(x, size.height),
                    if (s % 16 == 0) 2 * density else 1f,
                )
                if (s % 4 == 0 && s < model.draft.bars * 16)
                    label("${s/16+1}.${s%16/4+1}", x + 4 * density, 16 * density, Color(0xFFBCD2D8))
            }
        }
        clipRect(left = key, top = ruler) {
            val preview = model.previewNote
            (model.draft.notes.filter { it.id != preview?.id } + listOfNotNull(preview)).forEach { n
                ->
                val x = key + (n.startTick.toFloat() / PhraseEditor.STEP - model.firstStep) * cell
                val y = ruler + (127 - n.pitch - model.firstRow) * row + 2 * density
                val width = (n.endTick - n.startTick).toFloat() / PhraseEditor.STEP * cell
                val h = row - 4 * density
                if (x + width >= key && x <= size.width && y + h >= ruler && y <= size.height) {
                    drawRoundRect(
                        if (n == preview) accent.copy(alpha = .55f) else accent,
                        Offset(x + 1, y),
                        Size(max(1f, width - 2), h),
                        androidx.compose.ui.geometry.CornerRadius(4 * density),
                    )
                    if (n.id == model.selectedId || n == preview) {
                        drawRoundRect(
                            Color.White,
                            Offset(x + 1, y),
                            Size(max(1f, width - 2), h),
                            androidx.compose.ui.geometry.CornerRadius(4 * density),
                            style = Stroke(2 * density),
                        )
                        drawLine(
                            Color.White,
                            Offset(x + width - 6 * density, y + 4 * density),
                            Offset(x + width - 6 * density, y + h - 4 * density),
                            2 * density,
                        )
                    }
                    if (width > 32 * density)
                        label(
                            pitchLabel(n.pitch),
                            x + 5 * density,
                            y + h * .7f,
                            Color(0xFF071F28),
                            10f,
                        )
                }
            }
        }
    }
}

@Composable
private fun Tool(
    glyph: String,
    label: String,
    enabled: Boolean = true,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier =
            Modifier.size(48.dp).semantics {
                contentDescription = label
                this.selected = selected
            },
    ) {
        Text(
            glyph,
            style = MaterialTheme.typography.headlineSmall,
            color =
                if (!enabled) MaterialTheme.colorScheme.onSurface.copy(alpha = .38f)
                else if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface,
        )
    }
}

private data class EditorMenuAction(val label: String, val enabled: Boolean, val run: () -> Unit)

// Decorative symbols only; the original action label remains visible and accessible.
private fun editorActionGlyph(label: String): String = when (label) {
    "Añadir nota" -> "＋"
    "Mover aquí" -> "↔"
    "Borrar" -> "×"
    "Siguiente nota" -> "⇥"
    "Paso −" -> "←"
    "Paso +" -> "→"
    "Nota −" -> "↓"
    "Nota +" -> "↑"
    "Octava −" -> "⇊"
    "Octava +" -> "⇈"
    "Duración −" -> "↤"
    "Duración +" -> "↦"
    "Vel −" -> "−"
    "Vel +" -> "＋"
    "Cuantizar" -> "▦"
    "Compás −" -> "−"
    "Compás +" -> "＋"
    "Zoom −" -> "⊖"
    "Zoom +" -> "⊕"
    "Guardar" -> "↓"
    "Recuperar" -> "↑"
    else -> "·"
}

@Composable
private fun Action(text: String, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Text(
            editorActionGlyph(text),
            modifier = Modifier.clearAndSetSemantics { }.width(20.dp),
            style = MaterialTheme.typography.titleMedium,
            color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = .38f),
        )
        Spacer(Modifier.width(4.dp))
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
    }
}
