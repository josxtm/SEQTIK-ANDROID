package org.mwave.seqtik.multihead

import org.junit.Assert.*
import org.junit.Test
import org.mwave.seqtik.tik.*

class MultiheadTest {
    private val source = Phrase("p", 3840, listOf(Note("n", 0, 240, 60, 100)))
    private fun h(id: String) = HeadSettings(id, "route-$id")

    @Test fun fourHeadsShareSourceWithoutMutation() {
        val settings = listOf(h("a"), h("b").copy(transpose = 7), h("c").copy(rate = Rational.of(2)), h("d").copy(direction = Direction.REV))
        val p = Multihead.compile(source, settings)
        assertEquals(4, p.heads.size)
        assertEquals(4, p.phrases.map { it.id }.distinct().size)
        assertEquals(7, p.heads[1].transpose)
        assertEquals(Rational.of(2), p.heads[2].rate)
        assertEquals(Direction.REV, p.heads[3].direction)
        assertEquals(Note("n", 0, 240, 60, 100), source.notes.single())
        assertTrue(p.phrases.all { it.notes.single().id == "n" })
    }

    @Test fun soloAndMuteOnlyIncludeEligibleHeads() {
        val p = Multihead.compile(source, listOf(h("a"), h("b").copy(solo = true), h("c").copy(solo = true, mute = true), h("d").copy(enabled = false, solo = true)))
        assertEquals(listOf("b"), p.heads.map { it.id })
        val fallback = Multihead.compile(source, listOf(h("a"), h("b").copy(solo = true, mute = true)))
        assertEquals(listOf("a"), fallback.heads.map { it.id })
        assertTrue(Multihead.compile(source, listOf(h("a").copy(mute = true))).heads.isEmpty())
    }

    @Test fun gateAndLevelArePerHeadAndBounded() {
        val p = Multihead.compile(source, listOf(h("a").copy(gatePercent = 25, levelPercent = 50), h("b")))
        assertEquals(Note("n", 0, 60, 60, 50), p.phrases.first().notes.single())
        assertEquals(source.notes, p.phrases.last().notes)
        val tiny = Phrase("tiny", 1, listOf(Note("n", 0, 1, 0, 1)))
        assertEquals(tiny.notes, Multihead.compile(tiny, listOf(h("a").copy(gatePercent = 1, levelPercent = 1))).phrases.single().notes)
    }

    @Test fun invalidSettingsRejectedBeforeAnyProject() {
        assertThrows(IllegalArgumentException::class.java) { Multihead.compile(source, listOf(h("a"), h("a"))) }
        assertThrows(IllegalArgumentException::class.java) { Multihead.compile(source, (1..5).map { h(it.toString()) }) }
        assertThrows(IllegalArgumentException::class.java) { Multihead.compile(source, listOf(h("a").copy(channel = 17))) }
        assertThrows(IllegalArgumentException::class.java) { Multihead.compile(source, listOf(h("a").copy(rate = Rational.ZERO))) }
        assertThrows(IllegalArgumentException::class.java) { Multihead.compile(source, listOf(h("a").copy(gatePercent = 0))) }
    }

    @Test fun compiledProjectPlaysThroughExistingTikWithIndependentOwners() {
        var time = 0L
        val events = mutableListOf<PlannedEvent>()
        val project = Multihead.compile(source, listOf(h("a"), h("b").copy(transpose = 7, rate = Rational.of(2))))
        val engine = TikEngine(project, Clock { time }, EventSink { events.add(it); Delivery.CONFIRMED })
        assertTrue(engine.process(listOf(Request(1, Command.Play))).single().accepted)
        val attacks = events.filter { it.kind == Kind.ON }
        assertEquals(setOf(60, 67), attacks.map { it.pitch }.toSet())
        assertEquals(setOf("a", "b"), attacks.map { it.ownerId.headId }.toSet())
        time = 62_500_000
        engine.pump()
        assertTrue(events.any { it.kind == Kind.OFF && it.ownerId.headId == "b" })
        assertFalse(events.any { it.kind == Kind.OFF && it.ownerId.headId == "a" })
        time = 125_000_000
        engine.pump()
        assertTrue(events.any { it.kind == Kind.OFF && it.ownerId.headId == "a" })
    }
}
