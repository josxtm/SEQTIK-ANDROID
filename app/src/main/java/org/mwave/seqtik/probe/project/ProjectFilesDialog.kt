package org.mwave.seqtik.probe.project

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.mwave.seqtik.editor.EditorDraft
import org.mwave.seqtik.multihead.HeadSettings
import org.mwave.seqtik.probe.router.RouterState

@Composable
fun ProjectFilesDialog(
    files: ProjectFilesViewModel,
    draft: EditorDraft,
    heads: List<HeadSettings>,
    router: RouterState,
    draftBusy: Boolean,
    onClose: () -> Unit,
) {
    val safe = router.transport == "STOPPED" && !router.projectBusy &&
        !router.projectReady && router.routeConfirmation == null && !draftBusy
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Proyecto JSON local") },
        text = {
            Column(
                Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Una copia actual y una anterior · 120 BPM fijos")
                Text("Guardar conserva notas, cabezales y destinos lógicos; no guarda sesiones MIDI.")
                Button(
                    onClick = { files.save(draft, heads, router.rows) },
                    enabled = safe && !files.busy,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Guardar proyecto") }
                OutlinedButton(onClick = { files.inspect(false) }, enabled = !files.busy,
                    modifier = Modifier.fillMaxWidth()) { Text("Consultar guardado") }
                OutlinedButton(onClick = { files.inspect(true) }, enabled = !files.busy,
                    modifier = Modifier.fillMaxWidth()) { Text("Consultar copia anterior") }
                if (!safe) Text("Detén y libera el proyecto antes de guardar.")
                Text(if (files.busy) "Operación en curso…" else files.status)
                files.preview?.let { p ->
                    HorizontalDivider()
                    Text("${p.tempoBpm} BPM · ${p.phrase.lengthTicks / 3840} compases · ${p.phrase.notes.size} notas")
                    Text("${p.heads.size} cabezales · ${p.routes.size} destinos lógicos")
                    p.heads.forEach { h ->
                        Text("${h.id} · ${h.route.ifEmpty { "Sin destino" }} · ch${h.channel}")
                    }
                    Text("Solo vista previa. No modifica la sesión ni activa ningún instrumento.")
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Cerrar") } },
    )
}
