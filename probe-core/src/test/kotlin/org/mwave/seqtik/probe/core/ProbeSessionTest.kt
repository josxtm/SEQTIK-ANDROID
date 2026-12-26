package org.mwave.seqtik.probe.core

import java.io.IOException
import org.junit.Assert.*
import org.junit.Test

class ProbeSessionTest {
    private class Port : MidiPort {
        val sent = mutableListOf<String>()
        var fail = false
        var closed = false

        override fun send(bytes: ByteArray) {
            if (fail) throw IOException("partial write")
            sent += MidiBytes.hex(bytes)
        }

        override fun flush() {}

        override fun close() {
            closed = true
        }
    }

    @Test
    fun channelEndpointsAndValidation() {
        assertEquals("90 3C 64", MidiBytes.hex(MidiBytes.noteOn(1)))
        assertEquals("9F 3C 64", MidiBytes.hex(MidiBytes.noteOn(16)))
        assertEquals("8F 3C 00", MidiBytes.hex(MidiBytes.noteOff(16)))
        for (channel in listOf(0, 17)) assertThrows(IllegalArgumentException::class.java) {
            MidiBytes.noteOn(channel)
        }
        assertThrows(IllegalArgumentException::class.java) { MidiBytes.noteOn(1, 128) }
        assertThrows(IllegalArgumentException::class.java) { MidiBytes.noteOn(1, velocity = 0) }
    }

    @Test
    fun changeChannelReleasesOldChannelBeforeNew() {
        val p = Port()
        val s = ProbeSession(EventJournal())
        s.attach(p, "USB A / 0")
        p.sent.clear()
        s.noteOn()
        s.channel(4)
        s.noteOn()
        assertEquals(
            listOf(
                "90 3C 64",
                "80 3C 00",
                "B0 40 00",
                "B0 7B 00",
                "B0 78 00",
                "B3 40 00",
                "B3 7B 00",
                "B3 78 00",
                "93 3C 64",
            ),
            p.sent,
        )
    }

    @Test
    fun routeReplacementCleansAndClosesPrevious() {
        val a = Port()
        val b = Port()
        val s = ProbeSession(EventJournal())
        s.attach(a, "A")
        s.noteOn()
        s.attach(b, "B")
        assertTrue(a.closed)
        assertTrue(a.sent.contains("80 3C 00"))
        assertFalse(s.active)
        assertEquals(listOf("B0 40 00", "B0 7B 00", "B0 78 00"), b.sent)
    }

    @Test
    fun panicIsRepeatableAndNeverAttacks() {
        val p = Port()
        val s = ProbeSession(EventJournal())
        s.attach(p, "A")
        s.noteOn()
        p.sent.clear()
        s.panic()
        s.panic()
        assertFalse(s.active)
        assertEquals(1, p.sent.count { it == "80 3C 00" })
        assertFalse(p.sent.any { it.startsWith("9") })
    }

    @Test
    fun failureDisablesAttacksUntilReconnection() {
        val p = Port()
        val s = ProbeSession(EventJournal())
        s.attach(p, "A")
        p.fail = true
        s.noteOn()
        assertTrue(s.uncertain)
        assertFalse(s.ready)
        p.fail = false
        p.sent.clear()
        s.noteOn()
        assertTrue(p.sent.isEmpty())
        val fresh = Port()
        s.attach(fresh, "A")
        assertTrue(s.ready)
        assertFalse(s.active)
    }

    @Test
    fun failedCleanupKeepsOriginalChannelForLaterOff() {
        val p = Port()
        val s = ProbeSession(EventJournal())
        s.attach(p, "A")
        s.noteOn()
        p.fail = true
        s.channel(9)
        assertEquals(1, s.channel)
        p.fail = false
        p.sent.clear()
        s.panic()
        assertEquals("80 3C 00", p.sent.first())
    }

    @Test
    fun removalDoesNotPretendToSendCleanup() {
        val j = EventJournal()
        val p = Port()
        val s = ProbeSession(j)
        s.attach(p, "A")
        s.noteOn()
        p.sent.clear()
        s.disconnect(removed = true)
        assertTrue(p.sent.isEmpty())
        assertTrue(p.closed)
        assertFalse(s.ready)
        assertTrue(j.snapshot().any { it.detail.contains("no entregable") })
    }

    @Test
    fun retriggerReleasesBeforeAttack() {
        val p = Port()
        val s = ProbeSession(EventJournal())
        s.attach(p, "A")
        p.sent.clear()
        s.noteOn()
        s.noteOn()
        s.noteOff()
        s.noteOff()
        assertEquals(listOf("90 3C 64", "80 3C 00", "90 3C 64", "80 3C 00"), p.sent)
    }

    @Test
    fun journalIsBoundedAndUsesInjectedClock() {
        var clock = 0L
        val j = EventJournal(2) { ++clock }
        repeat(3) { j.add("A", "TX", "$it") }
        assertEquals(listOf(2L, 3L), j.snapshot().map { it.timeNs })
        j.clear()
        assertTrue(j.snapshot().isEmpty())
    }

    @Test
    fun lateOpenAndDelayedNoteTokensAreInvalidated() {
        val g = Generation()
        val a = g.next()
        val b = g.next()
        assertFalse(g.accepts(a))
        assertTrue(g.accepts(b))
        g.next()
        assertFalse(g.accepts(b))
    }
}
