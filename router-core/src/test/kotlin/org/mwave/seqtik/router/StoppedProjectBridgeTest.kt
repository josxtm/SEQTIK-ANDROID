package org.mwave.seqtik.router

import org.junit.Assert.*
import org.junit.Test
import org.mwave.seqtik.editor.EditorDraft
import org.mwave.seqtik.multihead.HeadSettings
import org.mwave.seqtik.tik.*

class StoppedProjectBridgeTest {
    private val source = EditorDraft(1, listOf(Note("n", 0, 240, 60, 90)))
    private val settings = listOf(HeadSettings("a", "A", 2), HeadSettings("b", "B", 8, transpose = 7))
    private fun route(id: String, channel: Int) = RouteView(
        route = id, session = "session-$id", generation = 1L, connected = true,
        armed = setOf(channel), queued = 0, inFlight = false, pendingCleanup = 0,
        possible = emptySet(), reason = "",
    )
    private val routes = listOf(route("A", 2), route("B", 8))

    private class Run {
        var time = 0L
        val events = mutableListOf<PlannedEvent>()
        val engine = TikEngine(
            Project(listOf(Phrase("old", 3840, listOf(Note("old", 0, 240, 40)))),
                listOf(Head("old", "old", "A", 2))),
            Clock { time }, EventSink { events += it; Delivery.CONFIRMED },
        )
    }

    private fun ready(draft: EditorDraft = source, heads: List<HeadSettings> = settings) =
        (StoppedProjectBridge.prepare(draft, heads, routes, 10) as StoppedProjectBridge.Preparation.Ready).value

    @Test fun explicitApplyIsSilentAndPlayUsesTheEditorOnTwoRoutes() {
        val run = Run()
        val p = ready()
        assertTrue(StoppedProjectBridge.apply(p, run.engine, routes, 10) is StoppedProjectBridge.Application.Applied)
        assertTrue(run.events.isEmpty())
        assertEquals(TransportState.STOPPED, run.engine.snapshot().state)
        assertNull(StoppedProjectBridge.checkRoutes(p, routes, 10))
        assertTrue(run.engine.process(listOf(Request(1, Command.Play))).single().accepted)
        val attacks = run.events.filter { it.kind == Kind.ON }
        assertEquals(setOf(Triple("A", 2, 60), Triple("B", 8, 67)), attacks.map { Triple(it.routeId, it.channel, it.pitch) }.toSet())
        assertEquals(2, attacks.size)
        assertTrue(attacks.all { it.velocity == 90 && it.ownerId.noteId == "n" })
        run.engine.process(listOf(Request(2, Command.Stop)))
        assertEquals(2, run.events.count { it.kind == Kind.OFF })
        assertTrue(run.engine.snapshot().activeOwners.isEmpty())
    }

    @Test fun staleRouteOrRevisionRejectsWithoutReplacingOldProject() {
        val run = Run()
        val p = ready()
        val changes = listOf(
            routes.drop(1),
            listOf(routes[0], routes[1].copy(generation = 2L)),
            listOf(routes[0], routes[1].copy(session = "different")),
            listOf(routes[0], routes[1].copy(connected = false)),
            listOf(routes[0], routes[1].copy(armed = emptySet())),
            listOf(routes[0], routes[1].copy(queued = 1)),
            listOf(routes[0], routes[1].copy(inFlight = true)),
            listOf(routes[0], routes[1].copy(pendingCleanup = 1)),
        )
        changes.forEach {
            assertTrue(StoppedProjectBridge.apply(p, run.engine, it, 10) is StoppedProjectBridge.Application.Rejected)
        }
        assertEquals("STALE_REVISION", StoppedProjectBridge.checkRoutes(p, routes, 11))
        assertTrue(StoppedProjectBridge.apply(p, run.engine, routes, 11) is StoppedProjectBridge.Application.Rejected)
        assertTrue(run.events.isEmpty())
        assertEquals(listOf("old"), run.engine.snapshot().heads.map { it.id })
        run.engine.process(listOf(Request(1, Command.Play)))
        assertEquals(40, run.events.single().pitch)
    }

    @Test fun playingAndPausedRejectWithoutSendingOrChangingProject() {
        val run = Run()
        val p = ready()
        run.engine.process(listOf(Request(1, Command.Play)))
        val playing = run.events.toList()
        assertTrue(StoppedProjectBridge.apply(p, run.engine, routes, 10) is StoppedProjectBridge.Application.Rejected)
        assertEquals(playing, run.events)
        run.engine.process(listOf(Request(2, Command.Pause)))
        val paused = run.events.toList()
        assertTrue(StoppedProjectBridge.apply(p, run.engine, routes, 10) is StoppedProjectBridge.Application.Rejected)
        assertEquals(paused, run.events)
        assertEquals(listOf("old"), run.engine.snapshot().heads.map { it.id })
    }

    @Test fun invalidDraftAllMutedMissingRouteAndCapacityRejected() {
        val bad = source.copy(bars = 0)
        assertTrue(StoppedProjectBridge.prepare(bad, settings, routes, 10) is StoppedProjectBridge.Preparation.Rejected)
        assertTrue(StoppedProjectBridge.prepare(source, settings.map { it.copy(mute = true) }, routes, 10) is StoppedProjectBridge.Preparation.Rejected)
        assertTrue(StoppedProjectBridge.prepare(source, settings, routes.drop(1), 10) is StoppedProjectBridge.Preparation.Rejected)
        val crowded = EditorDraft(1, List(513) { Note("n$it", 0, 240, 60) })
        val result = StoppedProjectBridge.prepare(crowded, settings, routes, 10) as StoppedProjectBridge.Preparation.Rejected
        assertTrue(result.reason.startsWith("OWNER_LIMIT"))
    }

    @Test fun sourceChangesAfterPreparationDoNotChangeAppliedSnapshot() {
        val notes = mutableListOf(Note("x", 0, 240, 61))
        val heads = settings.toMutableList()
        val p = ready(EditorDraft(1, notes), heads)
        notes.clear()
        heads.clear()
        val run = Run()
        assertTrue(StoppedProjectBridge.apply(p, run.engine, routes, 10) is StoppedProjectBridge.Application.Applied)
        run.engine.process(listOf(Request(1, Command.Play)))
        assertEquals(setOf(61, 68), run.events.map { it.pitch }.toSet())
    }

    @Test fun omissionsAreReportedAndPrePlayRechecksRoute() {
        val p = ready(EditorDraft(1, listOf(Note("high", 0, 240, 127))))
        assertEquals(listOf(OwnerId("b", "high")), p.omissions.map { it.owner })
        val run = Run()
        val applied = StoppedProjectBridge.apply(p, run.engine, routes, 10) as StoppedProjectBridge.Application.Applied
        assertEquals(p.omissions, applied.omissions)
        assertEquals("ROUTE_NOT_READY", StoppedProjectBridge.checkRoutes(p, listOf(routes[0], routes[1].copy(armed = emptySet())), 10))
        assertTrue(run.events.isEmpty())
    }
}
