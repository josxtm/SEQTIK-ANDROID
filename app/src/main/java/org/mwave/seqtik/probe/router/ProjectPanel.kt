package org.mwave.seqtik.probe.router

import androidx.compose.foundation.layout.*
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

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("MULTIHEAD · ${active.size}/4", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = { help = true }) { Text("ⓘ") }
            }
            Text("Borrador: ${draft.bars} compás(es) · ${draft.notes.size} notas")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                configuration.heads.forEachIndexed { i, h ->
                    FilterChip(
                        selected = i == index,
                        onClick = { configuration.select(i) },
                        label = { Text(h.id + if (h.enabled && !h.mute) " ●" else " ○", color = headColors[i]) },
                        modifier = Modifier.weight(1f).testTag("head-${h.id}"),
                    )
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(head.enabled, { configuration.change(head.copy(enabled = !head.enabled)) },
                    { Text("ON") }, enabled = editable, modifier = Modifier.testTag("head-enabled"))
                FilterChip(head.mute, { configuration.change(head.copy(mute = !head.mute)) },
                    { Text("MUTE") }, enabled = editable)
                FilterChip(head.solo, { configuration.change(head.copy(solo = !head.solo)) },
                    { Text("SOLO") }, enabled = editable)
            }
            Box {
                OutlinedButton(
                    onClick = { routeMenu = true },
                    enabled = editable && eligibleRows.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().testTag("select-project-route"),
                ) { Text(selectedRoute?.let { "${it.label} · ch${it.channel}" } ?: "Seleccionar ruta", maxLines = 2) }
                DropdownMenu(expanded = routeMenu, onDismissRequest = { routeMenu = false }) {
                    eligibleRows.forEach { row ->
                        DropdownMenuItem(
                            text = { Text("${row.label} · ch${row.channel}") },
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
                    OutlinedButton(onClick = { rateMenu = true }, enabled = editable) {
                        Text("Rate ${rateLabels[Multihead.alphaRates.indexOf(head.rate)]}")
                    }
                    DropdownMenu(expanded = rateMenu, onDismissRequest = { rateMenu = false }) {
                        Multihead.alphaRates.forEachIndexed { i, rate ->
                            DropdownMenuItem(text = { Text("Rate ${rateLabels[i]}") }, onClick = {
                                rateMenu = false
                                if (editable) configuration.change(head.copy(rate = rate))
                            })
                        }
                    }
                }
                Box {
                    OutlinedButton(onClick = { directionMenu = true }, enabled = editable) { Text(head.direction.name) }
                    DropdownMenu(expanded = directionMenu, onDismissRequest = { directionMenu = false }) {
                        Direction.entries.forEach { direction ->
                            DropdownMenuItem(text = { Text(direction.name) }, onClick = {
                                directionMenu = false
                                if (editable) configuration.change(head.copy(direction = direction))
                            })
                        }
                    }
                }
            }
            val phase = head.phase.floorLong().toInt()
            StepControl("Fase (ticks)", phase, 0, (draft.bars * 3840 - 240).coerceAtLeast(0), 240, editable) {
                configuration.change(head.copy(phase = Rational.of(it.toLong())))
            }
            StepControl("Transposición", head.transpose, -127, 127, 1, editable) {
                configuration.change(head.copy(transpose = it))
            }
            StepControl("Gate %", head.gatePercent, 1, 100, 10, editable) {
                configuration.change(head.copy(gatePercent = it))
            }
            StepControl("Nivel %", head.levelPercent, 1, 100, 10, editable) {
                configuration.change(head.copy(levelPercent = it))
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
        text = { Text("Selecciona A–D, activa ON y elige una ruta TX armada. El canal se configura en la ficha de la ruta. MUTE excluye el cabezal; SOLO prioriza los activos marcados. Ajusta dirección, velocidad racional, fase, transposición, gate y nivel. Aplicar carga sin reproducir; Play es separado. Stop o Pause invalidan la carga provisional. Los destinos no se guardan tras cerrar el proceso.") },
        confirmButton = { TextButton(onClick = { help = false }) { Text("Entendido") } },
    )
}

@Composable
private fun StepControl(label: String, value: Int, min: Int, max: Int, step: Int, enabled: Boolean, change: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("$label: $value", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        OutlinedButton(
            onClick = { change((value - step).coerceIn(min, max)) },
            enabled = enabled && value > min,
            modifier = Modifier.widthIn(min = 48.dp).semantics { contentDescription = "Reducir $label" },
            contentPadding = PaddingValues(horizontal = 12.dp),
        ) { Text("−") }
        Spacer(Modifier.width(4.dp))
        OutlinedButton(
            onClick = { change((value + step).coerceIn(min, max)) },
            enabled = enabled && value < max,
            modifier = Modifier.widthIn(min = 48.dp).semantics { contentDescription = "Aumentar $label" },
            contentPadding = PaddingValues(horizontal = 12.dp),
        ) { Text("+") }
    }
}
