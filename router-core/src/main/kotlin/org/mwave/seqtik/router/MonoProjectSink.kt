package org.mwave.seqtik.router

import org.mwave.seqtik.tik.*

/** A user-selected mono route, bound to this open physical session and channel. */
data class MonoTarget(val route: String, val session: String, val generation: Long, val channel: Int)

/**
 * I04-B project-only, owner-thread adapter. LAST attack wins (TIK's stable order
 * breaks coincident ties); a displaced owner resumes only if still held.
 * A transition submits OFF before ON through MidiRouter's existing serial writer.
 * Admission is not physical delivery. Writer uncertainty disarms and drains the
 * affected route; the adapter never bypasses that quarantine. No slide/legato.
 *
 * The controller must exclude other producers while a project is playing and
 * retire this instance before Stop/Pause, PANIC, route changes or rearming.
 * This is not a hardware-wide guarantee for external MIDI producers.
 */
class MonoProjectSink(
    private val router: MidiRouter,
    targets: List<MonoTarget>,
) : IntentSink {
    private class State(val target: MonoTarget) {
        val held = linkedMapOf<OwnerId, PlannedEvent>()
        var winner: PlannedEvent? = null
        var failed = false
    }
    private val owner = Thread.currentThread()
    private val states = targets.associate { it.route to State(it) }
    private var retired = false
    var suppressed: Long = 0
        private set
    var restored: Long = 0
        private set
    val blockedRoutes: Int get() = states.values.count { it.failed }

    init {
        require(targets.size == states.size && targets.size <= 8)
        require(targets.map { it.session }.distinct().size == targets.size)
        require(targets.all { it.route.isNotBlank() && it.channel in 1..16 })
    }

    /** Must be followed by router.stopProducer; no release may cause a new attack. */
    fun retire() {
        check(Thread.currentThread() === owner)
        retired = true
        states.values.forEach { it.held.clear(); it.winner = null }
    }

    // Zero denotes a local logical acknowledgement, not a router trace record.
    private fun local() = Admission.Recorded(0, 0)
    private fun rejected(reason: String) = Admission.RouteRejected(0, 0, reason)

    private fun sameSession(s: State, view: RouteView?): Boolean =
        view != null && view.session == s.target.session && view.generation == s.target.generation

    private fun fail(s: State, reason: String, admission: Admission.RouteRejected? = null): Admission {
        s.failed = true
        s.held.clear()
        s.winner = null
        val current = router.snapshot().find { it.route == s.target.route }
        // Never panic a replacement session using an expired lease.
        if (sameSession(s, current)) router.panic(s.target.route, setOf(s.target.channel))
        return admission ?: rejected(reason)
    }

    override fun submit(event: PlannedEvent): Admission {
        check(Thread.currentThread() === owner)
        if (retired) return rejected("MONO_PROJECT_RETIRED")
        val s = states[event.routeId] ?: return router.submit(event)
        if (s.failed) return rejected("MONO_ROUTE_BLOCKED")
        val view = router.snapshot().find { it.route == s.target.route }
        if (!sameSession(s, view) || view?.connected != true ||
            s.target.channel !in view.armed || event.channel != s.target.channel
        ) return fail(s, "MONO_ROUTE_STALE_OR_DISARMED")

        val previous = s.winner
        when (event.kind) {
            Kind.ON -> {
                val existing = s.held[event.ownerId]
                if (existing != null) {
                    if (existing.pitch != event.pitch) return fail(s, "MONO_OWNER_MISMATCH")
                    return local()
                }
                if (s.held.size >= 1024) return fail(s, "MONO_OWNER_LIMIT")
                s.held[event.ownerId] = event
            }
            Kind.OFF -> {
                val existing = s.held[event.ownerId] ?: return local()
                if (existing.pitch != event.pitch) return fail(s, "MONO_OWNER_MISMATCH")
                s.held.remove(event.ownerId)
            }
        }
        val next = s.held.values.lastOrNull()
        if (previous?.ownerId == next?.ownerId) return local()
        var last: Admission = local()
        if (previous != null) {
            last = send(s, previous, event, Kind.OFF, false)
            if (last is Admission.RouteRejected) return fail(s, last.reason, last)
        }
        if (next != null) {
            val resume = event.kind == Kind.OFF
            // A held owner cannot be restored across an external disarm or new project.
            // Reconstructed input is never converted into a fresh attack.
            last = send(s, next, event, Kind.ON, event.reconstructed || next.reconstructed)
            if (last is Admission.RouteRejected) return fail(s, last.reason, last)
            if (resume) restored++
            else if (previous != null) suppressed++
        }
        s.winner = next
        return last
    }

    private fun send(s: State, note: PlannedEvent, at: PlannedEvent, kind: Kind, reconstructed: Boolean): Admission =
        router.submit(Intent(
            route = s.target.route,
            owner = ProducerOwner("tik", "mono:${s.target.route}:${s.target.channel}"),
            kind = kind,
            channel = s.target.channel,
            pitch = note.pitch,
            velocity = if (kind == Kind.ON) note.velocity else 100,
            logicalNs = at.absoluteNs,
            exactNs = at.exactNs.toString(),
            musicalGeneration = at.generationId,
            reconstructed = reconstructed,
        ))
}
