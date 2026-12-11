package org.mwave.seqtik.probe.router

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.mwave.seqtik.editor.EditorDraft
import org.mwave.seqtik.router.RouteRole

@Composable
fun RouterScreen(
    state: RouterState,
    controller: RouterController,
    draft: EditorDraft,
    draftBusy: Boolean,
    configuration: HeadConfiguration,
    onScan: () -> Unit,
) {
    var help by remember { mutableStateOf(false) }
    state.routeConfirmation?.let { proposal ->
        AlertDialog(
            onDismissRequest = { controller.cancelRoute(proposal.id) },
            title = { Text("Confirmar SMART ROUTE") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    proposal.summary.forEach { Text(it) }
                    proposal.warnings.forEach { Text(it, color = MaterialTheme.colorScheme.error) }
                    Text("Confirmar solo prepara el proyecto. Play sigue siendo independiente.")
                }
            },
            confirmButton = { TextButton(onClick = { controller.confirmRoute(proposal.id) }) { Text("Confirmar rutas") } },
            dismissButton = { TextButton(onClick = { controller.cancelRoute(proposal.id) }) { Text("Cancelar") } },
        )
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "Conexiones MIDI",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { help = true }) { Text("Ayuda ⓘ") }
        }
        Text(state.status, style = MaterialTheme.typography.bodySmall)
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 8.dp),
        ) {
            item {
                Card {
                    Column(Modifier.padding(12.dp)) {
                        Text(
                            "Reproducción",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            if (state.projectMode) state.projectStatus
                            else "Diagnóstico C4 · 120 BPM · TX conectados al pulsar Play.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                            if (state.projectMode) "Stop/Pause liberan TIK y requieren aplicar de nuevo."
                            else "Pause/Stop liberan solo TIK. Play no rearma tras PANIC o pérdida.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        if (state.projectMode) {
                            TextButton(
                                onClick = controller::useDiagnostic,
                                enabled = state.transport == "STOPPED" && !state.projectBusy,
                            ) { Text("Usar diagnóstico C4") }
                        }
                    }
                }
            }
            item {
                ProjectPanel(state, draft, draftBusy, configuration, controller::applyProject)
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = controller::refresh) { Text("Actualizar USB") }
                    OutlinedButton(onClick = onScan, enabled = !state.scanning) {
                        Text(if (state.scanning) "Buscando…" else "Buscar BLE")
                    }
                }
            }
            items(state.devices, key = { "device:${it.key}" }) { device ->
                OutlinedButton(
                    onClick = { controller.open(device.key) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Añadir ${device.label}")
                }
            }
            if (state.devices.isEmpty())
                item {
                    Text(
                        "Sin dispositivos MIDI. Conecta USB host o busca BLE-MIDI. Puedes revisar los controles sin hardware."
                    )
                }
            items(state.rows, key = { it.id }) { row ->
                Card {
                    Column(
                        Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(row.routeLabel, style = MaterialTheme.typography.titleMedium)
                        RouteDiagram(row)
                        var profileMenu by remember { mutableStateOf(false) }
                        Box {
                            OutlinedButton(
                                onClick = { profileMenu = true },
                                enabled = row.txPort != null && state.transport == "STOPPED" && !state.projectBusy && state.routeConfirmation == null,
                            ) { Text("Perfil: ${roleLabel(row.role)}") }
                            DropdownMenu(expanded = profileMenu, onDismissRequest = { profileMenu = false }) {
                                RouteRole.entries.forEach { role ->
                                    DropdownMenuItem(text = { Text(roleLabel(role)) }, onClick = {
                                        profileMenu = false
                                        controller.setRole(row.id, role)
                                    })
                                }
                            }
                        }
                        FilterChip(
                            selected = row.mono,
                            onClick = { controller.setMono(row.id, !row.mono) },
                            label = { Text(if (row.mono) "MONO · última nota" else "POLY · cambiar a MONO") },
                            enabled = row.txPort != null && state.transport == "STOPPED" && !state.projectBusy,
                        )
                        if (row.mono) Text(
                            "MONO del proyecto · reataque sin legato. No detecta el firmware.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                            row.view?.let {
                                "${it.reason} · armado ${it.armed.sorted()} · cola ${it.queued}/256 · envío ${it.inFlight} · limpieza ${it.pendingCleanup}"
                            } ?: "Elige un puerto TX para envío o RX para monitor"
                        )
                        var txMenu by remember { mutableStateOf(false) }
                        Box {
                            OutlinedButton(
                                onClick = { txMenu = true },
                                enabled = row.txPort == null && row.tx.isNotEmpty(),
                            ) {
                                Text(row.txPort?.let { "TX ${it+1}" } ?: "Seleccionar TX")
                            }
                            DropdownMenu(expanded = txMenu, onDismissRequest = { txMenu = false }) {
                                row.tx.forEach { p ->
                                    DropdownMenuItem(
                                        text = { Text(p.label) },
                                        onClick = {
                                            txMenu = false
                                            controller.bind(row.id, p.number)
                                        },
                                    )
                                }
                            }
                        }
                        var channelMenu by remember { mutableStateOf(false) }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box {
                                OutlinedButton(onClick = { channelMenu = true }) {
                                    Text("Canal ${row.channel}")
                                }
                                DropdownMenu(
                                    expanded = channelMenu,
                                    onDismissRequest = { channelMenu = false },
                                ) {
                                    (1..16).forEach { c ->
                                        DropdownMenuItem(
                                            text = { Text("Canal $c") },
                                            onClick = {
                                                channelMenu = false
                                                controller.channel(row.id, c)
                                            },
                                        )
                                    }
                                }
                            }
                            Button(
                                onClick = { controller.rearm(row.id) },
                                enabled = row.txPort != null,
                            ) {
                                Text("Rearmar")
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { controller.noteOn(row.id) },
                                enabled = row.view?.armed?.contains(row.channel) == true,
                            ) {
                                Text("C4 On")
                            }
                            OutlinedButton(
                                onClick = { controller.noteOff(row.id) },
                                enabled = row.txPort != null,
                            ) {
                                Text("C4 Off")
                            }
                        }
                        Button(
                            onClick = { controller.panic(row.id) },
                            colors =
                                ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error
                                ),
                        ) {
                            Text("PANIC ${row.id} · canal ${row.channel}")
                        }
                        var rxMenu by remember { mutableStateOf(false) }
                        Box {
                            OutlinedButton(
                                onClick = { rxMenu = true },
                                enabled = row.rxPort == null && row.rx.isNotEmpty(),
                            ) {
                                Text(
                                    row.rxPort?.let { "RX ${it+1} · ${row.input}" }
                                        ?: "Seleccionar RX"
                                )
                            }
                            DropdownMenu(expanded = rxMenu, onDismissRequest = { rxMenu = false }) {
                                row.rx.forEach { p ->
                                    DropdownMenuItem(
                                        text = { Text(p.label) },
                                        onClick = {
                                            rxMenu = false
                                            controller.monitor(row.id, p.number)
                                        },
                                    )
                                }
                            }
                        }
                        if (row.rxPort != null)
                            OutlinedButton(onClick = { controller.recoverRx(row.id) }) {
                                Text("Recuperar RX · ${row.input}")
                            }
                        TextButton(onClick = { controller.disconnect(row.id) }) {
                            Text("Cerrar ${row.id}")
                        }
                    }
                }
            }
            item {
                Text(
                    "Monitor · retorno Android no acredita sonido ni silencio físico",
                    style = MaterialTheme.typography.titleSmall,
                )
            }
            items(state.events.takeLast(30)) {
                Text(it, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    if (help)
        AlertDialog(
            onDismissRequest = { help = false },
            title = { Text("Ayuda conexiones MIDI") },
            text = {
                Text(
                    "1. Añade USB/BLE y selecciona TX. El destino abre desarmado.\n2. Elige canal y pulsa Rearmar. C4 On/Off son independientes de TIK.\n3. En modo diagnóstico, Play activa C4. En modo proyecto, aplica primero el borrador y los cabezales; Play es explícito. Stop/Pause del proyecto requieren reaplicar.\n4. PANIC local afecta al canal del puerto; GLOBAL a todos. Rearmar solo admite ataques nuevos.\n5. RX observa notas sin eco. Overflow/SysEx excesivo invalida el parser; Recuperar RX abre una sesión nueva.\n6. Un envío bloqueado queda en cuarentena; no se cancela ni sustituye. Comprueba el instrumento. Al salir se detiene el transporte y se liberan recursos cuando Android retorna. No hay sincronía externa ni pruebas físicas acreditadas."
                )
            },
            confirmButton = { TextButton(onClick = { help = false }) { Text("Entendido") } },
        )
}


/** Read-only view of the current session, not a cable or physical sound verification. */
@Composable
internal fun RouteDiagram(row: RouterRow) {
    val view = row.view
    val txPrepared = row.txPort != null && view != null && view.connected &&
        row.channel in view.armed && view.queued == 0 && !view.inFlight &&
        view.pendingCleanup == 0 && view.possible.isEmpty()
    val txColor = when {
        row.txPort == null -> MaterialTheme.colorScheme.onSurfaceVariant
        txPrepared -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.secondary
    }
    val rxColor = if (row.rxPort == null) MaterialTheme.colorScheme.onSurfaceVariant
        else MaterialTheme.colorScheme.secondary
    val txLabel = row.txPort?.let { "TX ${it + 1} · ${if (txPrepared) "Preparado" else "Sin preparar"}" }
        ?: "TX sin asignar"
    // The presence of rxPort is an assignment, not a guarantee of valid input or activity.
    val rxLabel = row.rxPort?.let { "RX ${it + 1} · Asignado" } ?: "RX sin asignar"
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("route-diagram-${row.id}"),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(Modifier.padding(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                RouteEndpoint("SEQTIK", Modifier.weight(1f))
                Column(Modifier.weight(1.7f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("→", color = txColor, style = MaterialTheme.typography.titleMedium)
                    Text(txLabel, color = txColor, textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.testTag("route-tx-${row.id}"))
                    Text("←", color = rxColor, style = MaterialTheme.typography.titleMedium)
                    Text(rxLabel, color = rxColor, textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.testTag("route-rx-${row.id}"))
                }
                RouteEndpoint(row.id, Modifier.weight(1f))
            }
            Text("Ruta lógica · estado de sesión", style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun RouteEndpoint(label: String, modifier: Modifier) {
    Surface(modifier = modifier, shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface) {
        Text(label, Modifier.padding(4.dp), textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelMedium)
    }
}

private fun roleLabel(role: RouteRole): String = when (role) {
    RouteRole.UNKNOWN -> "Sin verificar"
    RouteRole.FM1_UNVERIFIED -> "FM-1 (declarado)"
    RouteRole.TD3_MONO -> "TD-3 monofónico"
    RouteRole.GENERIC_NOTES -> "Instrumento MIDI"
    RouteRole.MIXER_CONTROL_ONLY -> "Solo control de mezcla"
}
