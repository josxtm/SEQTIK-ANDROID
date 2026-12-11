package org.mwave.seqtik.probe.router

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.mwave.seqtik.capture.CaptureEnd

@Composable
internal fun RouterCapturePanel(state: RouterCaptureState, controller: RouterController) {
    var source by remember { mutableStateOf<RouterCaptureSource?>(null) }
    var chooseSource by remember { mutableStateOf(false) }
    var chooseBars by remember { mutableStateOf(false) }
    var bars by remember { mutableIntStateOf(1) }
    var openReview by remember { mutableStateOf<Long?>(null) }
    val selected = source?.takeIf { it in state.sources }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Captura MIDI", style = MaterialTheme.typography.titleMedium)
            val recording = state.recording
            val review = state.review
            val draft = state.draft
            when {
                recording != null -> {
                    Text("Grabando · ${recording.bars} compás(es) · $CAPTURE_BPM BPM")
                    Text(recording.source.label)
                    Button(onClick = { controller.stopCapture(recording.id) }) { Text("Detener captura") }
                }
                review != null -> {
                    Text("Toma terminada · ${captureEndLabel(review.result.endReason)}")
                    OutlinedButton(onClick = { openReview = review.id }) { Text("Revisar toma") }
                }
                draft != null -> {
                    Text("Borrador de captura preparado · ${draft.draft.notes.size} notas")
                    Text("Disponible en el router para una entrega posterior al piano roll.")
                    TextButton(onClick = { controller.discardCapturedDraft(draft.id) }) { Text("Descartar borrador de captura") }
                }
                else -> {
                    if (state.sources.isEmpty()) {
                        Text("Conecta el MiniLab 3 por USB y selecciona su RX y canal en el router.")
                    }
                    Box {
                        OutlinedButton(
                            onClick = { chooseSource = true },
                            enabled = state.sources.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(selected?.label ?: "Seleccionar entrada de captura") }
                        DropdownMenu(expanded = chooseSource, onDismissRequest = { chooseSource = false }) {
                            state.sources.forEach { input ->
                                DropdownMenuItem(text = { Text(input.label) }, onClick = {
                                    chooseSource = false
                                    source = input
                                })
                            }
                        }
                    }
                    Box {
                        OutlinedButton(onClick = { chooseBars = true }, enabled = selected != null) {
                            Text("$bars compás(es) · $CAPTURE_BPM BPM")
                        }
                        DropdownMenu(expanded = chooseBars, onDismissRequest = { chooseBars = false }) {
                            (1..8).forEach { length ->
                                DropdownMenuItem(text = { Text("$length compás(es)") }, onClick = {
                                    chooseBars = false
                                    bars = length
                                })
                            }
                        }
                    }
                    if (selected?.requiresTimestamp == true) {
                        Text(
                            "ⓘ Esta toma requiere marcas de tiempo. Para admitir eventos sin marca, usa Recuperar RX.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Button(
                        onClick = { selected?.let { controller.armCapture(it, bars) } },
                        enabled = selected != null && state.canArm,
                    ) { Text("Armar captura") }
                }
            }
        }
    }

    state.review?.takeIf { it.id == openReview }?.let { review ->
        key(review.id) {
            var includeSynthesized by remember { mutableStateOf(false) }
            val notes = remember(review) { review.result.notes }
            val observed = notes.count { it.synthesizedBy == null }
            AlertDialog(
                onDismissRequest = { openReview = null },
                title = { Text("Revisar toma MIDI") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(review.source.label)
                        Text("$observed Off observados · ${notes.size - observed} cierres sintetizados")
                        if (review.result.discardedIncomplete > 0) {
                            Text("Notas incompletas descartadas · ${review.result.discardedIncomplete}")
                        }
                        if (notes.isNotEmpty()) {
                            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 160.dp)) {
                                items(notes, key = { it.note.id }) { captured ->
                                    val note = captured.note
                                    val end = captured.synthesizedBy?.let(::captureEndLabel) ?: "Off observado"
                                    Text("Nota ${note.pitch} · ticks ${note.startTick}–${note.endTick} · v${note.velocity} · $end")
                                }
                            }
                        }
                        if (observed != notes.size) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = includeSynthesized,
                                    onCheckedChange = { includeSynthesized = it },
                                    modifier = Modifier.semantics { contentDescription = "Incluir cierres sintetizados" },
                                )
                                Text("Incluir cierres sintetizados")
                            }
                        }
                        TextButton(onClick = {
                            openReview = null
                            controller.discardCaptureReview(review.id)
                        }) { Text("Descartar toma") }
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = observed > 0 || (includeSynthesized && notes.isNotEmpty()),
                        onClick = {
                            openReview = null
                            controller.acceptCapture(review.id, includeSynthesized)
                        },
                    ) { Text("Preparar borrador") }
                },
                dismissButton = { TextButton(onClick = { openReview = null }) { Text("Volver") } },
            )
        }
    }
}

private fun captureEndLabel(end: CaptureEnd): String = when (end) {
    CaptureEnd.STOP -> "Stop"
    CaptureEnd.PANIC -> "PANIC"
    CaptureEnd.DISCONNECT -> "RX interrumpido"
    CaptureEnd.TIMEOUT -> "Fin de frase"
    CaptureEnd.OVERFLOW -> "Límite de notas"
}
