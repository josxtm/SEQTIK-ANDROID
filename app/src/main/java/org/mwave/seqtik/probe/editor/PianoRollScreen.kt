package org.mwave.seqtik.probe.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.mwave.seqtik.editor.PhraseEditor

private val pitchNames = listOf("C", "C♯", "D", "D♯", "E", "F", "F♯", "G", "G♯", "A", "A♯", "B")
private fun pitchLabel(pitch: Int) = "${pitchNames[pitch % 12]}${pitch / 12 - 1}"

@Composable
fun PianoRollScreen(
    model: EditorViewModel,
    midiStatus: String,
    onBack: () -> Unit,
    onPanic: () -> Unit,
) {
    var zoom by rememberSaveable { mutableStateOf(36) }
    var help by rememberSaveable { mutableStateOf(false) }
    var scaleOpen by rememberSaveable { mutableStateOf(false) }
    val draft = model.draft
    val selected = model.selected
    val enabled = !model.busy
    val topPitch = ((model.cursorPitch / 12) * 12 + 11).coerceIn(11, 127)
    val bottomPitch = (topPitch - 11).coerceAtLeast(0)
    val steps = draft.bars * 16
    val scroll = rememberScrollState()
    val accent = MaterialTheme.colorScheme.primary

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onBack) { Text("Volver") }
                    Column(Modifier.weight(1f)) {
                        Text("PIANO ROLL", fontWeight = FontWeight.Bold)
                        Text("CREATE · F04", color = accent, style = MaterialTheme.typography.labelSmall)
                    }
                    TextButton(onClick = { help = true }) { Text("ⓘ Ayuda") }
                }
                // History stays visible, independent of the canvas and body scroll.
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Action("Deshacer", enabled && model.canUndo, Modifier.weight(1f)) { model.undo() }
                    Action("Rehacer", enabled && model.canRedo, Modifier.weight(1f)) { model.redo() }
                }
            }
        },
        bottomBar = {
            Surface(tonalElevation = 4.dp) {
                Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Edición sin reproducción", style = MaterialTheme.typography.labelMedium)
                        Text(midiStatus, maxLines = 2, style = MaterialTheme.typography.labelSmall)
                    }
                    Button(
                        onClick = onPanic,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("PANIC") }
                }
            }
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Notas: ${draft.notes.size}", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                Text("${draft.bars} compás(es) · 4/4")
            }
            Controls {
                Action("Compás −", enabled && draft.bars > 1) { model.bars(-1) }
                Action("Compás +", enabled && draft.bars < 8) { model.bars(1) }
                Action("Zoom −", zoom > 24) { zoom = (zoom - 12).coerceAtLeast(24) }
                Action("Zoom +", zoom < 60) { zoom = (zoom + 12).coerceAtMost(60) }
            }
            Controls {
                Action("Octava −", enabled && model.cursorPitch > 0) { model.cursor(model.cursorStep, model.cursorPitch - 12) }
                Action("Octava +", enabled && model.cursorPitch < 127) { model.cursor(model.cursorStep, model.cursorPitch + 12) }
                Text("Paso ${model.cursorStep + 1} · ${pitchLabel(model.cursorPitch)}", fontWeight = FontWeight.Bold)
            }
            Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.medium) {
                Row(Modifier.fillMaxWidth().padding(4.dp)) {
                    Column(Modifier.width(42.dp)) {
                        Spacer(Modifier.height(20.dp))
                        for (pitch in topPitch downTo bottomPitch) {
                            Box(
                                Modifier.fillMaxWidth().height(24.dp).background(
                                    if (pitch == model.cursorPitch) accent.copy(alpha = .30f)
                                    else Color.Transparent
                                ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(pitchLabel(pitch), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    Column(Modifier.weight(1f).horizontalScroll(scroll)) {
                        Row {
                            for (step in 0 until steps) {
                                Box(Modifier.width(zoom.dp).height(20.dp), contentAlignment = Alignment.Center) {
                                    Text(
                                        if (step % 16 == 0) "${step / 16 + 1}.1" else "${step % 16 + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            }
                        }
                        Canvas(
                            Modifier.width((steps * zoom).dp).height(((topPitch - bottomPitch + 1) * 24).dp)
                                .semantics { contentDescription = "Rejilla musical. Usa los controles de paso y altura como alternativa accesible." }
                                .pointerInput(steps, topPitch, bottomPitch, enabled, zoom) {
                                    detectTapGestures { point ->
                                        if (enabled) {
                                            val step = (point.x / (size.width.toFloat() / steps)).toInt().coerceIn(0, steps - 1)
                                            val row = (point.y / (size.height.toFloat() / (topPitch - bottomPitch + 1))).toInt()
                                            model.tap(step, (topPitch - row).coerceIn(bottomPitch, topPitch))
                                        }
                                    }
                                },
                        ) {
                            val cell = size.width / steps
                            val row = size.height / (topPitch - bottomPitch + 1)
                            for (p in topPitch downTo bottomPitch) {
                                val y = (topPitch - p) * row
                                drawRect(
                                    if (p % 12 in listOf(1, 3, 6, 8, 10)) Color(0xFF132126) else Color(0xFF203238),
                                    Offset(0f, y), Size(size.width, row),
                                )
                                drawLine(Color(0xFF43565B), Offset(0f, y), Offset(size.width, y), 1f)
                            }
                            for (i in 0..steps) {
                                val x = i * cell
                                drawLine(
                                    if (i % 16 == 0) Color(0xFF86BDB6) else Color(0xFF43565B),
                                    Offset(x, 0f), Offset(x, size.height), if (i % 4 == 0) 2f else 1f,
                                )
                            }
                            val cursorY = (topPitch - model.cursorPitch) * row
                            drawRect(accent.copy(alpha = .26f), Offset(model.cursorStep * cell, cursorY), Size(cell, row))
                            draft.notes.filter { it.pitch in bottomPitch..topPitch }.forEach { n ->
                                val x = n.startTick.toFloat() / PhraseEditor.STEP * cell
                                val width = ((n.endTick - n.startTick).toFloat() / PhraseEditor.STEP * cell).coerceAtLeast(1f)
                                val y = (topPitch - n.pitch) * row + 2f
                                val height = (row - 4f).coerceAtLeast(1f)
                                drawRect(accent.copy(alpha = .35f + .65f * n.velocity / 127f), Offset(x, y), Size(width, height))
                                if (n.id == model.selectedId) drawRect(Color.White, Offset(x, y), Size(width, height), style = Stroke(2f))
                            }
                        }
                    }
                }
            }
            Controls {
                Action("Paso −", enabled && model.cursorStep > 0) { model.cursor(model.cursorStep - 1, model.cursorPitch) }
                Action("Paso +", enabled && model.cursorStep < steps - 1) { model.cursor(model.cursorStep + 1, model.cursorPitch) }
                Action("Nota −", enabled && model.cursorPitch > 0) { model.cursor(model.cursorStep, model.cursorPitch - 1) }
                Action("Nota +", enabled && model.cursorPitch < 127) { model.cursor(model.cursorStep, model.cursorPitch + 1) }
            }
            Controls {
                Action("Añadir nota", enabled) { model.add() }
                Action("Mover aquí", enabled && selected != null) { model.move() }
                Action("Borrar", enabled && selected != null) { model.delete() }
                Action("Siguiente nota", enabled && draft.notes.isNotEmpty()) { model.selectNext() }
            }
            Text(
                selected?.let { "${pitchLabel(it.pitch)} · ${it.endTick - it.startTick} ticks · Vel ${it.velocity}" }
                    ?: "Sin nota seleccionada",
                style = MaterialTheme.typography.bodyMedium,
            )
            Controls {
                Action("Duración −", enabled && selected != null) { model.resize(-1) }
                Action("Duración +", enabled && selected != null) { model.resize(1) }
                Action("Vel −", enabled && selected != null) { model.velocity(-8) }
                Action("Vel +", enabled && selected != null) { model.velocity(8) }
            }
            Controls {
                Action("Cuantizar", enabled && draft.notes.isNotEmpty()) { model.quantize() }
                Action("SMART SCALE", enabled && draft.notes.isNotEmpty()) { scaleOpen = true }
            }
            Controls {
                Action("Guardar", enabled) { model.save() }
                Action("Recuperar", enabled) { model.load() }
                if (model.busy) CircularProgressIndicator(Modifier.size(24.dp))
            }
            Text(model.status, style = MaterialTheme.typography.labelMedium, color = accent)
        }
    }
    if (scaleOpen && !model.busy) {
        ScaleDialog(draft, model.selectedId, { scaleOpen = false }, model::applyScale)
    }
    if (help) {
        AlertDialog(
            onDismissRequest = { help = false },
            title = { Text("Ayuda Piano roll") },
            text = { Text("Toca una celda para situar el cursor o seleccionar una nota. Añadir crea una nota de un paso; Mover aquí cambia la posición de la seleccionada. Usa los controles de duración e intensidad, zoom y desplazamiento. SMART SCALE permite previsualizar y aplicar una escala con Deshacer. Guardar sustituye el borrador local; Recuperar lo valida antes de cargarlo. Este editor todavía no envía MIDI.") },
            confirmButton = { TextButton(onClick = { help = false }) { Text("Entendido") } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Controls(content: @Composable FlowRowScope.() -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        content = content,
    )
}

@Composable
private fun Action(text: String, enabled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, enabled = enabled, modifier = modifier.heightIn(min = 48.dp)) {
        Text(text, maxLines = 1)
    }
}
