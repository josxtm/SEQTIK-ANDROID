package org.mwave.seqtik.capture

import org.junit.Assert.*
import org.junit.Test
import org.mwave.seqtik.editor.PhraseEditor

class MidiCaptureTest {
    private val source = InputLease("minilab", "session-a", 7, 2)
    private val old = InputLease("minilab", "session-a", 6, 2)

    @Test fun polyphonyAndZeroVelocityOffKeepTicksAndVelocity() {
        val c = MidiCapture(1)
        assertTrue(c.arm(source, 0))
        assertEquals(CaptureResult.RECORDED, c.accept(source, 5, 0x91, 60, 90))
        assertEquals(CaptureResult.RECORDED, c.accept(source, 10, 0x91, 64, 71))
        assertEquals(CaptureResult.RECORDED, c.accept(source, 20, 0x91, 60, 0))
        assertEquals(CaptureResult.RECORDED, c.accept(source, 30, 0x81, 64, 4))
        assertEquals(listOf(60,64), c.snapshot().notes.map { it.pitch })
        assertEquals(listOf(5L,10L), c.snapshot().notes.map { it.startTick })
        assertEquals(listOf(20L,30L), c.snapshot().notes.map { it.endTick })
        assertEquals(listOf(90,71), c.snapshot().notes.map { it.velocity })
    }

    @Test fun repeatedPitchPairsFifoWithoutLosingReattack() {
        val c = MidiCapture(1); assertTrue(c.arm(source, 0))
        c.accept(source, 1, 0x91, 60, 11); c.accept(source, 2, 0x91, 60, 22)
        c.accept(source, 3, 0x81, 60, 0); c.accept(source, 4, 0x81, 60, 0)
        assertEquals(listOf(1L to 3L, 2L to 4L), c.snapshot().notes.map { it.startTick to it.endTick })
        assertEquals(listOf(11,22), c.snapshot().notes.map { it.velocity })
    }

    @Test fun filtersOtherLeaseChannelAndNonNotesWithoutAdvancingClock() {
        val c = MidiCapture(1); assertTrue(c.arm(source, 0))
        assertEquals(CaptureResult.IGNORED, c.accept(old, 500, 0x91, 60, 90))
        assertEquals(CaptureResult.IGNORED, c.accept(source.copy(source="other"), 500, 0x91, 60, 90))
        assertEquals(CaptureResult.IGNORED, c.accept(source, 500, 0x90, 60, 90))
        assertEquals(CaptureResult.IGNORED, c.accept(source, 500, 0xB1, 7, 100))
        assertEquals(CaptureResult.IGNORED, c.accept(source, 500, 0xF8, 0, 0))
        assertEquals(CaptureResult.RECORDED, c.accept(source, 1, 0x91, 60, 90))
        assertFalse(c.finish(old, 2, CaptureEnd.DISCONNECT)); assertTrue(c.isArmed())
    }

    @Test fun endModesCloseAndDisarmWithoutAutoResume() {
        for (reason in listOf(CaptureEnd.STOP,CaptureEnd.PANIC,CaptureEnd.DISCONNECT,CaptureEnd.TIMEOUT)) {
            val c=MidiCapture(1); assertTrue(c.arm(source, 0));c.accept(source, 10, 0x91, 60, 90)
            assertTrue(c.finish(source,20,reason)); assertFalse(c.isArmed()); assertEquals(reason,c.endReason)
            assertEquals(20L,c.snapshot().notes.single().endTick)
            assertEquals(CaptureResult.IGNORED,c.accept(source,21,0x91,62,90));assertFalse(c.arm(source,21))
            val next=source.copy(generation=8);assertTrue(c.arm(next,21))
            assertEquals(CaptureResult.IGNORED,c.accept(source,22,0x81,60,0))
        }
    }

    @Test fun invalidBoundariesAndBadMidiNeverCreateIncompleteNotes() {
        val c=MidiCapture(1);assertTrue(c.arm(source,0));c.accept(source,10,0x91,60,100)
        assertEquals(CaptureResult.REJECTED,c.accept(source,9,0x81,60,0))
        assertEquals(CaptureResult.REJECTED,c.accept(source,11,0x91,128,20))
        assertEquals(CaptureResult.REJECTED,c.accept(source,PhraseEditor.BAR+1,0x81,60,0))
        assertFalse(c.finish(source,9,CaptureEnd.STOP));assertFalse(c.isArmed());assertTrue(c.snapshot().notes.isEmpty());assertEquals(1,c.discardedIncomplete)
        val d=MidiCapture(1);assertTrue(d.arm(source,0));d.accept(source,4,0x91,60,1);d.accept(source,4,0x81,60,0)
        assertTrue(d.snapshot().notes.isEmpty());assertEquals(1,d.discardedIncomplete)
        assertEquals(CaptureResult.REJECTED,d.accept(source,PhraseEditor.BAR,0x91,61,1))
    }

    @Test fun overflowDisarmsAndClosesWithoutExceedingEditorLimit() {
        val c=MidiCapture(1);assertTrue(c.arm(source,0))
        repeat(PhraseEditor.MAX_NOTES) { assertEquals(CaptureResult.RECORDED,c.accept(source,1,0x91,it%128,1)) }
        assertEquals(CaptureResult.DISARMED,c.accept(source,2,0x91,0,1));assertFalse(c.isArmed());assertEquals(CaptureEnd.OVERFLOW,c.endReason)
        val snapshot=c.snapshot();assertEquals(PhraseEditor.MAX_NOTES,snapshot.notes.size)
        assertEquals(PhraseEditor.MAX_NOTES,snapshot.notes.map { it.id }.toSet().size)
        assertTrue(snapshot.notes.all { it.endTick > it.startTick })
        assertEquals(snapshot,PhraseEditor("test",snapshot).snapshot())
    }

    @Test fun finalTickAndUnmatchedOffAreBounded() {
        val c=MidiCapture(1);assertTrue(c.arm(source,0))
        assertEquals(CaptureResult.IGNORED,c.accept(source,1,0x81,55,0))
        assertEquals(CaptureResult.RECORDED,c.accept(source,PhraseEditor.BAR-1,0x91,60,100))
        assertEquals(CaptureResult.RECORDED,c.accept(source,PhraseEditor.BAR,0x81,60,0))
        assertEquals(PhraseEditor.BAR,c.snapshot().notes.single().endTick)
        assertTrue(c.finish(source,PhraseEditor.BAR,CaptureEnd.STOP))
        assertTrue(c.snapshot().notes.all { it.endTick <= PhraseEditor.BAR && it.endTick > it.startTick })
    }

    @Test fun snapshotsDetachedAndInputValidation() {
        val c=MidiCapture(1);assertTrue(c.arm(source,0));c.accept(source,1,0x91,60,100);c.accept(source,2,0x81,60,0)
        val first=c.snapshot();c.accept(source,3,0x91,61,100);c.accept(source,4,0x81,61,0)
        assertEquals(1,first.notes.size);assertEquals(2,c.snapshot().notes.size)
        assertThrows(IllegalArgumentException::class.java) { MidiCapture(9) }
        assertThrows(IllegalArgumentException::class.java) { InputLease("", "s", 1, 1) }
    }
}
