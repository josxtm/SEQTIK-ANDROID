package org.mwave.seqtik.tik

/**
 * Caller-driven, serial JVM transport. A process batch accepts all its commands before that
 * instant's musical dispatch. There are no threads, sleeps, hardware calls or future sink sends.
 */
class TikEngine(
    project: Project,
    private val clock: Clock,
    private val sink: EventSink? = null,
    config: Config = Config(),
    initialTempo: String = "120",
    private val intentSink: IntentSink? = null,
) {
    private var project = project.checkedCopy()
    private var config = config
    private var tempo = config.tempo(initialTempo)
    private val originNs = clock.nowNs()
    private var lastNow = 0L
    private var state = TransportState.STOPPED
    private var position = Rational.ZERO
    private var generation = 0L
    private var sequence = 0L
    private var timeline = Timeline(voices(this.project), 0, position, tempo)
    private var runtimeHeads = normalizedHeads(this.project)
    private var cursors = mutableMapOf<OwnerId, Mark>()
    private val active = linkedMapOf<OwnerId, Voice>()
    private var queue = emptyList<Occurrence>()
    private val carry = mutableListOf<Occurrence>()
    // Membership immediately before the first captured, exactly-due bucket.
    private var carryStart: Map<OwnerId, Voice>? = null
    private var reconcileRequired = false
    private var heldCount = 0L
    private var heldAttacks = 0L
    private var earliestLate: Long? = null
    private var uncertain = false
    private var emitted = 0L
    private var omitted = 0L
    private var reconciled = 0L
    private var warnings = 0L
    private var rejected = 0L
    private val diagnostics = ArrayDeque<Diagnostic>()
    private var lastRequest: Request? = null
    private var lastResult: CommandResult? = null
    private val ownerThread = Thread.currentThread()
    private var processing = false

    init {
        require((sink == null) != (intentSink == null)) {
            "Choose exactly one delivery or intent sink"
        }
        reportTranspositions(0)
    }

    private fun checkCaller() {
        check(Thread.currentThread() === ownerThread) { "Use the owning serial executor" }
        check(!processing) { "Reentrant engine call" }
    }

    private fun now(): Long =
        Math.subtractExact(clock.nowNs(), originNs).also {
            require(it >= lastNow) { "Clock moved backwards" }
        }

    private fun log(now: Long, code: String, detail: String) {
        if (diagnostics.size == 256) diagnostics.removeFirst()
        diagnostics.addLast(Diagnostic(now, code, detail))
    }

    private fun reportTranspositions(now: Long) {
        val phrases = project.phrases.associateBy { it.id }
        project.heads.forEach { h ->
            phrases.getValue(h.phraseId).notes.forEach { n ->
                if (n.pitch.toLong() + h.transpose.toLong() !in 0..127)
                    log(now, "TRANSPOSE_OMITTED", "${h.id}/${n.id}")
            }
        }
    }

    fun configure(value: Config) {
        checkCaller()
        require(state != TransportState.PLAYING) {
            "Configure only while stopped, paused or faulted"
        }
        value.tempo(tempo.toDecimalText())
        config = value
    }

    fun load(value: Project) {
        checkCaller()
        require(state == TransportState.STOPPED || state == TransportState.FAULT)
        val copy = value.checkedCopy()
        val candidate = Timeline(voices(copy), lastNow, Rational.ZERO, tempo)
        project = copy
        runtimeHeads = normalizedHeads(copy)
        timeline = candidate
        cursors.clear()
        position = Rational.ZERO
        reportTranspositions(lastNow)
    }

    fun snapshot(): Snapshot {
        checkCaller()
        val current = now()
        return Snapshot(
            state,
            tempo,
            if (state == TransportState.PLAYING) timeline.tickAt(current) else position,
            generation,
            active.keys.toSet(),
            queue.size,
            uncertain,
            runtimeHeads.values
                .sortedBy { it.id }
                .map { head ->
                    HeadSnapshot(
                        head.id,
                        head.rate,
                        head.direction,
                        head.phase +
                            (if (state == TransportState.PLAYING) timeline.tickAt(current)
                            else position) * head.rate,
                        head.routeId,
                        head.channel,
                    )
                },
            Counters(emitted, omitted, reconciled, warnings, rejected),
            diagnostics.toList(),
        )
    }

    fun pump() {
        process(emptyList())
    }

    /**
     * IDs are positive and monotonically increasing; replay of the last identical request is inert.
     * Older IDs are explicitly rejected. Commands in one batch share an effective Clock instant.
     */
    fun process(requests: List<Request>): List<CommandResult> {
        checkCaller()
        require(requests.size <= 4096) { "Command batch limit" }
        val current = now()
        processing = true
        try {
            val results =
                requests.map { request ->
                    if (request == lastRequest) return@map lastResult!!
                    if (request.id <= 0 || request.id <= (lastRequest?.id ?: 0L)) {
                        rejected++
                        return@map CommandResult(
                            request.id,
                            current,
                            false,
                            "Non-increasing or conflicting command ID",
                        )
                    }
                    val result =
                        try {
                            apply(request.command, current)
                            CommandResult(request.id, current, true, "Accepted")
                        } catch (e: IllegalArgumentException) {
                            rejected++
                            log(current, "COMMAND_REJECTED", e.message ?: "Invalid input")
                            CommandResult(request.id, current, false, e.message ?: "Invalid input")
                        } catch (e: ArithmeticException) {
                            rejected++
                            log(current, "OVERFLOW", e.message ?: "Arithmetic overflow")
                            if (state == TransportState.PLAYING)
                                fault(current, "Arithmetic overflow")
                            CommandResult(request.id, current, false, "Arithmetic overflow")
                        }
                    lastRequest = request
                    lastResult = result
                    result
                }
            if (state == TransportState.PLAYING) {
                try {
                    settle(current)
                } catch (e: IllegalArgumentException) {
                    fault(current, e.message ?: "Planning limit")
                } catch (e: ArithmeticException) {
                    fault(current, "Arithmetic overflow: ${e.message}")
                }
            }
            lastNow = current
            return results
        } finally {
            processing = false
        }
    }

    private fun apply(command: Command, now: Long) {
        when (command) {
            Command.Play -> {
                if (state == TransportState.PLAYING) return
                require(!uncertain) {
                    "Sink recovery required; create a fresh transport after external recovery"
                }
                val tick = if (state == TransportState.PAUSED) position else Rational.ZERO
                val candidate = Timeline(timeline.voices, now, tick, tempo)
                val candidateCursors =
                    candidate.initialCursors(
                        now,
                        if (state == TransportState.PAUSED) cursors else emptyMap(),
                    )
                val plan =
                    candidate.plan(
                        candidateCursors,
                        Math.addExact(now, config.planningWindowNs),
                        config.maxPlannedEvents,
                    )
                preflight(candidate.desired(candidateCursors).keys, plan)
                val nextGeneration = Math.incrementExact(generation)
                timeline = candidate
                cursors = candidateCursors
                queue = plan
                generation = nextGeneration
                state = TransportState.PLAYING
                position = tick
                reconcileRequired = true
            }
            Command.Pause -> {
                if (state != TransportState.PLAYING) return
                position = timeline.tickAt(now)
                cursors = timeline.initialCursors(now, cursors)
                generation = Math.incrementExact(generation)
                state = TransportState.PAUSED
                clearPending()
                release(now)
                if (uncertain) state = TransportState.FAULT
            }
            Command.Stop -> {
                if (state == TransportState.STOPPED || state == TransportState.FAULT) return
                generation = Math.incrementExact(generation)
                state = TransportState.STOPPED
                position = Rational.ZERO
                clearPending()
                cursors.clear()
                resetTraversal(now)
                release(now)
                if (uncertain) state = TransportState.FAULT
            }
            is Command.SetRate -> {
                val old = requireNotNull(runtimeHeads[command.headId]) { "Unknown head" }
                val rate = command.rate
                require(
                    rate > Rational.ZERO &&
                        rate.numerator.bitLength() <= 128 &&
                        rate.denominator.bitLength() <= 128
                ) {
                    "Invalid rate"
                }
                if (rate == old.rate) return
                val tick = if (state == TransportState.PLAYING) timeline.tickAt(now) else position
                val replacement =
                    old.copy(rate = rate, phase = old.phase + tick * (old.rate - rate))
                if (state == TransportState.PLAYING) captureFrontier(now)
                val nextGeneration = Math.incrementExact(generation)
                val changed =
                    timeline.voices.map { voice ->
                        if (voice.head.id == old.id)
                            voice.copy(head = replacement, phase = replacement.phase)
                        else voice
                    }
                runtimeHeads[old.id] = replacement
                timeline = Timeline(changed, now, tick, tempo)
                generation = nextGeneration
            }

            is Command.SetTempo -> {
                val value = config.tempo(command.bpm) // Validate before mutation.
                if (value == tempo) return
                if (state == TransportState.PLAYING) {
                    val tick = timeline.tickAt(now)
                    captureFrontier(now)
                    generation = Math.incrementExact(generation)
                    timeline = Timeline(timeline.voices, now, tick, value)
                }
                tempo = value
            }
        }
    }

    /** Capture the old bucket once before changing the mapping of musical time. */
    private fun captureFrontier(now: Long) {
        val past = timeline.due(cursors, now - 1)
        val boundary = timeline.plan(past.cursors, Math.addExact(now, 1), config.maxPlannedEvents)
        require(carry.size.toLong() + boundary.size <= config.maxPlannedEvents.toLong()) {
            "Planned event capacity exceeded"
        }
        val through = timeline.due(past.cursors, now)
        if (past.count > 0) {
            reconcileRequired = true
            earliestLate = minOf(earliestLate ?: past.firstNs!!, past.firstNs!!)
            heldCount = Math.addExact(heldCount, past.count)
            heldAttacks = Math.addExact(heldAttacks, past.attacks)
        }
        if (boundary.isNotEmpty() && carryStart == null) carryStart = timeline.desired(past.cursors)
        carry += boundary
        cursors = through.cursors
    }

    private fun normalizedHeads(value: Project): MutableMap<String, Head> {
        val phrases = value.phrases.associateBy { it.id }
        return value.heads
            .associate { head ->
                val length = Rational.of(phrases.getValue(head.phraseId).lengthTicks)
                val period = length * Rational.of(if (head.direction == Direction.PING) 2 else 1)
                head.id to
                    head.copy(
                        phase = head.phase - period * Rational.of((head.phase / period).floor())
                    )
            }
            .toMutableMap()
    }

    private fun resetTraversal(now: Long) {
        val reset =
            project.copy(
                heads = project.heads.map { it.copy(rate = runtimeHeads.getValue(it.id).rate) }
            )
        runtimeHeads = normalizedHeads(reset)
        timeline = Timeline(voices(reset), now, Rational.ZERO, tempo)
    }

    private fun preflight(start: Set<OwnerId>, plan: List<Occurrence>) {
        require(plan.size <= config.maxPlannedEvents) { "Planned event capacity exceeded" }
        val owners = start.toMutableSet()
        require(owners.size <= config.maxActiveOwners) { "Active owner capacity exceeded" }
        plan.forEach { event ->
            if (event.kind == Kind.OFF) owners.remove(event.voice.owner)
            else owners.add(event.voice.owner)
            require(owners.size <= config.maxActiveOwners) { "Active owner capacity exceeded" }
        }
    }

    private fun settle(now: Long) {
        // floor(exactNs) < now is historical. Keep the bucket at now executable.
        val past = timeline.due(cursors, now - 1)
        val planned =
            timeline.plan(
                past.cursors,
                Math.addExact(now, config.planningWindowNs),
                config.maxPlannedEvents,
            )
        val all = (carry + planned).sortedWith(occurrenceOrder)
        val boundary = all.filter { it.ns == now }
        if (reconcileRequired || past.count > 0) {
            val before = carryStart ?: timeline.desired(past.cursors)
            // Do not synthesize an attack for an unheard historical note whose first
            // boundary action is Off. Its next real On, if any, is still dispatched.
            val first = boundary.groupBy { it.voice.owner }.mapValues { it.value.first().kind }
            val desired = before.filterKeys { it in active || first[it] != Kind.OFF }
            preflight(desired.keys, all)
            val attacks = Math.addExact(heldAttacks, past.attacks)
            val boundaries = Math.addExact(heldCount, past.count)
            val missing = desired.keys.count { it !in active }.toLong()
            val earliest = listOfNotNull(earliestLate, past.firstNs).minOrNull()
            if (
                earliest != null &&
                    earliest < now &&
                    Math.subtractExact(now, earliest) > config.lateWarningNs
            ) {
                warnings = Math.incrementExact(warnings)
                log(now, "LATE", "Reconciled before current bucket; no historical attack burst")
            }
            val omittedNow = maxOf(0, attacks - missing)
            omitted = Math.addExact(omitted, omittedNow)
            reconciled = Math.addExact(reconciled, boundaries)
            if (boundaries > 0)
                log(now, "RECONCILED", "$boundaries boundaries; $omittedNow attacks omitted")
            cursors = past.cursors
            for (voice in active.values.filter { it.owner !in desired }.sortedBy { it.owner }) {
                if (!dispatch(voice, Kind.OFF, Rational.of(now), timeline.tickAt(now), now)) return
            }
            for (voice in desired.values.filter { it.owner !in active }.sortedBy { it.owner }) {
                if (
                    !dispatch(
                        voice,
                        Kind.ON,
                        Rational.of(now),
                        timeline.tickAt(now),
                        now,
                        reconstructed = true,
                    )
                )
                    return
            }
        } else {
            preflight(active.keys, all)
            cursors = past.cursors
        }
        // Exactly-due events retain rational order, including a real Off/On wrap
        // of the same owner. Marks captured before reanchoring cannot be replayed.
        for (event in boundary) {
            cursors[event.voice.owner] = maxOf(cursors.getValue(event.voice.owner), event.mark)
            if (!dispatch(event.voice, event.kind, event.exactNs, event.tick, now)) return
        }
        carry.clear()
        carryStart = null
        reconcileRequired = false
        heldCount = 0
        heldAttacks = 0
        earliestLate = null
        queue =
            timeline.plan(
                cursors,
                Math.addExact(now, config.planningWindowNs),
                config.maxPlannedEvents,
            )
    }

    private fun dispatch(
        voice: Voice,
        kind: Kind,
        exact: Rational,
        tick: Rational,
        now: Long,
        reconstructed: Boolean = false,
    ): Boolean {
        if (kind == Kind.OFF && voice.owner !in active || kind == Kind.ON && voice.owner in active)
            return true
        if (!emit(voice, kind, exact, tick, now, reconstructed)) {
            fault(now, "Uncertain sink delivery")
            return false
        }
        return true
    }

    private fun emit(
        voice: Voice,
        kind: Kind,
        exact: Rational,
        tick: Rational,
        now: Long,
        reconstructed: Boolean = false,
    ): Boolean {
        val deadline = exact.floorLong()
        check(deadline <= now) { "Future dispatch forbidden" }
        // Record ownership before On, remove before Off: uncertain Off is never retried blindly.
        if (kind == Kind.ON) active[voice.owner] = voice else active.remove(voice.owner)
        sequence = Math.incrementExact(sequence)
        val event =
            PlannedEvent(
                deadline,
                exact,
                tick,
                voice.head.routeId,
                voice.head.channel,
                voice.pitch,
                if (kind == Kind.ON) voice.note.velocity else 0,
                kind,
                voice.owner,
                generation,
                sequence,
                now,
                reconstructed,
            )
        if (intentSink != null) {
            // Admission is logical only. Route rejection must not release unrelated owners.
            // An unexpected internal exception still follows the global fault path.
            val admission =
                try {
                    intentSink.submit(event)
                } catch (e: Exception) {
                    log(now, "INTENT_INTERNAL_FAILURE", e.message ?: "Admission failed")
                    uncertain = true
                    return false
                }
            emitted = Math.incrementExact(emitted)
            if (admission is Admission.RouteRejected)
                log(
                    now,
                    "ROUTE_REJECTED",
                    "${event.routeId}: ${admission.reason}; record=${admission.recordId}",
                )
            return true
        }
        val result =
            try {
                sink!!.send(event)
            } catch (_: Exception) {
                Delivery.UNCERTAIN
            }
        emitted = Math.incrementExact(emitted)
        if (result == Delivery.UNCERTAIN) {
            uncertain = true
            log(now, "SINK_UNCERTAIN", "${voice.owner} $kind; no physical silence confirmed")
            return false
        }
        return true
    }

    private fun release(now: Long) {
        active.values
            .toList()
            .sortedBy { it.owner }
            .forEach { voice -> emit(voice, Kind.OFF, Rational.of(now), position, now) }
    }

    private fun clearPending() {
        queue = emptyList()
        carry.clear()
        carryStart = null
        reconcileRequired = false
        heldCount = 0
        heldAttacks = 0
        earliestLate = null
    }

    private fun fault(now: Long, detail: String) {
        if (state == TransportState.FAULT) return
        state = TransportState.FAULT
        generation = Math.incrementExact(generation)
        position = Rational.ZERO
        clearPending()
        cursors.clear()
        resetTraversal(now)
        log(now, "FAULT", detail)
        release(now) // Independent of a full musical queue; attempts each known owner once.
    }
}

private fun Rational.toDecimalText(): String =
    java.math
        .BigDecimal(numerator)
        .divide(java.math.BigDecimal(denominator))
        .stripTrailingZeros()
        .toPlainString()
