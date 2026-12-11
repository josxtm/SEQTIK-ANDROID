package org.mwave.seqtik.probe.router

import org.mwave.seqtik.capture.CaptureReview
import org.mwave.seqtik.editor.EditorDraft

internal const val CAPTURE_BPM = "120"

data class RouterCaptureSource(
    val route: String,
    val rxSession: Long,
    val channel: Int,
    val label: String,
    val requiresTimestamp: Boolean = false,
)
data class RouterCaptureRecording(val id: Long, val source: RouterCaptureSource, val bars: Int)
data class RouterCaptureReview(val id: Long, val source: RouterCaptureSource, val result: CaptureReview)

/** In-memory handoff for a future editor consumer. Applying the draft is a separate action. */
data class RouterCaptureDraft(val id: Long, val draft: EditorDraft)

data class RouterCaptureState(
    val sources: List<RouterCaptureSource> = emptyList(),
    val canArm: Boolean = false,
    val recording: RouterCaptureRecording? = null,
    val review: RouterCaptureReview? = null,
    val draft: RouterCaptureDraft? = null,
)

/** One bounded ingress queue per take; a retired callback can only address its original queue. */
internal class CaptureIngress {
    data class Fragment(val timestampNs: Long?, val bytes: ByteArray)
    data class Batch(val fragments: List<Fragment>, val failed: Boolean)

    private val pending = ArrayDeque<Fragment>()
    private var posted = false
    private var closed = false
    private var failed = false

    /** Returns true only when the owner needs a newly scheduled drain. */
    @Synchronized
    fun offer(ns: Long?, bytes: ByteArray, offset: Int, count: Int): Boolean {
        if (closed || failed || count == 0) return false
        if (ns == null && pending.lastOrNull()?.let { it.timestampNs == null } == true) return false
        if (offset !in 0..bytes.size || count !in 1..minOf(1024, bytes.size - offset) || pending.size >= 64) {
            failed = true
            pending.clear()
        } else {
            val payload = if (ns == null) byteArrayOf() else bytes.copyOfRange(offset, offset + count)
            pending.addLast(Fragment(ns, payload))
        }
        if (posted) return false
        posted = true
        return true
    }

    @Synchronized
    fun drain(): Batch {
        val batch = Batch(pending.toList(), failed)
        pending.clear()
        posted = false
        return batch
    }

    @Synchronized
    fun close() {
        closed = true
        pending.clear()
    }
}
