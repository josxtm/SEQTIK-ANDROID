package org.mwave.seqtik.probe.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.mwave.seqtik.probe.router.RouterState

/** Presentation only. The Router owner still validates all commands. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShellTransport(
    state: RouterState,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onStop: () -> Unit,
    onPanic: () -> Unit,
) {
    val canPlay = !state.projectBusy && state.routeConfirmation == null &&
        (!state.projectMode || state.projectReady)
    Surface(color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface) {
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TransportKey("▶", if (state.projectMode) "Reproducir proyecto" else "Reproducir diagnóstico C4",
                    canPlay, onPlay)
                TransportKey("Ⅱ", "Pausar transporte", true, onPause)
                TransportKey("■", "Detener transporte", true, onStop)
                Button(
                    onClick = onPanic,
                    modifier = Modifier.height(48.dp).widthIn(min = 72.dp).semantics { contentDescription = "Emergencia MIDI: todas las rutas" },
                    contentPadding = PaddingValues(0.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("PANIC", style = MaterialTheme.typography.labelLarge) }
            }
            Column(Modifier.padding(horizontal = 6.dp)) {
                Text(if (state.projectMode) "Proyecto" else "Diagnóstico C4",
                    style = MaterialTheme.typography.labelMedium)
                Text("120 BPM · fijo", style = MaterialTheme.typography.labelSmall)
                Text(when (state.transport) {
                    "PLAYING" -> "Reproduciendo"
                    "PAUSED" -> "Pausado"
                    "STOPPED" -> "Detenido"
                    else -> state.transport
                }, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun TransportKey(symbol: String, description: String, enabled: Boolean, action: () -> Unit) {
    OutlinedButton(
        onClick = action,
        enabled = enabled,
        modifier = Modifier.size(48.dp).semantics { contentDescription = description },
        contentPadding = PaddingValues(0.dp),
    ) { Text(symbol, style = MaterialTheme.typography.titleLarge) }
}
