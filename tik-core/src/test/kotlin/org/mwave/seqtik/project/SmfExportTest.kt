package org.mwave.seqtik.project

import java.io.ByteArrayInputStream
import javax.sound.midi.MetaMessage
import javax.sound.midi.MidiSystem
import javax.sound.midi.ShortMessage
import javax.sound.midi.Sequence
import javax.sound.midi.Track
import org.junit.Assert.*
import org.junit.Test

class SmfExportTest {
    private fun n(route: String = "r", channel: Int = 1, pitch: Int = 60, velocity: Int = 100, start: Long = 0, end: Long = 240) =
        RenderedNote(route, channel, pitch, velocity, start, end)

    private fun perf(notes: List<RenderedNote>, duration: Long = 3840) = FinitePerformance(duration, 500000, notes)
    private fun read(bytes: ByteArray) = MidiSystem.getSequence(ByteArrayInputStream(bytes))
    private data class Event(val tick: Long, val command: Int, val channel: Int, val pitch: Int, val velocity: Int)
    private fun events(track: Track): List<Event> = (0 until track.size()).mapNotNull { i ->
        val e = track.get(i)
        (e.message as? ShortMessage)?.let { Event(e.tick, it.command, it.channel + 1, it.data1, it.data2) }
    }
    private fun meta(track: Track, type: Int) = (0 until track.size()).map { track.get(it).message }
        .filterIsInstance<MetaMessage>().single { it.type == type }

    @Test fun independentReaderValidatesTypeTempoChannelsAndDuration() {
        val result = SmfExport.encode(perf(listOf(n("B", 16, 127, 127, 960, 1920), n("A", 1, 0, 1, 240, 480))))
        assertEquals(1, MidiSystem.getMidiFileFormat(ByteArrayInputStream(result.bytes)).type)
        val s = read(result.bytes)
        assertEquals(Sequence.PPQ, s.divisionType, 0f)
        assertEquals(960, s.resolution)
        assertEquals(3840L, s.tickLength)
        assertEquals(2_000_000L, s.microsecondLength)
        assertEquals(3, s.tracks.size)
        assertArrayEquals(byteArrayOf(7, 0xA1.toByte(), 0x20), meta(s.tracks[0], 0x51).data)
        assertArrayEquals(byteArrayOf(4, 2, 24, 8), meta(s.tracks[0], 0x58).data)
        assertEquals(listOf("A", "B"), result.trackRoutes)
        assertEquals(listOf(Event(240, 0x90, 1, 0, 1), Event(480, 0x80, 1, 0, 0)), events(s.tracks[1]))
        assertEquals(listOf(Event(960, 0x90, 16, 127, 127), Event(1920, 0x80, 16, 127, 0)), events(s.tracks[2]))
        assertTrue(s.tracks.all { it.ticks() == 3840L })
    }

    @Test fun overlappingOwnersKeepNoteUntilLastRelease() {
        val notes = listOf(n(start = 0, end = 240), n(start = 120, end = 480))
        val s = read(SmfExport.encode(perf(notes)).bytes)
        assertEquals(listOf(Event(0, 0x90, 1, 60, 100), Event(480, 0x80, 1, 60, 0)), events(s.tracks[1]))
    }

    @Test fun boundaryReattackUsesOffFirstAndCoincidentMaximumVelocity() {
        val notes = listOf(n(velocity = 20), n(velocity = 110), n(start = 240, end = 480, velocity = 70), n(pitch = 48, start = 240, end = 480))
        val s = read(SmfExport.encode(perf(notes)).bytes)
        val e = events(s.tracks[1])
        assertEquals(Event(0, 0x90, 1, 60, 110), e.first())
        assertEquals(listOf(0x80, 0x90, 0x90), e.filter { it.tick == 240L }.map { it.command })
        assertEquals(listOf(48, 60), e.filter { it.tick == 480L }.map { it.pitch })
    }

    @Test fun routesAndChannelsRemainIndependent() {
        val notes = listOf(n("A", 1), n("A", 2), n("B", 1, end = 480))
        val s = read(SmfExport.encode(perf(notes)).bytes)
        assertEquals(4, events(s.tracks[1]).size)
        assertEquals(2, events(s.tracks[2]).size)
        assertEquals(setOf(1, 2), events(s.tracks[1]).map { it.channel }.toSet())
    }

    @Test fun deterministicBytesAndNoPrivateRouteLabels() {
        val notes = listOf(n("private-device-alias", 1), n("other", 2, start = 256, end = 1024))
        val a = SmfExport.encode(perf(notes))
        val b = SmfExport.encode(perf(notes.reversed()))
        assertArrayEquals(a.bytes, b.bytes)
        assertFalse(a.bytes.toString(Charsets.ISO_8859_1).contains("private-device-alias"))
        assertEquals("Route 1", meta(read(a.bytes).tracks[1], 0x03).data.toString(Charsets.US_ASCII))
    }

    @Test fun silentPerformanceAndLargeDeltasHaveExactEnd() {
        val duration = SmfExport.MAX_DURATION
        val silent = read(SmfExport.encode(perf(emptyList(), duration)).bytes)
        assertEquals(1, silent.tracks.size)
        assertEquals(duration, silent.tickLength)
        val s = read(SmfExport.encode(perf(listOf(n(start = duration - 240, end = duration)), duration)).bytes)
        assertEquals(listOf(duration - 240, duration), events(s.tracks[1]).map { it.tick })
        assertEquals(duration, s.tickLength)
    }

    @Test fun invalidInputsRejectedBeforeEncoding() {
        val bad = listOf(n(channel = 0), n(pitch = 128), n(velocity = 0), n(start = -1), n(end = 0), n(end = 3841), n(route = " "))
        bad.forEach { assertThrows(IllegalArgumentException::class.java) { SmfExport.encode(perf(listOf(it))) } }
        assertThrows(IllegalArgumentException::class.java) { SmfExport.encode(perf(emptyList(), 0)) }
        assertThrows(IllegalArgumentException::class.java) { SmfExport.encode(perf(emptyList()).copy(tempoMicrosPerQuarter = 0)) }
        assertThrows(IllegalArgumentException::class.java) { SmfExport.encode(perf((1..9).map { n("r$it") })) }
        assertThrows(IllegalArgumentException::class.java) { SmfExport.encode(perf(List(65_537) { n() })) }
    }
}
