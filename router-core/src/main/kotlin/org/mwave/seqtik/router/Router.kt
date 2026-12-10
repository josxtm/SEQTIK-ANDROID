package org.mwave.seqtik.router

import org.mwave.seqtik.tik.*

interface OutputPort : AutoCloseable {
    fun send(bytes: ByteArray)
}

/** Attempt every resource once; a later successful close cannot erase an earlier failure. */
fun closeResourcesChecked(vararg resources: AutoCloseable?) {
    var failure: Exception? = null
    resources.forEach { resource ->
        try {
            resource?.close()
        } catch (e: Exception) {
            val previous = failure
            if (previous == null) failure = e
            else if (previous !== e) previous.addSuppressed(e)
        }
    }
    failure?.let { throw it }
}

data class RouterLimits(
    val ports: Int = 8,
    val queued: Int = 256,
    val owners: Int = 1024,
    val watchdogNs: Long = 250_000_000,
    val traceEntries: Int = 8192,
) {
    init {
        require(
            ports in 1..8 &&
                queued in 1..256 &&
                owners in 1..1024 &&
                watchdogNs > 0 &&
                traceEntries > 0
        )
    }
}

data class PhysicalKey(val channel: Int, val pitch: Int)

data class ProducerOwner(val producer: String, val id: String)

data class Intent(
    val route: String,
    val owner: ProducerOwner,
    val kind: Kind,
    val channel: Int,
    val pitch: Int,
    val velocity: Int = 100,
    val logicalNs: Long = 0,
    val exactNs: String = "$logicalNs",
    val musicalGeneration: Long = 0,
    val reconstructed: Boolean = false,
) {
    init {
        require(channel in 1..16 && pitch in 0..127 && velocity in 1..127 && route.isNotBlank())
    }

    val key
        get() = PhysicalKey(channel, pitch)
}

data class RouteView(
    val route: String,
    val session: String,
    val generation: Long,
    val connected: Boolean,
    val armed: Set<Int>,
    val queued: Int,
    val inFlight: Boolean,
    val pendingCleanup: Int,
    val possible: Set<PhysicalKey>,
    val reason: String,
)

data class Trace(
    val record: Long,
    val session: String,
    val generation: Long,
    val epoch: Long,
    val route: String,
    val producer: String,
    val owner: String,
    val channel: Int,
    val pitch: Int,
    val kind: String,
    val musicalGeneration: Long,
    val logicalNs: Long,
    val exactNs: String,
    val observedNs: Long,
    val stage: String,
    val outcome: String,
    val reason: String,
)

/**
 * State mutations are bounded under one short monitor; all I/O is outside it. Writers are
 * independent per physical port. Tests can drive reserve/perform explicitly.
 */
class MidiRouter(
    private val clock: Clock,
    private val limits: RouterLimits = RouterLimits(),
    private val automatic: Boolean = true,
) : IntentSink, AutoCloseable {
    private val lock = Object()
    private var record = 0L
    private var generation = 0L
    private var closed = false
    private val endpoints = linkedMapOf<String, Endpoint>()
    private val routes = linkedMapOf<String, Endpoint>()
    private val blockedProducers = mutableSetOf<String>()
    private val trace = ArrayDeque<Trace>()

    private data class Pending(val id: Long, val intent: Intent, val epoch: Long)

    private class Endpoint(
        val id: String,
        val port: OutputPort,
        val generation: Long,
        val exclusive: Set<Int>,
        val onClosed: () -> Unit,
        val onCloseUncertain: () -> Unit,
    ) {
        var connected = true
        var retiring = false
        var finished = false
        var closeUncertain = false
        var controllerUncertain = false
        var epoch = 0L
        var reason = "READY_DISARMED"
        val armed = mutableSetOf<Int>()
        val requireFresh = mutableSetOf<Int>()
        val resumeOwners = linkedMapOf<ProducerOwner, PhysicalKey>()
        val queue = ArrayDeque<Pending>()
        val owners = linkedMapOf<ProducerOwner, Intent>()
        val possible = linkedSetOf<PhysicalKey>()
        val cleanup = linkedSetOf<PhysicalKey>()
        val cleanupTried = mutableSetOf<PhysicalKey>()
        val cc = linkedSetOf<Pair<Int, Int>>()
        var flight: Attempt? = null
    }

    class Attempt
    internal constructor(
        internal val sessionId: String,
        internal val pendingId: Long,
        internal val intent: Intent,
        internal val epoch: Long,
        internal val link: Long,
        internal val cleanup: Boolean,
        internal val controller: Int?,
        internal val reservedNs: Long,
    ) {
        internal var entered = false
        internal var completed = false
        internal var timedOut = false
    }

    private fun next() = Math.incrementExact(record).also { record = it }

    private fun log(
        e: Endpoint?,
        p: Pending,
        stage: String,
        outcome: String = "",
        reason: String = "",
    ) {
        val i = p.intent
        if (trace.size == limits.traceEntries) trace.removeFirst()
        trace.addLast(
            Trace(
                p.id,
                e?.id ?: "",
                e?.generation ?: 0,
                p.epoch,
                i.route,
                i.owner.producer,
                i.owner.id,
                i.channel,
                i.pitch,
                i.kind.name,
                i.musicalGeneration,
                i.logicalNs,
                i.exactNs,
                clock.nowNs(),
                stage,
                outcome,
                reason,
            )
        )
    }

    fun traces(): List<Trace> = synchronized(lock) { trace.toList() }

    /**
     * physicalId must represent the actual open session/port, not a BLE name. Duplicate opens
     * rejected.
     */
    fun attach(
        route: String,
        physicalId: String,
        port: OutputPort,
        exclusiveChannels: Set<Int> = emptySet(),
        onCloseUncertain: () -> Unit = {},
        onClosed: () -> Unit = {},
    ): Long {
        val e =
            synchronized(lock) {
                require(!closed && route.isNotBlank() && physicalId.isNotBlank())
                require(route !in routes && physicalId !in endpoints) {
                    "Duplicate route/physical port; use alias"
                }
                require(endpoints.size < limits.ports) { "Port capacity, including quarantine" }
                require(exclusiveChannels.all { it in 1..16 })
                generation = Math.incrementExact(generation)
                Endpoint(physicalId, port, generation, exclusiveChannels.toSet(), onClosed, onCloseUncertain).also {
                    endpoints[physicalId] = it
                    routes[route] = it
                }
            }
        if (automatic)
            Thread({ writer(e) }, "SEQTIK-TX-${e.generation}").apply {
                isDaemon = true
                start()
            }
        return e.generation
    }

    fun alias(route: String, existing: String) =
        synchronized(lock) {
            require(route.isNotBlank() && route !in routes)
            routes[route] = requireNotNull(routes[existing])
        }

    fun rearm(route: String, channels: Set<Int> = (1..16).toSet()): Boolean =
        synchronized(lock) {
            require(channels.all { it in 1..16 })
            val e = routes[route] ?: return@synchronized false
            if (
                !e.connected ||
                    e.retiring ||
                    e.controllerUncertain ||
                    e.flight != null ||
                    e.cleanup.isNotEmpty() ||
                    e.cc.isNotEmpty() ||
                    e.possible.any {
                        it.channel in channels && e.owners.values.none { i -> i.key == it }
                    }
            )
                return@synchronized false
            e.armed.addAll(channels)
            e.reason = "ARMED"
            true
        }

    override fun submit(event: PlannedEvent): Admission =
        submit(
            Intent(
                event.routeId,
                ProducerOwner("tik", "${event.ownerId.headId}/${event.ownerId.noteId}"),
                event.kind,
                event.channel,
                event.pitch,
                if (event.kind == Kind.ON) event.velocity else 100,
                event.absoluteNs,
                event.exactNs.toString(),
                event.generationId,
                event.reconstructed,
            )
        )

    fun submit(intent: Intent): Admission =
        synchronized(lock) {
            val e = routes[intent.route]
            val p = Pending(next(), intent, e?.epoch ?: 0)
            val rejection =
                when {
                    closed || e == null -> "NO_ROUTE"
                    !e.connected || e.retiring -> "NO_LINK"
                    intent.channel !in e.armed -> "DISARMED"
                    intent.owner.producer in blockedProducers -> "TRANSPORT_STOPPED"
                    intent.reconstructed &&
                        intent.channel in e.requireFresh &&
                        e.resumeOwners[intent.owner] != intent.key -> "WAIT_FRESH_ATTACK"
                    e.cleanup.any { it.channel == intent.channel } -> "CLEANUP_PENDING"
                    else -> null
                }
            if (rejection != null) {
                log(e, p, "ADMISSION", "NOT_ATTEMPTED", rejection)
                return@synchronized Admission.RouteRejected(p.id, p.epoch, rejection)
            }
            e!!
            if (e.queue.size >= limits.queued) {
                invalidate(e, (1..16).toSet(), null, "QUEUE_FULL", true)
                log(e, p, "ADMISSION", "NOT_ATTEMPTED", "QUEUE_FULL")
                lock.notifyAll()
                return@synchronized Admission.RouteRejected(p.id, e.epoch, "QUEUE_FULL")
            }
            // Project each prefix with the same physical-key arbitration as reservation.
            val projected = e.owners.toMutableMap()
            val continuities = e.resumeOwners.toMutableMap()
            val exceeds = (e.queue.asSequence().map { it.intent } + sequenceOf(intent)).any {
                arbitrate(projected, continuities, it) == "OWNER_LIMIT"
            }
            if (exceeds) {
                invalidate(e, (1..16).toSet(), null, "OWNER_LIMIT", true)
                log(e, p, "ADMISSION", "NOT_ATTEMPTED", "OWNER_LIMIT")
                lock.notifyAll()
                return@synchronized Admission.RouteRejected(p.id, e.epoch, "OWNER_LIMIT")
            }
            e.queue.addLast(p)
            log(
                e,
                p,
                "ADMISSION",
                "RECORDED",
                if (intent.reconstructed) "RECONSTRUCTED" else "FRESH",
            )
            lock.notifyAll()
            Admission.Recorded(p.id, e.epoch)
        }

    // Null means a physical send is needed. Other results never touch the port.
    // Live owners are also present in continuities; paused owners reserve their slot.
    private fun arbitrate(
        owners: MutableMap<ProducerOwner, Intent>,
        continuities: MutableMap<ProducerOwner, PhysicalKey>,
        i: Intent,
    ): String? {
        val owned = owners[i.owner]
        if (i.kind == Kind.ON) {
            if (owned != null) return "DUPLICATE_OWNER"
            if (i.owner !in continuities && continuities.size >= limits.owners)
                return "OWNER_LIMIT"
            val sounding = owners.values.any { it.key == i.key }
            owners[i.owner] = i
            continuities[i.owner] = i.key
            return if (sounding) "SHARED_OWNER" else null
        }
        val key = owned?.key ?: continuities[i.owner]
        if (key != null && key != i.key) return "OWNER_KEY_MISMATCH"
        owners.remove(i.owner)
        continuities.remove(i.owner)
        return if (owned == null || owners.values.any { it.key == i.key }) "NO_LAST_OWNER" else null
    }

    private fun cleanup(e: Endpoint) {
        e.possible
            .filter { key -> e.owners.values.none { it.key == key } && key !in e.cleanupTried }
            .forEach { e.cleanup.add(it) }
    }

    private fun invalidate(
        e: Endpoint,
        channels: Set<Int>,
        producer: String?,
        reason: String,
        disarm: Boolean,
    ) {
        e.epoch = Math.incrementExact(e.epoch)
        if (!e.closeUncertain) e.reason = reason
        if (disarm) {
            e.armed.removeAll(channels)
            e.requireFresh.addAll(channels)
            e.resumeOwners.entries.removeAll { it.value.channel in channels }
        }
        val discarded =
            e.queue.filter {
                it.intent.channel in channels &&
                    (producer == null || it.intent.owner.producer == producer)
            }
        e.queue.removeAll(discarded.toSet())
        discarded.forEach { log(e, it, "INVALIDATED", "NOT_ATTEMPTED", reason) }
        e.owners.entries.removeAll {
            it.value.channel in channels && (producer == null || it.key.producer == producer)
        }
        cleanup(e)
    }

    fun panic(route: String, channels: Set<Int> = (1..16).toSet()) =
        synchronized(lock) {
            require(channels.all { it in 1..16 })
            val e = routes[route] ?: return@synchronized
            invalidate(e, channels, null, "PANIC", true)
            // Shared channels never receive broad controller resets.
            channels.intersect(e.exclusive).forEach { c ->
                listOf(64, 123, 120).forEach { e.cc.add(c to it) }
            }
            lock.notifyAll()
        }

    fun panicAll() =
        synchronized(lock) {
            endpoints.values.forEach { e ->
                invalidate(e, (1..16).toSet(), null, "GLOBAL_PANIC", true)
                e.exclusive.forEach { c -> listOf(64, 123, 120).forEach { e.cc.add(c to it) } }
            }
            lock.notifyAll()
        }

    /** Scope only this producer; independent owners and queued intentions survive. */
    fun stopProducer(producer: String = "tik", preserveResume: Boolean = false) =
        synchronized(lock) {
            blockedProducers.add(producer)
            endpoints.values.forEach {
                if (!preserveResume)
                    it.resumeOwners.keys.removeAll { owner -> owner.producer == producer }
                invalidate(it, (1..16).toSet(), producer, "TRANSPORT_STOP", false)
            }
            lock.notifyAll()
        }

    fun playProducer(producer: String = "tik") =
        synchronized(lock) {
            blockedProducers.remove(producer)
            Unit
        }

    fun lost(route: String) =
        synchronized(lock) {
            val e = routes[route] ?: return@synchronized
            e.connected = false
            invalidate(e, (1..16).toSet(), null, "DESTINATION_UNVERIFIABLE", true)
            lock.notifyAll()
        }

    fun watchdog() =
        synchronized(lock) {
            endpoints.values.forEach { e ->
                e.flight?.let { f ->
                    if (!f.timedOut && clock.nowNs() - f.reservedNs >= limits.watchdogNs) {
                        f.timedOut = true
                        invalidate(e, (1..16).toSet(), null, "SEND_TIMEOUT", true)
                        log(
                            e,
                            Pending(f.pendingId, f.intent, f.epoch),
                            "WATCHDOG",
                            "UNCERTAIN",
                            "I/O not cancelled",
                        )
                    }
                }
            }
            lock.notifyAll()
        }

    fun snapshot(): List<RouteView> =
        synchronized(lock) {
            routes.map { (r, e) ->
                RouteView(
                    r,
                    e.id,
                    e.generation,
                    e.connected,
                    e.armed.toSet(),
                    e.queue.size,
                    e.flight != null,
                    e.cleanup.size + e.cc.size,
                    e.possible.toSet(),
                    e.reason,
                )
            }
        }

    /** Reservation is the linearization point. No I/O happens under the monitor. */
    fun reserve(route: String): Attempt? =
        synchronized(lock) { routes[route]?.let { reserveEndpoint(it) } }

    private fun reserveEndpoint(e: Endpoint): Attempt? {
        if (e.flight != null || !e.connected) return null
        val pending: Pending
        var cleaning = false
        var cc: Int? = null
        if (e.cleanup.isNotEmpty()) {
            val key = e.cleanup.first()
            e.cleanup.remove(key)
            e.cleanupTried.add(key)
            cleaning = true
            pending =
                Pending(
                    next(),
                    Intent(
                        e.id,
                        ProducerOwner("cleanup", "${key.channel}/${key.pitch}"),
                        Kind.OFF,
                        key.channel,
                        key.pitch,
                        logicalNs = clock.nowNs(),
                    ),
                    e.epoch,
                )
        } else if (e.cc.isNotEmpty()) {
            val key = e.cc.first()
            e.cc.remove(key)
            cleaning = true
            cc = key.second
            pending =
                Pending(
                    next(),
                    Intent(
                        e.id,
                        ProducerOwner("cleanup", "CC${key.second}"),
                        Kind.OFF,
                        key.first,
                        0,
                        logicalNs = clock.nowNs(),
                    ),
                    e.epoch,
                )
        } else {
            while (true) {
                val p = e.queue.removeFirstOrNull() ?: return null
                val i = p.intent
                // Controls remove only affected pending intents; unaffected producers survive epoch
                // changes.
                if (i.channel !in e.armed || i.owner.producer in blockedProducers) {
                    log(e, p, "FILTERED", "NOT_ATTEMPTED", "DISARMED")
                    continue
                }
                val result = arbitrate(e.owners, e.resumeOwners, i)
                if (result != null) {
                    log(e, p, "ARBITRATION", "NOT_ATTEMPTED", result)
                    if (result == "OWNER_LIMIT") {
                        // Defensive guard after control changes; drain reserved cleanup first.
                        invalidate(e, (1..16).toSet(), null, result, true)
                        return reserveEndpoint(e)
                    }
                    continue
                }
                pending = p
                break
            }
        }
        val i = pending.intent
        val f =
            Attempt(e.id, pending.id, i, pending.epoch, e.generation, cleaning, cc, clock.nowNs())
        e.flight = f
        if (i.kind == Kind.ON) e.possible.add(i.key)
        log(e, pending, "RESERVED", reason = if (cleaning) "CLEANUP" else "MUSICAL")
        return f
    }

    fun perform(attempt: Attempt) {
        val e =
            synchronized(lock) {
                val e = requireNotNull(endpoints[attempt.sessionId])
                check(e.flight === attempt && !attempt.entered)
                attempt.entered = true
                if (!e.connected) {
                    finish(e, attempt, false, false)
                    return
                }
                log(e, Pending(attempt.pendingId, attempt.intent, attempt.epoch), "PORT_ENTER")
                e
            }
        val i = attempt.intent
        val bytes =
            if (attempt.controller != null)
                byteArrayOf((0xB0 + i.channel - 1).toByte(), attempt.controller.toByte(), 0)
            else
                byteArrayOf(
                    ((if (i.kind == Kind.ON) 0x90 else 0x80) + i.channel - 1).toByte(),
                    i.pitch.toByte(),
                    (if (i.kind == Kind.ON) i.velocity else 0).toByte(),
                )
        val ok =
            try {
                e.port.send(bytes)
                true
            } catch (_: Exception) {
                false
            }
        synchronized(lock) { finish(e, attempt, ok, true) }
    }

    private fun finish(e: Endpoint, f: Attempt, ok: Boolean, attempted: Boolean) {
        check(e.flight === f && !f.completed)
        f.completed = true
        log(
            e,
            Pending(f.pendingId, f.intent, f.epoch),
            "PORT_RESULT",
            if (!attempted) "NOT_ATTEMPTED" else if (ok) "FRAMEWORK_RETURNED" else "UNCERTAIN",
            if (f.timedOut) "LATE_RESULT_ORIGINAL_GENERATION" else "",
        )
        e.flight = null
        if (!attempted && f.intent.kind == Kind.ON) {
            e.possible.remove(f.intent.key)
            e.cleanup.remove(f.intent.key)
        }
        if (ok && f.intent.kind == Kind.OFF && f.controller == null) {
            e.possible.remove(f.intent.key)
            e.cleanup.remove(f.intent.key)
            e.cleanupTried.remove(f.intent.key)
        }
        if (!ok && attempted && f.controller != null) e.controllerUncertain = true
        if (!ok && attempted) invalidate(e, (1..16).toSet(), null, "SEND_UNCERTAIN", true)
        // If On was in flight during a control, its key must remain until cleanup.
        cleanup(e)
        lock.notifyAll()
    }

    private fun writer(e: Endpoint) {
        while (true) {
            val f =
                synchronized(lock) {
                    var f = reserveEndpoint(e)
                    while (f == null && !e.retiring) {
                        lock.wait()
                        f = reserveEndpoint(e)
                    }
                    f
                }
            if (f == null) break
            perform(f)
        }
        val clean =
            try {
                e.port.close()
                true
            } catch (_: Exception) {
                false
            }
        synchronized(lock) {
            e.connected = false
            e.finished = clean
            e.closeUncertain = !clean
            if (!clean) e.reason = "CLOSE_UNCERTAIN"
            lock.notifyAll()
        }
        if (clean) e.onClosed() else e.onCloseUncertain()
    }

    fun detach(route: String) =
        synchronized(lock) {
            val e = routes[route] ?: return@synchronized
            invalidate(e, (1..16).toSet(), null, "DETACH", true)
            e.retiring = true
            lock.notifyAll()
        }

    /** Only a completed, clean session can be removed; quarantined sessions retain their slot. */
    fun forget(route: String): Boolean =
        synchronized(lock) {
            val e = routes[route] ?: return@synchronized true
            if (!e.finished || e.closeUncertain || e.flight != null || e.possible.isNotEmpty() || e.controllerUncertain)
                return@synchronized false
            routes.entries.removeAll { it.value === e }
            endpoints.remove(e.id)
            true
        }

    override fun close() =
        synchronized(lock) {
            if (closed) return@synchronized
            closed = true
            endpoints.values.forEach { e ->
                invalidate(e, (1..16).toSet(), null, "CLOSED", true)
                e.retiring = true
            }
            lock.notifyAll()
        }
}
