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
                Column(
                    Modifier.fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    Button(
                        onClick = midi::panic,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = Orange,
                                contentColor = Color(0xFF342000),
                            ),
                    ) {
                        Text("PANIC · liberar canal ${state.channel}", fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "Puede silenciar otras apps en el mismo canal.",
                        Modifier.padding(top = 5.dp),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        },
    ) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
            val wide = maxWidth >= 760.dp
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Image(
                        painterResource(R.drawable.seqtik_original),
                        contentDescription = "Icono oficial SEQTIK",
                        modifier = Modifier.size(64.dp),
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            "SEQTIK",
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 3.sp,
                        )
                        Text(
                            "CONNECT / MIDI PROBE",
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
                        Text("Ayuda")
                    }
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Text(
                            if (state.ready) "PUERTO ABIERTO" else "CONEXIÓN",
                            color = if (state.ready) Turquoise else Orange,
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Text(
                            state.status,
                            Modifier.padding(top = 6.dp),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Text(
                            state.capabilities,
                            Modifier.padding(top = 8.dp),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
                if (wide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        Column(
                            Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(20.dp),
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
                    "F01 · diagnóstico 0.1.0 · Android 12+ provisional",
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
private fun Panel(title: String, onHelp: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface) {
        Column(
            Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = onHelp) { Text("ⓘ Ayuda") }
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
                Text("Actualizar USB")
            }
            Button(
                onClick = if (state.scanning) midi::cancelScan else onScan,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) {
                Text(if (state.scanning) "Detener BLE" else "Buscar BLE")
            }
        }
        Choice(
            "Dispositivo",
            state.devices.firstOrNull { it.key == state.selectedKey }?.label ?: "Seleccionar",
            state.devices.map { it.key to it.label },
            midi::select,
        )
        if (state.devices.isEmpty())
            Text(
                "Conecta un dispositivo USB MIDI o inicia la búsqueda BLE.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        Choice(
            "Puerto de envío",
            state.ports.firstOrNull { it.number == state.selectedPort }?.label
                ?: "Seleccionar entrada",
            state.ports.map { it.number to it.label },
            midi::selectPort,
        )
        if (state.receivePorts.isNotEmpty()) {
            Choice(
                "Monitor de entrada",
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
    Panel(
        "Monitor MIDI",
        {
            help(
                "TX registra bytes aceptados por la API Android; confirma sonido y liberación en el instrumento. RX muestra fragmentos de bytes recibidos, hasta 64 por fragmento. El tiempo es monotónico relativo al evento más antiguo visible. Se conservan 200 eventos. Los registros usan alias de sesión y no incluyen MAC ni números de serie."
            )
        },
    ) {
        TextButton(onClick = midi::clearMonitor) { Text("Limpiar monitor") }
        val origin = state.events.firstOrNull()?.timeNs ?: 0L
        Column(
            Modifier.fillMaxWidth()
                .heightIn(min = 160.dp, max = 420.dp)
                .background(Color(0xFF080F12), RoundedCornerShape(12.dp))
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.events.isEmpty())
                Text(
                    "Los eventos de conexión y los mensajes MIDI aparecerán aquí.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            state.events.asReversed().forEach { event ->
                Column {
                    Text(
                        String.format(
                            Locale.ROOT,
                            "+%.3fs · %s · %s",
                            (event.timeNs - origin) / 1e9,
                            event.kind,
                            event.route,
                        ),
                        color = if (event.kind == "ERROR") Orange else Turquoise,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                    Text(event.detail, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                }
            }
        }
    }
}
