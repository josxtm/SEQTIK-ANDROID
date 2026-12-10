package org.mwave.seqtik.router

import org.mwave.seqtik.editor.EditorDraft
import org.mwave.seqtik.multihead.HeadSettings
import org.mwave.seqtik.project.ProjectDocument
import org.mwave.seqtik.project.ProjectJson

/** Explicit, ephemeral user selection. Never serialize this lease in ProjectJson. */
data class SlotSelection(
    val slot: String, val route: String, val session: String, val generation: Long, val channel: Int,
)

data class RemapPreview(
    val draft: EditorDraft,
    val heads: List<HeadSettings>,
    val unresolvedSlots: List<String>,
    val selections: List<SlotSelection>,
)

/**
 * Restore preview, not an apply or Play authorization. No controller, port or MIDI side effects.
 * Persisted instrument/transport/mono hints are deliberately not installed as live configuration.
 * An owner must obtain a fresh snapshot and revalidate the explicit leases at actual acceptance,
 * and use the normal SMART ROUTE consent and apply path before playback.
 */
object LogicalRemap {
    fun preview(document: ProjectDocument, choices: List<SlotSelection>, routes: List<RouteView>): RemapPreview {
        // Canonical codec checks schema, references and editor limits before any preview is returned.
        val doc = ProjectJson.decode(ProjectJson.encode(document))
        require(choices.size <= 8 && choices.map { it.slot }.distinct().size == choices.size)
        require(routes.size <= 64 && routes.map { it.route }.distinct().size == routes.size)
        require(routes.all { it.route.isNotBlank() && it.session.isNotBlank() && it.generation >= 0 })
        val slots = doc.routes.associateBy { it.id }
        val byRoute = routes.associateBy { it.route }
        val selected = choices.associateBy { it.slot }
        require(choices.map { it.session to it.channel }.distinct().size == choices.size) {
            "Multiple logical slots on one physical channel require an explicit future policy"
        }
        choices.forEach { choice ->
            val slot = requireNotNull(slots[choice.slot]) { "Unknown logical slot" }
            require(choice.channel == slot.channel) { "Saved channel differs; edit explicitly before mapping" }
            val live = requireNotNull(byRoute[choice.route]) { "Destination missing" }
            require(live.connected && live.session == choice.session && live.generation == choice.generation) {
                "Destination lease changed"
            }
            require(routes.count { it.session == live.session } == 1) { "Aliased destination" }
        }
        val heads = doc.heads.map { h ->
            h.copy(route = selected[h.route]?.route ?: "")
        }
        return RemapPreview(
            EditorDraft((doc.phrase.lengthTicks / 3840L).toInt(), doc.phrase.notes.toList()),
            heads,
            doc.routes.map { it.id }.filterNot(selected::containsKey),
            choices.toList(),
        )
    }
}
