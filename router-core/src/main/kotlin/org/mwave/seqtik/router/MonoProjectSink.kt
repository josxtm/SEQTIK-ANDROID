package org.mwave.seqtik.router

import org.mwave.seqtik.tik.*

/** A user-selected mono route, bound to this open physical session and channel. */
data class MonoTarget(val route: String, val session: String, val generation: Long, val channel: Int)

/**
 * I04-B project-only, owner-thread adapter. LAST attack wins (TIK's stable order
 * breaks coincident ties); a displaced owner resumes only if still held.
 * submit buffers MONO events until the owner completes one TIK process call.
 * flush groups exact rational time and generation, then emits only the effective
 * transition per route. Distinct exact times remain distinct. A genuine same-owner
 * Off/On is a retrigger. Non-MONO events use the existing router immediately.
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
    private val pending = ArrayList<PlannedEvent>()
    private data class Boundary(val exact: Rational, val generation: Long, val route: String)
    private companion object { const val MAX_PENDING = 8192 }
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
        pending.clear()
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

    private fun validRoute(s: State, channel: Int): Boolean {
        val views = router.snapshot()
        val view = views.find { it.route == s.target.route }
        return sameSession(s, view) && view?.connected == true &&
            s.target.channel in view.armed && channel == s.target.channel &&
            views.count { it.session == s.target.session } == 1
    }

    override fun submit(event: PlannedEvent): Admission {
        check(Thread.currentThread() === owner)
        if (retired) return rejected("MONO_PROJECT_RETIRED")
        val s = states[event.routeId] ?: return router.submit(event)
        if (s.failed) return rejected("MONO_ROUTE_BLOCKED")
        if (!validRoute(s, event.channel)) return fail(s, "MONO_ROUTE_STALE_OR_DISARMED")
        if (pending.size >= MAX_PENDING) return fail(s, "MONO_BOUNDARY_LIMIT")
        pending += event
        return local()
    }

    /**
     * Called exactly once after a successful PLAYING process, never after a fault
     * or Stop/Pause. Local submit acknowledgements are not physical admissions.
     * TIK's stable order is retained within a boundary; no wall-clock debounce.
     */
    fun flush(): List<Admission> {
        check(Thread.currentThread() === owner)
        if (retired || pending.isEmpty()) return emptyList()
        val batch = pending.toList()
        pending.clear()
        return batch.groupBy { Boundary(it.exactNs, it.generationId, it.routeId) }
            .values.map { events -> transition(states.getValue(events.first().routeId), events) }
    }

    private fun transition(s: State, events: List<PlannedEvent>): Admission {
        if (s.failed) return rejected("MONO_ROUTE_BLOCKED")
        if (!events.all { validRoute(s, it.channel) }) return fail(s, "MONO_ROUTE_STALE_OR_DISARMED")
        val previous = s.winner
        var freshWinner: PlannedEvent? = null
        for (event in events) {
            when (event.kind) {
                Kind.ON -> {
                    val existing = s.held[event.ownerId]
                    if (existing != null) {
                        if (existing.pitch != event.pitch) return fail(s, "MONO_OWNER_MISMATCH")
                        continue
                    }
                    if (s.held.size >= 1024) return fail(s, "MONO_OWNER_LIMIT")
                    s.held[event.ownerId] = event
                    freshWinner = event
                }
                Kind.OFF -> {
                    val existing = s.held[event.ownerId] ?: continue
                    if (existing.pitch != event.pitch) return fail(s, "MONO_OWNER_MISMATCH")
                    s.held.remove(event.ownerId)
                }
            }
        }
        val next = s.held.values.lastOrNull()
        // Identity, not owner ID: a real Off/On of the same owner is a retrigger.
        if (previous === next) return local()
        val at = events.last()
        var last: Admission = local()
        if (previous != null) {
            last = send(s, previous, at, Kind.OFF, false)
            if (last is Admission.RouteRejected) return fail(s, last.reason, last)
        }
        if (next != null) {
            val resume = events.none { it === next && it.kind == Kind.ON }
            // Never turn a reconstructed attack into a fresh one.
            last = send(s, next, at, Kind.ON, next.reconstructed ||
                (resume && events.any { it.reconstructed }))
            if (last is Admission.RouteRejected) return fail(s, last.reason, last)
            if (resume) restored++
            else if (previous != null && previous.ownerId in s.held && freshWinner != null) suppressed++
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
