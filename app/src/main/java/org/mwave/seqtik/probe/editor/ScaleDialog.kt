package org.mwave.seqtik.probe.editor

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.mwave.seqtik.editor.EditorDraft
import org.mwave.seqtik.smart.*
import org.mwave.seqtik.tik.Phrase

private val roots = listOf("C", "C♯", "D", "D♯", "E", "F", "F♯", "G", "G♯", "A", "A♯", "B")
private val modeNames = mapOf(
    ScaleMode.MAJOR to "Mayor", ScaleMode.NATURAL_MINOR to "Menor natural",
    ScaleMode.DORIAN to "Dórica", ScaleMode.MIXOLYDIAN to "Mixolidia",
    ScaleMode.MAJOR_PENTATONIC to "Pentatónica mayor", ScaleMode.MINOR_PENTATONIC to "Pentatónica menor",
    ScaleMode.CHROMATIC to "Cromática",
)

@Composable
fun ScaleDialog(
    draft: EditorDraft,
    selectedId: String?,
    onDismiss: () -> Unit,
    onApply: (EditorDraft, ScaleSpec, Set<String>?) -> Unit,
) {
    var root by rememberSaveable { mutableStateOf(0) }
    var modeName by rememberSaveable { mutableStateOf(ScaleMode.MAJOR.name) }
    var higher by rememberSaveable { mutableStateOf(false) }
    var selectedOnly by rememberSaveable { mutableStateOf(false) }
    var rootMenu by remember { mutableStateOf(false) }
    var modeMenu by remember { mutableStateOf(false) }
    val mode = ScaleMode.valueOf(modeName)
    val scale = ScaleSpec(root, mode, if (higher) TiePolicy.HIGHER else TiePolicy.LOWER)
    val selection = if (selectedOnly) selectedId?.let { setOf(it) } ?: emptySet() else null
    val preview = remember(draft, scale, selection) {
        SmartScale.apply(Phrase("scale-preview", draft.bars * 3840L, draft.notes), scale, selection)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("SMART SCALE") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box {
                    OutlinedButton(onClick = { rootMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Tónica: ${roots[root]}")
                    }
                    DropdownMenu(expanded = rootMenu, onDismissRequest = { rootMenu = false }) {
                        roots.forEachIndexed { index, name ->
                            DropdownMenuItem(text = { Text(name) }, onClick = { root = index; rootMenu = false })
                        }
                    }
                }
                Box {
                    OutlinedButton(onClick = { modeMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Escala: ${modeNames.getValue(mode)}")
                    }
                    DropdownMenu(expanded = modeMenu, onDismissRequest = { modeMenu = false }) {
                        ScaleMode.entries.forEach { item ->
                            DropdownMenuItem(text = { Text(modeNames.getValue(item)) }, onClick = {
                                modeName = item.name
                                modeMenu = false
                            })
                        }
                    }
                }
                FilterChip(higher, { higher = !higher }, { Text(if (higher) "Empate: aguda" else "Empate: grave") })
                FilterChip(selectedOnly, { selectedOnly = !selectedOnly }, { Text("Solo nota seleccionada") },
                    enabled = selectedId != null || selectedOnly)
                Text("Notas de escala: " + mode.intervals.map { roots[(root + it) % 12] }.joinToString(" · "))
                Text("${preview.changes.size} notas cambiarán", style = MaterialTheme.typography.titleSmall)
                preview.changes.take(5).forEach { change ->
                    Text("MIDI ${change.original} → ${change.mapped}", style = MaterialTheme.typography.bodySmall)
                }
                if (preview.changes.size > 5) Text("… +${preview.changes.size - 5} cambios")
                Text("Solo cambia la altura. Deshacer recupera la frase original; no se envía MIDI.")
            }
        },
        confirmButton = {
            TextButton(
                enabled = preview.changes.isNotEmpty(),
                onClick = { onApply(draft, scale, selection); onDismiss() },
            ) { Text("Aplicar escala") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
