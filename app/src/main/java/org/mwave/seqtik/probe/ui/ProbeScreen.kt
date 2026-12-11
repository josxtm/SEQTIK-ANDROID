package org.mwave.seqtik.probe.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import org.mwave.seqtik.probe.R
import org.mwave.seqtik.probe.midi.AndroidMidiController
import org.mwave.seqtik.probe.midi.ProbeState

private val Turquoise = Color(0xFF2CE5CC)
private val Orange = Color(0xFFFFB45E)

@Composable
fun SeqtikTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme =
            darkColorScheme(
                primary = Turquoise,
                onPrimary = Color(0xFF002D27),
                secondary = Orange,
                background = Color(0xFF091316),
                surface = Color(0xFF111F23),
                surfaceVariant = Color(0xFF203238),
                onBackground = Color(0xFFE7F3F0),
                onSurface = Color(0xFFE7F3F0),
                onSurfaceVariant = Color(0xFFB4C9C6),
            ),
        content = content,
    )
}

@Composable
fun ProbeScreen(
    state: ProbeState,
    midi: AndroidMidiController,
    onScan: () -> Unit,
    onSettings: () -> Unit,
) {
    var help by remember { mutableStateOf<String?>(null) }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Surface(tonalElevation = 4.dp) {
                BoxWithConstraints(
                    Modifier.fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    if (maxWidth >= 600.dp) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PanicWarning(Modifier.weight(1f))
                            ProbePanicButton(state.channel, midi::panic)
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            ProbePanicButton(state.channel, midi::panic, Modifier.fillMaxWidth())
                            PanicWarning(Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        },
    ) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
            val wide = maxWidth >= 760.dp
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Image(
                        painterResource(R.drawable.seqtik_original),
                        contentDescription = "Icono oficial SEQTIK",
                        modifier = Modifier.size(40.dp),
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            "SEQTIK",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp,
                        )
                        Text(
                            "Diagnóstico MIDI",
                            color = Turquoise,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                    TextButton(
                        onClick = {
                            help =
                                "Conecta un instrumento USB o busca BLE-MIDI. Selecciona dispositivo, puerto y canal. C4 envía la nota MIDI 60. El sonido sale del instrumento. Comprueba Note Off y PANIC a volumen bajo. La app cierra la sesión al pasar a segundo plano."
                        }
                    ) {
                        Text("Ayuda ⓘ")
                    }
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Column(Modifier.fillMaxWidth().padding(10.dp)) {
                        Text(
                            if (state.ready) "PUERTO ABIERTO" else "CONEXIÓN",
                            color = if (state.ready) Turquoise else Orange,
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Text(
                            state.status,
                            Modifier.padding(top = 2.dp),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val rx = state.receivePort != null
                            val tx = state.ready
                            Text(
                                "↓ RX ${if (rx) "abierto" else "—"}",
                                color = if (rx) Turquoise else MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelLarge,
                            )
                            Text(
                                "↑ TX ${if (tx) "abierto" else "—"}",
                                color = if (tx) Turquoise else MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                        Text("Canal MIDI · ${state.channel}", style = MaterialTheme.typography.labelLarge)
                    }
                }
                if (wide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(
                            Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            ConnectionPanel(state, midi, onScan, onSettings) { help = it }
                            NotePanel(state, midi) { help = it }
                        }
                        Column(Modifier.weight(1f)) { MonitorPanel(state, midi) { help = it } }
                    }
                } else {
                    ConnectionPanel(state, midi, onScan, onSettings) { help = it }
                    NotePanel(state, midi) { help = it }
                    MonitorPanel(state, midi) { help = it }
                }
                Text(
                    "Diagnóstico MIDI · Android 12+",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
    help?.let { text ->
        AlertDialog(
            onDismissRequest = { help = null },
            title = { Text("Ayuda MIDI Probe") },
            text = { Text(text) },
            confirmButton = { TextButton(onClick = { help = null }) { Text("Volver al probe") } },
        )
    }
}

@Composable
private fun PanicWarning(modifier: Modifier) {
    Text(
        "Puede silenciar otras apps en el mismo canal.",
        modifier,
        style = MaterialTheme.typography.labelSmall,
    )
}

@Composable
private fun ProbePanicButton(channel: Int, onPanic: () -> Unit, modifier: Modifier = Modifier) {
    Button(
        onClick = onPanic,
        modifier = modifier.heightIn(min = 48.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Orange,
            contentColor = Color(0xFF342000),
        ),
    ) {
        Text("PANIC · liberar canal $channel", fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Panel(title: String, onHelp: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface) {
        Column(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = onHelp, modifier = Modifier.semantics { contentDescription = "Ayuda: $title" }) { Text("ⓘ") }
            }
            content()
        }
    }
}

@Composable
private fun ConnectionPanel(
    state: ProbeState,
    midi: AndroidMidiController,
    onScan: () -> Unit,
    onSettings: () -> Unit,
    help: (String) -> Unit,
) {
    Panel(
        "Conectar",
        {
            help(
                "USB usa el servicio MIDI de Android y un cable de datos con función host. BLE busca el servicio MIDI durante 10 segundos y requiere Dispositivos cercanos. Los alias USB/BLE distinguen instancias sin guardar MAC ni seriales. Una entrada del instrumento recibe nuestros mensajes; su salida permite monitorizar bytes recibidos. Los equipos que no anuncian el UUID BLE-MIDI pueden quedar fuera del escaneo."
            )
        },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = midi::refresh,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) {
                Text("↻ USB")
            }
            Button(
                onClick = if (state.scanning) midi::cancelScan else onScan,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) {
                Text(if (state.scanning) "■ Detener BLE" else "⌕ Buscar BLE")
            }
        }
        Choice(
            "Dispositivo",
            state.devices.firstOrNull { it.key == state.selectedKey }?.label?.let(::instrumentLabel)
                ?: "Seleccionar instrumento",
            state.devices.map { it.key to instrumentLabel(it.label) },
            midi::select,
        )
        if (state.devices.isEmpty())
            Text(
                "Conecta un dispositivo USB MIDI o inicia la búsqueda BLE.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        Choice(
            "↑ TX · al instrumento",
            state.ports.firstOrNull { it.number == state.selectedPort }?.label
                ?: "Seleccionar entrada",
            state.ports.map { it.number to it.label },
            midi::selectPort,
        )
        if (state.receivePorts.isNotEmpty()) {
            Choice(
                "↓ RX · desde el instrumento",
                state.receivePorts.firstOrNull { it.number == state.receivePort }?.label
                    ?: "Desactivado",
                listOf<Int?>(null).map { it to "Desactivado" } +
                    state.receivePorts.map { it.number as Int? to it.label },
                midi::monitor,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onSettings) { Text("Permisos") }
            TextButton(onClick = midi::disconnect) { Text("Desconectar") }
        }
    }
}

private fun instrumentLabel(label: String): String =
    when {
        label.startsWith("USB ", ignoreCase = true) -> "⎓ $label"
        label.startsWith("BLE ", ignoreCase = true) -> "◈ $label"
        else -> "♪ $label"
    }

@Composable
private fun <T> Choice(
    label: String,
    selected: String,
    choices: List<Pair<T, String>>,
    onSelect: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box {
            OutlinedButton(
                onClick = { expanded = true },
                enabled = choices.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(selected, Modifier.weight(1f))
                Text("⌄")
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                choices.forEach { (value, text) ->
                    DropdownMenuItem(
                        text = { Text(text) },
                        onClick = {
                            expanded = false
                            onSelect(value)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun NotePanel(state: ProbeState, midi: AndroidMidiController, help: (String) -> Unit) {
    Panel(
        "Probar una nota",
        {
            help(
                "C4 corresponde a MIDI 60, velocity 100. La prueba corta dura 350 ms. Note On mantiene la nota hasta Note Off, con un límite de seguridad de 2 segundos. Cambiar canal libera primero la nota en el canal anterior. PANIC envía Note Off y CC64, CC123 y CC120 en el canal seleccionado. Una desconexión física impide garantizar la entrega o el silencio."
            )
        },
    ) {
        Choice(
            "Canal MIDI",
            "Canal ${state.channel}",
            (1..16).map { it to "Canal $it" },
            midi::channel,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "C4",
                fontSize = 48.sp,
                fontWeight = FontWeight.Light,
                modifier = Modifier.weight(1f),
            )
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    "NOTA 60 / VEL 100",
                    style = MaterialTheme.typography.labelMedium,
                    color = Turquoise,
                )
                Text(
                    if (state.active) "Note On emitido" else "En reposo",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        Button(
            onClick = midi::testNote,
            enabled = state.ready,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        ) {
            Text("Probar C4 · 350 ms")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = midi::noteOn,
                enabled = state.ready,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) {
                Text("Note On")
            }
            OutlinedButton(
                onClick = midi::noteOff,
                enabled = state.active,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) {
                Text("Note Off")
            }
        }
    }
}

@Composable
private fun MonitorPanel(state: ProbeState, midi: AndroidMidiController, help: (String) -> Unit) {
    var filter by rememberSaveable { mutableStateOf("Todo") }
    var direction by rememberSaveable { mutableStateOf("RX + TX") }
    var advanced by rememberSaveable { mutableStateOf(false) }
    val decoded = remember(state.events) { state.events.map { it to describeProbeEvent(it) } }
    val rows = remember(decoded, advanced) { groupProbeClock(decoded, advanced) }
    val visible = remember(rows, filter, direction) {
        rows.mapNotNull { (event, lines) ->
            // Safety and link diagnostics stay available regardless of the MIDI filters.
            val technical = (event.kind != "RX" && event.kind != "TX") ||
                (event.kind == "RX" && !isProbeHexFragment(event.detail))
            val selected = lines.filter { technical || filter == "Todo" || it.kind.label == filter }
            if ((!technical && direction != "RX + TX" && event.kind != direction) || selected.isEmpty())
                null
            else event to selected
        }.asReversed()
    }
    val rx = remember(decoded) { decoded.count { (event, _) -> event.kind == "RX" && isProbeHexFragment(event.detail) } }
    val tx = remember(decoded) { decoded.count { it.first.kind == "TX" } }
    Panel(
        "Monitor MIDI",
        {
            help(
                "RX recibe desde el instrumento; TX indica que la API aceptó el envío, no confirma sonido. Los filtros no afectan al MIDI ni ocultan PANIC o los avisos de conexión. El modo avanzado muestra el registro original. Se interpretan mensajes completos de cada fragmento; si falta contexto no se adivina. Los F8 consecutivos del mismo puerto se agrupan sin calcular BPM."
            )
        },
    ) {
        Text("Registro: ↓ RX $rx fragmentos · ↑ TX $tx envíos", style = MaterialTheme.typography.labelMedium)
        Choice("Mensajes", filter, listOf("Todo", "Notas", "Reloj", "Control", "Otros").map { it to it }) {
            filter = it
        }
        Choice("Dirección del monitor", direction, listOf("RX + TX", "RX", "TX").map { it to it }) {
            direction = it
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = advanced, onClick = { advanced = !advanced }, label = { Text("Avanzado") })
            TextButton(onClick = midi::clearMonitor) { Text("Limpiar monitor") }
        }
        if (advanced && state.capabilities.isNotBlank())
            Text(state.capabilities, style = MaterialTheme.typography.labelSmall)
        val origin = state.events.firstOrNull()?.timeNs ?: 0L
        Column(
            Modifier.fillMaxWidth()
                .heightIn(min = 128.dp, max = 420.dp)
                .background(Color(0xFF080F12), RoundedCornerShape(12.dp))
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (visible.isEmpty())
                Text(
                    if (state.events.isEmpty()) "Aún no hay mensajes MIDI." else "No hay mensajes con estos filtros.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            visible.forEach { (event, lines) ->
                Column {
                    val heading = when (event.kind) {
                        "RX" -> "↓ RX"
                        "TX" -> "↑ TX"
                        else -> event.kind
                    }
                    val time = if (advanced) String.format(Locale.ROOT, "+%.3fs · ", (event.timeNs - origin) / 1e9) else ""
                    Text(
                        "$time$heading · ${event.route}",
                        color = if (event.kind == "ERROR" || event.kind == "PANIC") Orange else Turquoise,
                        style = MaterialTheme.typography.labelMedium,
                    )
                    lines.forEach { Text(it.text, style = MaterialTheme.typography.bodyMedium) }
                    if (advanced && (event.kind == "TX" || event.kind == "RX"))
                        Text(event.detail, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                }
            }
        }
    }
}
