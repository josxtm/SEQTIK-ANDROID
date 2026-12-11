package org.mwave.seqtik.probe.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import org.mwave.seqtik.editor.EditorDraft
import org.mwave.seqtik.smart.*
import org.mwave.seqtik.tik.Phrase

private val roots = listOf("C", "C♯", "D", "D♯", "E", "F", "F♯", "G", "G♯", "A", "A♯", "B")
private val modeNames =
    mapOf(
        ScaleMode.MAJOR to "Mayor",
        ScaleMode.NATURAL_MINOR to "Menor natural",
        ScaleMode.DORIAN to "Dórica",
        ScaleMode.MIXOLYDIAN to "Mixolidia",
        ScaleMode.MAJOR_PENTATONIC to "Pentatónica mayor",
        ScaleMode.MINOR_PENTATONIC to "Pentatónica menor",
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
    var help by rememberSaveable { mutableStateOf(false) }
    var rootMenu by remember { mutableStateOf(false) }
    var modeMenu by remember { mutableStateOf(false) }
    val mode = ScaleMode.valueOf(modeName)
    val scale = ScaleSpec(root, mode, if (higher) TiePolicy.HIGHER else TiePolicy.LOWER)
    val selection = if (selectedOnly) selectedId?.let { setOf(it) } ?: emptySet() else null
    val preview =
        remember(draft, scale, selection) {
            SmartScale.apply(
                Phrase("scale-preview", draft.bars * 3840L, draft.notes),
                scale,
                selection,
            )
        }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("SMART SCALE", Modifier.weight(1f))
                IconButton(
                    onClick = { help = !help },
                    modifier = Modifier.semantics { contentDescription = "Ayuda SMART SCALE" },
                ) {
                    Text("ⓘ")
                }
            }
        },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box {
                    OutlinedButton(
                        onClick = { rootMenu = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Tónica: ${roots[root]}")
                    }
                    DropdownMenu(expanded = rootMenu, onDismissRequest = { rootMenu = false }) {
                        roots.forEachIndexed { index, name ->
                            DropdownMenuItem(
                                text = { Text(name) },
                                onClick = {
                                    root = index
                                    rootMenu = false
                                },
                            )
                        }
                    }
                }
                Box {
                    OutlinedButton(
                        onClick = { modeMenu = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Escala: ${modeNames.getValue(mode)}")
                    }
                    DropdownMenu(expanded = modeMenu, onDismissRequest = { modeMenu = false }) {
                        ScaleMode.entries.forEach { item ->
                            DropdownMenuItem(
                                text = { Text(modeNames.getValue(item)) },
                                onClick = {
                                    modeName = item.name
                                    modeMenu = false
                                },
                            )
                        }
                    }
                }
                Text("Ajusta alturas a una escala; conserva ritmo, duración e intensidad.")
                if (help)
                    Text(
                        "Tónica = nota de origen. Escala = conjunto de alturas permitidas. Si una nota está igual de cerca de dos alturas, el empate elige grave o aguda. La vista previa muestra el resultado antes de aplicar; Cancelar no cambia nada.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                Text("Teclado de la escala", style = MaterialTheme.typography.labelMedium)
                Row(
                    Modifier.fillMaxWidth().height(64.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    roots.forEachIndexed { index, name ->
                        val included = (index - root + 12) % 12 in mode.intervals
                        val black = index in listOf(1, 3, 6, 8, 10)
                        val color =
                            if (included) MaterialTheme.colorScheme.primary
                            else if (black) MaterialTheme.colorScheme.surfaceVariant
                            else MaterialTheme.colorScheme.surface
                        Box(
                            Modifier.weight(1f).fillMaxHeight().background(color).semantics {
                                contentDescription =
                                    "$name ${if(included) "en escala" else "fuera de escala"}"
                            },
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            Text(
                                name,
                                style = MaterialTheme.typography.labelSmall,
                                color =
                                    if (included) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                        }
                    }
                }
                Text("Aplicar a", style = MaterialTheme.typography.titleSmall)
                FilterChip(
                    !selectedOnly,
                    { selectedOnly = false },
                    { Text("Toda la frase (${draft.notes.size} notas)") },
                )
                FilterChip(
                    selectedOnly,
                    { selectedOnly = true },
                    { Text("Solo nota seleccionada") },
                    enabled = selectedId != null,
                )
                Text(
                    if (selectedOnly)
                        draft.notes
                            .find { it.id == selectedId }
                            ?.let { "Alcance: ${pitchLabel(it.pitch)} · 1 nota" } ?: "Sin selección"
                    else "Alcance: frase completa · ${draft.notes.size} notas"
                )
                FilterChip(
                    higher,
                    { higher = !higher },
                    { Text(if (higher) "Empate: aguda" else "Empate: grave") },
                )
                Text(
                    "Notas de escala: " +
                        mode.intervals.map { roots[(root + it) % 12] }.joinToString(" · ")
                )
                Text(
                    "${preview.changes.size} notas cambiarán",
                    style = MaterialTheme.typography.titleSmall,
                )
                preview.changes.take(5).forEach { change ->
                    Text(
                        "${pitchLabel(change.original)} → ${pitchLabel(change.mapped)} (MIDI ${change.original} → ${change.mapped})",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (preview.changes.size > 5) Text("… +${preview.changes.size - 5} cambios")
                Text(
                    "Solo cambia la altura. Deshacer recupera la frase original; no se envía MIDI."
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = preview.changes.isNotEmpty(),
                onClick = {
                    onApply(draft, scale, selection)
                    onDismiss()
                },
            ) {
                Text("Aplicar escala")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
