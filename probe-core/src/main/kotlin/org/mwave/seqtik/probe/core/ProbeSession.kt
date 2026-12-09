package org.mwave.seqtik.probe.core

/** Implementations run on the same serial worker as ProbeSession. */
interface MidiPort : AutoCloseable {
    fun send(bytes: ByteArray)

    fun flush()
}

data class ProbeEvent(val timeNs: Long, val route: String, val kind: String, val detail: String)

class EventJournal(
    private val capacity: Int = 200,
    private val clock: () -> Long = System::nanoTime,
) {
    init {
        require(capacity > 0)
    }

    private val events = ArrayDeque<ProbeEvent>()

    @Synchronized
    fun add(route: String, kind: String, detail: String) {
        if (events.size == capacity) events.removeFirst()
        events.addLast(ProbeEvent(clock(), route, kind, detail))
    }

    @Synchronized fun snapshot(): List<ProbeEvent> = events.toList()

    @Synchronized fun clear() = events.clear()
}

/** Invalidates asynchronous opens and delayed probe notes on route changes. */
class Generation {
    var current: Long = 0
        private set

    fun next(): Long = ++current

    fun accepts(token: Long): Boolean = token == current
}

object MidiBytes {
    fun noteOn(channel: Int, pitch: Int = 60, velocity: Int = 100): ByteArray {
        require(channel in 1..16 && pitch in 0..127 && velocity in 1..127)
        return byteArrayOf((0x90 + channel - 1).toByte(), pitch.toByte(), velocity.toByte())
    }

    fun noteOff(channel: Int, pitch: Int = 60): ByteArray {
        require(channel in 1..16 && pitch in 0..127)
        return byteArrayOf((0x80 + channel - 1).toByte(), pitch.toByte(), 0)
    }

    fun cc(channel: Int, controller: Int): ByteArray {
        require(channel in 1..16 && controller in 0..127)
        return byteArrayOf((0xb0 + channel - 1).toByte(), controller.toByte(), 0)
    }

    fun hex(bytes: ByteArray): String =
        bytes.joinToString(" ") { "%02X".format(it.toInt() and 255) }
}

/** One explicit route, channel and C4 at a time. No Android or UI dependency. */
class ProbeSession(private val journal: EventJournal) {
    private var port: MidiPort? = null
    var route: String = "—"
        private set

    var channel: Int = 1
        private set

    var active: Boolean = false
        private set

    var uncertain: Boolean = false
        private set

    val ready: Boolean
        get() = port != null && !uncertain

    fun attach(newPort: MidiPort, newRoute: String): Boolean {
        disconnect()
        port = newPort
        route = newRoute
        uncertain = false
        journal.add(route, "ESTADO", "Puerto abierto. Limpieza inicial del canal $channel")
        panic()
        return ready
    }

    fun channel(value: Int) {
        require(value in 1..16)
        if (value == channel) return
        if (port != null) {
            panic()
            if (uncertain) return
        }
        channel = value
        if (port != null && !uncertain) panic()
    }

    fun noteOn() {
        if (!ready) return
        if (active) noteOff()
        if (!ready) return
        // The receiver may consume some bytes even when send throws.
        active = true
        emit(MidiBytes.noteOn(channel), "Note On C4 · canal $channel")
    }

    fun noteOff() {
        if (!active) return
        if (emit(MidiBytes.noteOff(channel), "Note Off C4 · canal $channel")) active = false
    }

    fun panic() {
        if (port == null) {
            journal.add(route, "PANIC", "Sin puerto. Silencio físico sin confirmar")
            return
        }
        try {
            port?.flush()
        } catch (_: Exception) {
            uncertain = true
            journal.add(route, "ERROR", "Flush falló. Estado del receptor incierto")
        }
        noteOff()
        // Explicit new cleanup messages, never a retry of the failed packet.
        val results =
            listOf(64, 123, 120).map { emit(MidiBytes.cc(channel, it), "CC$it=0 · canal $channel") }
        if (results.all { it } && !uncertain) {
            active = false
            journal.add(route, "PANIC", "Limpieza emitida. Confirmar silencio en el instrumento")
        } else {
            journal.add(route, "PANIC", "Entrega incierta. Reconectar y comprobar el instrumento")
        }
    }

    fun disconnect(removed: Boolean = false) {
        if (port == null) return
        if (removed) {
            uncertain = true
            journal.add(
                route,
                "ERROR",
                "Enlace retirado. Limpieza no entregable; comprobar silencio local",
            )
        } else panic()
        try {
            port?.close()
        } catch (_: Exception) {
            journal.add(route, "ERROR", "Error al cerrar puerto")
        }
        port = null
        active = false
        journal.add(route, "ESTADO", "Puerto cerrado")
    }

    private fun emit(bytes: ByteArray, description: String): Boolean {
        val target = port ?: return false
        return try {
            target.send(bytes)
            journal.add(route, "TX", "$description · ${MidiBytes.hex(bytes)}")
            true
        } catch (_: Exception) {
            uncertain = true
            journal.add(route, "ERROR", "$description · entrega incierta; envío deshabilitado")
            false
        }
    }
}
