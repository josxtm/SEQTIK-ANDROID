package org.mwave.seqtik.probe.core

import org.junit.Assert.*
import org.junit.Test

class ProbeRegressionTest {
    private class Clock {
        var now = 0L
        private val pending = mutableListOf<Pair<Long, () -> Unit>>()

        fun schedule(delay: Long, action: () -> Unit) {
            pending += (now + delay) to action
        }

        fun advanceTo(time: Long) {
            while (true) {
                val next = pending.minByOrNull { it.first } ?: break
                if (next.first > time) break
                pending.remove(next)
                now = next.first
                next.second()
            }
            now = time
        }
    }

    private class Port : MidiPort {
        val messages = mutableListOf<String>()

        override fun send(bytes: ByteArray) {
            messages += MidiBytes.hex(bytes)
        }

        override fun flush() {}

        override fun close() {}
    }

    private fun sameChannelPreservesRelease(duration: Long) {
        val clock = Clock()
        val port = Port()
        val session = ProbeSession(EventJournal(clock = { clock.now * 1_000_000 }))
        session.attach(port, "USB test")
        port.messages.clear()
        val probe = TimedProbe(session, clock::schedule)
        probe.noteOn(duration)
        clock.advanceTo(100)
        probe.channel(1)
        clock.advanceTo(duration - 1)
        assertTrue(session.active)
        assertEquals(listOf("90 3C 64"), port.messages)
        clock.advanceTo(duration)
        assertFalse(session.active)
        clock.advanceTo(5000)
        assertEquals(listOf("90 3C 64", "80 3C 00"), port.messages)
    }

    @Test fun sameChannelKeepsShortProbeRelease() = sameChannelPreservesRelease(350)

    @Test fun sameChannelKeepsManualNoteWatchdog() = sameChannelPreservesRelease(2000)

    @Test
    fun channelChangeReleasesOldChannelAndDoesNotStopNewNote() {
        val clock = Clock()
        val port = Port()
        val session = ProbeSession(EventJournal())
        session.attach(port, "USB test")
        port.messages.clear()
        val probe = TimedProbe(session, clock::schedule)
        probe.noteOn(350)
        clock.advanceTo(100)
        probe.channel(2)
        assertTrue(port.messages.contains("80 3C 00"))
        probe.noteOn(2000)
        clock.advanceTo(350)
        assertTrue(session.active)
        assertFalse(port.messages.contains("81 3C 00"))
        clock.advanceTo(2100)
        assertEquals(1, port.messages.count { it == "80 3C 00" })
        assertEquals(1, port.messages.count { it == "81 3C 00" })
    }

    @Test
    fun panicInvalidatesPreviousReleaseWithoutAffectingNewNote() {
        val clock = Clock()
        val port = Port()
        val session = ProbeSession(EventJournal())
        session.attach(port, "USB test")
        port.messages.clear()
        val probe = TimedProbe(session, clock::schedule)
        probe.noteOn(350)
        clock.advanceTo(100)
        probe.panic()
        probe.noteOn(2000)
        clock.advanceTo(350)
        assertTrue(session.active)
        assertEquals(1, port.messages.count { it == "80 3C 00" })
        clock.advanceTo(2100)
        assertFalse(session.active)
        assertEquals(2, port.messages.count { it == "80 3C 00" })
    }

    @Test
    fun newScanAfterFullCatalogAcceptsNewPeripheralWithoutStaleRows() {
        val catalog = ScanCatalog<String>()
        repeat(30) { catalog.offer("old-$it", "old") }
        catalog.offer("overflow", "ignored")
        assertEquals(30, catalog.entries().size)
        catalog.beginScan()
        catalog.offer("new", "new peripheral")
        assertEquals(mapOf("new" to "new peripheral"), catalog.entries())
        assertNull(catalog["old-0"])
    }

    @Test
    fun selectedLinkIsSeparateFromCurrentResultsAndCapacity() {
        val catalog = ScanCatalog<String>()
        catalog.offer("connected", "link")
        catalog.retain("connected", "link")
        catalog.beginScan()
        repeat(30) { catalog.offer("new-$it", "new") }
        assertEquals("link", catalog["connected"])
        assertFalse(catalog.isCurrentResult("connected"))
        assertEquals(31, catalog.entries().size)
        catalog.release()
        assertNull(catalog["connected"])
        assertEquals(30, catalog.entries().size)
    }
}
