package org.mwave.seqtik.router

import org.junit.Assert.*
import org.junit.Test
import org.mwave.seqtik.multihead.HeadSettings
import org.mwave.seqtik.project.*
import org.mwave.seqtik.tik.Note
import org.mwave.seqtik.tik.Phrase

class LogicalRemapTest {
    private val a = RouteView("R1", "s1", 1, true, emptySet(), 0, false, 0, emptySet(), "DISARMED")
    private val b = a.copy(route = "R2", session = "s2")
    private val doc = ProjectDocument("p", "120", Phrase("phrase", 3840, listOf(Note("n", 0, 240, 60))),
        listOf(HeadSettings("A", "slot-1", 3), HeadSettings("B", "slot-1", 3, mute = true),
            HeadSettings("C", "slot-2", 3, enabled = false), HeadSettings("D", "", enabled = false)),
        listOf(LogicalRoute("slot-1", TransportHint.USB, InstrumentHint.FM1, 3),
            LogicalRoute("slot-2", TransportHint.BLE, InstrumentHint.TD3_MONO, 3, SavedMonoPolicy.LAST)))
    private val pick = SlotSelection("slot-1", "R1", "s1", 1, 3)

    @Test fun noChoiceNeverAutomaticallyMapsEvenWhenDestinationsExist() {
        val p = LogicalRemap.preview(doc, emptyList(), listOf(a,b))
        assertTrue(p.heads.all { it.route.isEmpty() })
        assertEquals(listOf("slot-1","slot-2"), p.unresolvedSlots)
        assertEquals(doc.phrase.notes, p.draft.notes)
        assertEquals(1, p.draft.bars)
    }

    @Test fun explicitChoicePreservesAllHeadsAndOnlyMapsChosenSlot() {
        val p = LogicalRemap.preview(doc, listOf(pick), listOf(a,b))
        assertEquals(listOf("R1","R1","",""), p.heads.map { it.route })
        assertEquals(doc.heads.map { it.copy(route = "") }, p.heads.map { it.copy(route = "") })
        assertEquals(listOf("slot-2"), p.unresolvedSlots)
        assertEquals(listOf(pick), p.selections)
        assertEquals("slot-1", doc.heads.first().route)
        // Restoring a choice is not rearming or Play permission.
        assertTrue(SmartRoute.inspect(p.heads, listOf(a,b), emptyList()).blocked)
    }

    @Test fun staleDisconnectedAndMissingLeasesReject() {
        for (views in listOf(emptyList(), listOf(a.copy(generation = 2)),
            listOf(a.copy(session = "new")), listOf(a.copy(connected = false)))) {
            assertThrows(IllegalArgumentException::class.java) { LogicalRemap.preview(doc, listOf(pick), views) }
        }
    }

    @Test fun unknownSlotWrongChannelAndDuplicateChoicesReject() {
        for (choices in listOf(listOf(pick.copy(slot = "slot-8")), listOf(pick.copy(channel = 2)),
            listOf(pick, pick), listOf(pick, pick.copy(slot = "slot-2")))) {
            assertThrows(IllegalArgumentException::class.java) { LogicalRemap.preview(doc, choices, listOf(a,b)) }
        }
    }

    @Test fun aliasedPhysicalSessionRejectsEvenIfAliasNotSelected() {
        assertThrows(IllegalArgumentException::class.java) {
            LogicalRemap.preview(doc, listOf(pick), listOf(a, a.copy(route = "alias")))
        }
    }

    @Test fun invalidDocumentCannotProducePreview() {
        assertThrows(IllegalArgumentException::class.java) {
            LogicalRemap.preview(doc.copy(tempoBpm = "0"), emptyList(), emptyList())
        }
    }
}
