package org.mwave.seqtik.router

import java.util.ArrayDeque

data class InputNote(val channel: Int, val pitch: Int, val velocity: Int, val on: Boolean)

/** Session-owned parser. No echo, SysEx storage or dependency on the truncated UI journal. */
class MidiInput(
    private val onNote: (InputNote) -> Unit,
    private val fragmentLimit: Int = 1024,
    private val queueLimit: Int = 64,
    private val sysexLimit: Int = 4096,
) {
    init {
        require(fragmentLimit in 1..1024 && queueLimit in 1..64 && sysexLimit in 1..4096)
    }

    private val queue = ArrayDeque<ByteArray>()
    @Volatile
    var generation = 0L
        private set

    @Volatile
    var ready = false
        private set

    @Volatile
    var reason = "DISARMED"
        private set

    private var status = 0
    private var data = ArrayList<Int>(2)
    private var sysex = false
    private var sysexBytes = 0

    @Synchronized
    fun recover(): Long {
        generation = Math.incrementExact(generation)
        queue.clear()
        reset()
        ready = true
        reason = "READY"
        return generation
    }

    @Synchronized
    fun invalidate(cause: String) {
        generation = Math.incrementExact(generation)
        ready = false
        reason = cause
        queue.clear()
        reset()
    }

    private fun reset() {
        status = 0
        data.clear()
        sysex = false
        sysexBytes = 0
    }

    @Synchronized
    fun offer(token: Long, bytes: ByteArray, offset: Int, count: Int): Boolean {
        if (token != generation || !ready) return false
        if (offset < 0 || count < 0 || offset > bytes.size || count > bytes.size - offset) {
            invalidate("INVALID_RANGE")
            return false
        }
        if (count > fragmentLimit || queue.size >= queueLimit) {
            invalidate("RX_OVERFLOW")
            return false
        }
        queue.add(bytes.copyOfRange(offset, offset + count))
        return true
    }

    /**
     * Caller supplies the original session token; stale scheduled drains cannot consume a new
     * queue.
     */
    @Synchronized
    fun drain(token: Long) {
        if (token != generation || !ready) return
        while (ready && token == generation && queue.isNotEmpty()) {
            val chunk = queue.removeFirst()
            for (raw in chunk) {
                if (!ready || token != generation) break
                accept(raw.toInt() and 255)
            }
        }
    }

    private fun accept(b: Int) {
        if (b >= 0xF8) return // Realtime can interrupt any message, including SysEx.
        if (sysex) {
            sysexBytes++
            if (sysexBytes > sysexLimit) {
                invalidate("SYSEX_LIMIT")
                return
            }
            if (b == 0xF7) {
                sysex = false
                status = 0
                data.clear()
                return
            }
            if (b < 0x80) return
            // A non-realtime status aborts the discarded SysEx and starts a fresh message.
            sysex = false
        }
        if (b >= 0x80) {
            data.clear()
            if (b >= 0xF0) {
                status = 0
                if (b == 0xF0) {
                    sysex = true
                    sysexBytes = 1
                }
                return
            }
            status = b
            return
        }
        if (status == 0) return
        data.add(b)
        val length = if (status and 0xF0 in listOf(0xC0, 0xD0)) 1 else 2
        if (data.size == length) {
            val kind = status and 0xF0
            if (kind == 0x80 || kind == 0x90)
                onNote(
                    InputNote((status and 15) + 1, data[0], data[1], kind == 0x90 && data[1] > 0)
                )
            data.clear()
        }
    }
}
