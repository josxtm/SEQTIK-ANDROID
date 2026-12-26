package org.mwave.seqtik.probe.core

/** Serial note controls; delayed releases share the same invalidation policy as user actions. */
class TimedProbe(
    private val session: ProbeSession,
    private val schedule: (Long, () -> Unit) -> Unit,
) {
    private val generation = Generation()

    fun invalidate() {
        generation.next()
    }

    fun channel(value: Int) {
        // A no-op selection must preserve the existing safety release.
        if (value == session.channel) return
        invalidate()
        session.channel(value)
    }

    fun noteOn(durationMs: Long = 2000) {
        require(durationMs in 1..2000)
        val token = generation.next()
        session.noteOn()
        schedule(durationMs) { if (generation.accepts(token)) session.noteOff() }
    }

    fun noteOff() {
        invalidate()
        session.noteOff()
    }

    fun panic() {
        invalidate()
        session.panic()
    }
}
