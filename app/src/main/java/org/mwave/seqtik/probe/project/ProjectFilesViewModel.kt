package org.mwave.seqtik.probe.project

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.mwave.seqtik.editor.EditorDraft
import org.mwave.seqtik.multihead.HeadSettings
import org.mwave.seqtik.probe.router.RouterRow
import org.mwave.seqtik.project.*
import org.mwave.seqtik.router.RouteRole
import org.mwave.seqtik.tik.Phrase

/** Save only logical slot IDs. Live route IDs, labels, addresses and leases never enter JSON.
 * Alpha currently has fixed project tempo 120; replace with the explicit project tempo
 * when the transport BPM control is integrated.
 */
internal fun localProject(draft: EditorDraft, heads: List<HeadSettings>, rows: List<RouterRow>): ProjectDocument {
    val slots = linkedMapOf<Pair<String, Int>, LogicalRoute>()
    val logicalHeads = heads.map { h ->
        if (h.route.isEmpty()) h.copy()
        else {
            val slot = slots.getOrPut(h.route to h.channel) {
                val row = rows.singleOrNull { it.id == h.route && it.channel == h.channel && it.view?.connected == true }
                val role = when (row?.role) {
                    RouteRole.FM1_UNVERIFIED -> InstrumentHint.FM1
                    RouteRole.TD3_MONO -> InstrumentHint.TD3_MONO
                    RouteRole.GENERIC_NOTES -> InstrumentHint.GENERIC_NOTES
                    RouteRole.MIXER_CONTROL_ONLY -> InstrumentHint.MIXER_CONTROL_ONLY
                    else -> InstrumentHint.UNKNOWN
                }
                LogicalRoute("slot-${slots.size + 1}", TransportHint.ANY, role, h.channel,
                    if (row?.mono == true) SavedMonoPolicy.LAST else SavedMonoPolicy.OFF)
            }
            h.copy(route = slot.id)
        }
    }
    return ProjectDocument("local-project", "120",
        Phrase("editor-draft", draft.bars * 3840L, draft.notes.toList()),
        logicalHeads, slots.values.toList())
}

/** UI owner; private single-file project store, separate from the existing SQD draft.
 * Reading is a preview only, never calls editor or router.
 */
class ProjectFilesViewModel(application: Application) : AndroidViewModel(application) {
    private val store = ProjectStore(application.filesDir.toPath())
    var busy by mutableStateOf(false)
        private set
    var status by mutableStateOf("Proyecto local · 120 BPM fijos")
        private set
    var preview by mutableStateOf<ProjectDocument?>(null)
        private set

    fun save(draft: EditorDraft, heads: List<HeadSettings>, rows: List<RouterRow>) {
        if (busy) return
        val document = localProject(draft, heads, rows)
        runIo("Proyecto guardado", "No se pudo guardar; revisa el archivo local") {
            store.save(document)
            null
        }
    }

    fun inspect(backup: Boolean) = runIo(
        if (backup) "Vista previa de copia anterior" else "Vista previa de proyecto guardado",
        "Archivo ausente o inválido; sesión actual intacta",
    ) { if (backup) store.loadBackup() else store.load() }

    private fun runIo(success: String, failure: String, action: () -> ProjectDocument?) {
        if (busy) return
        busy = true
        preview = null
        viewModelScope.launch {
            try {
                preview = withContext(Dispatchers.IO) { action() }
                status = success
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                status = failure
            } finally {
                busy = false
            }
        }
    }
}
