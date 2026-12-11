package org.mwave.seqtik.probe.router

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.mwave.seqtik.editor.EditorDraft
import org.mwave.seqtik.multihead.HeadSettings
import org.mwave.seqtik.multihead.Multihead
import org.mwave.seqtik.tik.Direction
import org.mwave.seqtik.tik.Rational

/** Session-only configuration. Never restore ephemeral destination IDs after process death. */
class HeadConfiguration {
    var heads by mutableStateOf(List(4) { i -> HeadSettings(('A' + i).toString(), "", enabled = i == 0) })
        private set
    var selected by mutableStateOf(0)
        private set

    fun select(index: Int) { require(index in heads.indices); selected = index }
    fun change(value: HeadSettings) {
        require(value.id == heads[selected].id)
        heads = heads.mapIndexed { i, h -> if (i == selected) value else h }
    }
    fun clearRoutes() { heads = heads.map { it.copy(route = "", channel = 1) } }
    fun active(): List<HeadSettings> {
        val eligible = heads.filter { it.enabled && !it.mute }
        return if (eligible.any { it.solo }) eligible.filter { it.solo } else eligible
    }
}

private val headColors = listOf(Color(0xFF2CE5CC), Color(0xFF60A5FA), Color(0xFFFB923C), Color(0xFFC084FC))
private val rateLabels = listOf("1/4", "1/2", "2/3", "1", "3/2", "2", "4")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProjectPanel(
    state: RouterState,
    draft: EditorDraft,
    draftBusy: Boolean,
    configuration: HeadConfiguration,
    onApply: (EditorDraft, List<HeadSettings>) -> Unit,
) {
    val index = configuration.selected
    val head = configuration.heads[index]
    val editable = state.transport == "STOPPED" && !state.projectBusy && !state.projectReady && state.routeConfirmation == null
    val active = configuration.active()
    val eligibleRows = state.rows.filter { it.txPort != null && it.view?.connected == true }
    val selectedRoute = eligibleRows.find { it.id == head.route && it.channel == head.channel }
    fun ready(h: HeadSettings): Boolean {
        val row = eligibleRows.find { it.id == h.route && it.channel == h.channel } ?: return false
        val v = row.view ?: return false
        return h.channel in v.armed && v.queued == 0 && !v.inFlight && v.pendingCleanup == 0 && v.possible.isEmpty()
    }
    val canApply = editable && !draftBusy && draft.notes.isNotEmpty() &&
        active.isNotEmpty() && active.all(::ready)
    var routeMenu by remember { mutableStateOf(false) }
    var rateMenu by remember { mutableStateOf(false) }
    var directionMenu by remember { mutableStateOf(false) }
    var help by remember { mutableStateOf(false) }
    fun selectHead(i: Int) {
        routeMenu = false; rateMenu = false; directionMenu = false
        configuration.select(i)
    }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("MULTIHEAD · ${active.size}/4", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = { help = true }) { Text("ⓘ") }
            }
            Text("Borrador: ${draft.bars} compás(es) · ${draft.notes.size} notas")
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val columns = if (maxWidth >= 520.dp) 4 else 2
                val tileWidth = (maxWidth - 6.dp * (columns - 1)) / columns
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp), maxItemsInEachRow = columns) {
                    configuration.heads.forEachIndexed { i, h ->
                        val destination = eligibleRows.find { it.id == h.route && it.channel == h.channel }
                        val activeNow = h in active
                        val selection = i == index
                        val summary = when {
                            !h.enabled -> "Apagado"
                            h.mute -> "Silenciado"
                            !activeNow -> "En espera (solo)"
                            ready(h) -> "Preparado"
                            else -> "Sin preparar"
                        }
                        val statusColor = when {
                            !activeNow -> MaterialTheme.colorScheme.onSurfaceVariant
                            ready(h) -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.secondary
                        }
                        Surface(
                            modifier = Modifier.width(tileWidth).heightIn(min = 80.dp)
                                .testTag("head-${h.id}")
                                .selectable(selected = selection, onClick = { selectHead(i) }, role = Role.Tab)
                                .semantics { stateDescription = summary },
                            shape = MaterialTheme.shapes.medium,
                            color = if (selection) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(if (selection) 2.dp else 1.dp, headColors[i]),
                        ) {
                            Column(Modifier.padding(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(h.id, color = headColors[i], style = MaterialTheme.typography.titleMedium)
                                    Spacer(Modifier.weight(1f))
                                    Text(if (activeNow) "●" else "○", color = statusColor, modifier = Modifier.clearAndSetSemantics { })
                                }
                                Text(destination?.routeLabel ?: "Sin destino", maxLines = 1,
                                    overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
                                Text("${rateLabels[Multihead.alphaRates.indexOf(h.rate)]}×  ${directionSymbol(h.direction)}",
                                    style = MaterialTheme.typography.bodyMedium)
                                Text(summary, color = statusColor, style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.testTag("head-state-${h.id}"))
                            }
                        }
                    }
                }
            }
            Text("Cabezal ${head.id}", color = headColors[index], style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(head.enabled, { configuration.change(head.copy(enabled = !head.enabled)) },
                    { Text("Activo") }, enabled = editable, modifier = Modifier.testTag("head-enabled"))
                FilterChip(head.mute, { configuration.change(head.copy(mute = !head.mute)) },
                    { Text("Silenciar") }, enabled = editable)
                FilterChip(head.solo, { configuration.change(head.copy(solo = !head.solo)) },
                    { Text("Solo") }, enabled = editable)
            }
            Box {
                OutlinedButton(
                    onClick = { routeMenu = true },
                    enabled = editable && eligibleRows.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().testTag("select-project-route"),
                ) { Text(selectedRoute?.routeLabel ?: "Seleccionar ruta", maxLines = 2) }
                DropdownMenu(expanded = routeMenu, onDismissRequest = { routeMenu = false }) {
                    eligibleRows.forEach { row ->
                        DropdownMenuItem(
                            text = { Text(row.routeLabel) },
                            modifier = Modifier.testTag("project-route-option-${row.id}"),
                            onClick = {
                                routeMenu = false
                                if (editable) configuration.change(head.copy(route = row.id, channel = row.channel))
                            },
                        )
                    }
                }
            }
            Text(
                if (selectedRoute == null) "Sin ruta asignada o destino cambiado"
                else if (ready(head)) "Ruta preparada · canal ${head.channel}"
                else "Ruta no preparada: revisa Rearmar y limpieza",
                style = MaterialTheme.typography.bodySmall,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box {
                    OutlinedButton(onClick = { rateMenu = true }, enabled = editable, modifier = Modifier.testTag("head-rate")) {
                        Text("Vel. ${rateLabels[Multihead.alphaRates.indexOf(head.rate)]}×")
                    }
                    DropdownMenu(expanded = rateMenu, onDismissRequest = { rateMenu = false }) {
                        Multihead.alphaRates.forEachIndexed { i, rate ->
                            DropdownMenuItem(text = { Text("${rateLabels[i]}×") }, modifier = Modifier.testTag("rate-${rateLabels[i]}"), onClick = {
                                rateMenu = false
                                if (editable) configuration.change(head.copy(rate = rate))
                            })
                        }
                    }
                }
                Box {
                    OutlinedButton(onClick = { directionMenu = true }, enabled = editable) { Text("${directionSymbol(head.direction)} ${directionLabel(head.direction)}") }
                    DropdownMenu(expanded = directionMenu, onDismissRequest = { directionMenu = false }) {
                        Direction.entries.forEach { direction ->
                            DropdownMenuItem(text = { Text("${directionSymbol(direction)} ${directionLabel(direction)}") }, onClick = {
                                directionMenu = false
                                if (editable) configuration.change(head.copy(direction = direction))
                            })
                        }
                    }
                }
            }
            val phase = head.phase.floorLong().toInt()
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val columns = if (maxWidth >= 420.dp) 2 else 1
                val controlWidth = (maxWidth - 8.dp * (columns - 1)) / columns
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp), maxItemsInEachRow = columns) {
                    Box(Modifier.width(controlWidth)) {
                        StepControl("Fase (ticks)", phase, 0, (draft.bars * 3840 - 240).coerceAtLeast(0), 240, editable) {
                            configuration.change(head.copy(phase = Rational.of(it.toLong())))
                        }
                    }
                    Box(Modifier.width(controlWidth)) {
                        StepControl("Transposición", head.transpose, -127, 127, 1, editable) {
                            configuration.change(head.copy(transpose = it))
                        }
                    }
                    Box(Modifier.width(controlWidth)) {
                        StepControl("Duración %", head.gatePercent, 1, 100, 10, editable) {
                            configuration.change(head.copy(gatePercent = it))
                        }
                    }
                    Box(Modifier.width(controlWidth)) {
                        StepControl("Intensidad %", head.levelPercent, 1, 100, 10, editable) {
                            configuration.change(head.copy(levelPercent = it))
                        }
                    }
                }
            }
            Button(
                onClick = { if (canApply) onApply(draft.copy(notes = draft.notes.toList()), active.toList()) },
                enabled = canApply,
                modifier = Modifier.fillMaxWidth().testTag("apply-musical-project"),
            ) { Text(if (state.projectBusy) "Preparando…" else "Aplicar proyecto") }
            Text(state.projectStatus, style = MaterialTheme.typography.bodySmall)
            if (!editable) Text("Stop para editar o volver a aplicar.", style = MaterialTheme.typography.bodySmall)
            else if (!canApply) Text("Necesitas notas y una ruta armada por cada cabezal activo.", style = MaterialTheme.typography.bodySmall)
        }
    }
    if (help) AlertDialog(
        onDismissRequest = { help = false },
        title = { Text("Cuatro cabezales") },
        text = { Text("Selecciona A–D y activa un cabezal. Elige una salida MIDI preparada. Silenciar excluye un cabezal; Solo prioriza los activos marcados. Velocidad ½× va a la mitad, 2× al doble. Fase desplaza el inicio en el ciclo; transposición cambia la altura; duración e intensidad ajustan las notas. Aplicar carga sin reproducir; Play es separado. Stop o Pause invalidan la carga provisional. Los destinos no se guardan tras cerrar el proceso.") },
        confirmButton = { TextButton(onClick = { help = false }) { Text("Entendido") } },
    )
}

@Composable
private fun StepControl(label: String, value: Int, min: Int, max: Int, step: Int, enabled: Boolean, change: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(value.toString(), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        OutlinedButton(
            onClick = { change((value - step).coerceIn(min, max)) },
            enabled = enabled && value > min,
            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).semantics { contentDescription = "Reducir $label" },
            contentPadding = PaddingValues(horizontal = 12.dp),
        ) { Text("−") }
        Spacer(Modifier.width(4.dp))
        OutlinedButton(
            onClick = { change((value + step).coerceIn(min, max)) },
            enabled = enabled && value < max,
            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).semantics { contentDescription = "Aumentar $label" },
            contentPadding = PaddingValues(horizontal = 12.dp),
        ) { Text("+") }
        }
    }
}

private fun directionSymbol(direction: Direction): String = when (direction) {
    Direction.FWD -> "→"
    Direction.REV -> "←"
    Direction.PING -> "↔"
}

private fun directionLabel(direction: Direction): String = when (direction) {
    Direction.FWD -> "Normal"
    Direction.REV -> "Inversa"
    Direction.PING -> "Ida/vuelta"
}
