package org.mwave.seqtik.router

import org.junit.Assert.*
import org.junit.Test
import org.mwave.seqtik.multihead.HeadSettings

class SmartRouteTest {
    private fun view(route: String = "A", session: String = "port-$route", generation: Long = 1L) =
        RouteView(route, session, generation, true, setOf(1, 2), 0, false, 0, emptySet(), "ARMED")
    private fun profile(v: RouteView, role: RouteRole, mono: Boolean = false, channels: Set<Int> = if (role == RouteRole.TD3_MONO) setOf(1) else setOf(1, 2)) =
        RouteProfile(v.route, v.session, v.generation, role, channels, mono)
    private fun head(id: String = "h1", route: String = "A", channel: Int = 1) = HeadSettings(id, route, channel)

    @Test fun twoIndependentDestinationsWithUnknownFirmwareRequireConfirmationNotInventedCapacity() {
        val a = view()
        val b = view("B")
        val report = SmartRoute.inspect(listOf(head(), head("h2", "B")), listOf(a, b),
            listOf(profile(a, RouteRole.FM1_UNVERIFIED), profile(b, RouteRole.GENERIC_NOTES)))
        assertFalse(report.blocked)
        assertTrue(report.confirmationRequired)
        assertEquals(listOf(RouteIssueCode.UNKNOWN_CAPACITY, RouteIssueCode.UNKNOWN_CAPACITY), report.issues.map { it.code })
        assertEquals(listOf("port-A", "port-B"), report.assignments.map { it.session })
    }

    @Test fun missingDisarmedDisconnectedAndOccupiedNeverBecomeConfirmable() {
        val h = head()
        val a = view()
        val variants = listOf(
            emptyList<RouteView>() to RouteIssueCode.MISSING,
            listOf(a.copy(connected = false)) to RouteIssueCode.DISCONNECTED,
            listOf(a.copy(armed = emptySet())) to RouteIssueCode.DISARMED,
            listOf(a.copy(queued = 1)) to RouteIssueCode.OCCUPIED,
            listOf(a.copy(inFlight = true)) to RouteIssueCode.OCCUPIED,
            listOf(a.copy(pendingCleanup = 1)) to RouteIssueCode.OCCUPIED,
            listOf(a.copy(possible = setOf(PhysicalKey(2, 60)))) to RouteIssueCode.OCCUPIED,
        )
        variants.forEach { (routes, code) ->
            val r = SmartRoute.inspect(listOf(h), routes, emptyList())
            assertTrue(r.blocked)
            assertFalse(r.confirmationRequired)
            assertTrue(r.issues.any { it.code == code && it.severity == RouteSeverity.BLOCK })
        }
        assertTrue(SmartRoute.inspect(listOf(h.copy(route = "")), listOf(a), emptyList()).blocked)
    }

    @Test fun td3RequiresExplicitMonoAndDeclaredChannel() {
        val a = view()
        val h = head()
        val missingMono = SmartRoute.inspect(listOf(h), listOf(a), listOf(profile(a, RouteRole.TD3_MONO)))
        assertTrue(missingMono.blocked)
        assertEquals(RouteIssueCode.MONO_REQUIRED, missingMono.issues.single().code)
        val ready = SmartRoute.inspect(listOf(h), listOf(a), listOf(profile(a, RouteRole.TD3_MONO, true)))
        assertFalse(ready.blocked)
        assertFalse(ready.confirmationRequired)
        val wrongChannel = SmartRoute.inspect(listOf(h.copy(channel = 2)), listOf(a),
            listOf(profile(a, RouteRole.TD3_MONO, true, setOf(1))))
        assertTrue(wrongChannel.blocked)
        assertEquals(RouteIssueCode.CHANNEL_UNSUPPORTED, wrongChannel.issues.single().code)
    }

    @Test fun mixerControlRoleRejectsMelodicAssignmentAndStaleProfileIsNotReused() {
        val a = view()
        val h = head()
        val r = SmartRoute.inspect(listOf(h), listOf(a), listOf(profile(a, RouteRole.MIXER_CONTROL_ONLY)))
        assertTrue(r.blocked)
        assertEquals(RouteIssueCode.CONTROL_ONLY, r.issues.single().code)
        val old = profile(a, RouteRole.TD3_MONO, true)
        for (replacement in listOf(a.copy(generation = 2L), a.copy(session = "new-port"))) {
            val result = SmartRoute.inspect(listOf(h), listOf(replacement), listOf(old))
            assertTrue(result.blocked)
            assertEquals(RouteIssueCode.PROFILE_STALE, result.issues.single().code)
        }
    }

    @Test fun aliasBlockedEvenWhenOnlyOneNameIsAssigned() {
        val a = view()
        val alias = a.copy(route = "alias-A")
        val r = SmartRoute.inspect(listOf(head()), listOf(a, alias), listOf(profile(a, RouteRole.TD3_MONO, true)))
        assertTrue(r.blocked)
        assertEquals(RouteIssueCode.ALIASED_SESSION, r.issues.single().code)
    }

    @Test fun sharedPhysicalChannelRequiresConfirmationButDifferentChannelsAreSeparate() {
        val a = view()
        val p = profile(a, RouteRole.TD3_MONO, true)
        val r = SmartRoute.inspect(listOf(head(), head("h2")), listOf(a), listOf(p))
        assertFalse(r.blocked)
        assertTrue(r.confirmationRequired)
        assertEquals(RouteIssueCode.SHARED_CHANNEL, r.issues.single().code)
        assertEquals(listOf("h1", "h2"), r.issues.single().heads)
        // Different channels do not imply extra voices on a monophonic instrument.
        // This profile explicitly declares only channel 1 for the instrument.
        val q = SmartRoute.inspect(listOf(head(), head("h2", channel = 2)), listOf(a),
            listOf(p.copy(channels = setOf(1))))
        assertTrue(q.blocked)
        assertTrue(q.issues.any { it.code == RouteIssueCode.CHANNEL_UNSUPPORTED })
        val invalid = SmartRoute.inspect(listOf(head()), listOf(a), listOf(p.copy(channels = setOf(1, 2))))
        assertEquals(RouteIssueCode.INVALID_SNAPSHOT, invalid.issues.single().code)
        val poly = profile(a, RouteRole.GENERIC_NOTES)
        val separate = SmartRoute.inspect(listOf(head(), head("h2", channel = 2)), listOf(a), listOf(poly))
        assertFalse(separate.blocked)
        assertFalse(separate.issues.any { it.code == RouteIssueCode.SHARED_CHANNEL })
    }

    @Test fun disabledMutedAndNonSoloHeadsAreNotCountedAsActiveDestinations() {
        val a = view()
        val p = profile(a, RouteRole.TD3_MONO, true)
        val settings = listOf(head().copy(solo = true), head("h2", "missing"),
            head("h3", "").copy(mute = true, solo = true), head("h4", "").copy(enabled = false))
        val r = SmartRoute.inspect(settings, listOf(a), listOf(p))
        assertTrue(r.issues.isEmpty())
        assertEquals(listOf("h1"), r.assignments.map { it.head })
        assertEquals(RouteIssueCode.NO_ACTIVE_HEAD,
            SmartRoute.inspect(settings.map { it.copy(mute = true) }, listOf(a), listOf(p)).issues.single().code)
    }

    @Test fun destinationChangesAndRemovalAreExplicitAndReportDoesNotMutateInputs() {
        val a = view()
        val b = view("B")
        val old = listOf(RouteAssignment("h1", "A", a.session, a.generation, 1),
            RouteAssignment("h2", "B", b.session, b.generation, 1))
        val settings = mutableListOf(head(route = "B"))
        val before = settings.toList()
        val r = SmartRoute.inspect(settings, listOf(a, b), listOf(profile(b, RouteRole.TD3_MONO, true)), old)
        assertFalse(r.blocked)
        assertTrue(r.confirmationRequired)
        assertEquals(2, r.issues.count { it.code == RouteIssueCode.ASSIGNMENT_CHANGED })
        assertEquals(before, settings)
        settings.clear()
        assertEquals("B", r.assignments.single().route)
    }

    @Test fun duplicateInputsRejectAtomically() {
        val a = view()
        val p = profile(a, RouteRole.TD3_MONO, true)
        assertEquals(RouteIssueCode.INVALID_HEADS, SmartRoute.inspect(listOf(head(), head()), listOf(a), listOf(p)).issues.single().code)
        assertEquals(RouteIssueCode.INVALID_SNAPSHOT, SmartRoute.inspect(listOf(head()), listOf(a, a), listOf(p)).issues.single().code)
        assertEquals(RouteIssueCode.INVALID_SNAPSHOT, SmartRoute.inspect(listOf(head()), listOf(a), listOf(p, p)).issues.single().code)
        assertEquals(RouteIssueCode.INVALID_SNAPSHOT, SmartRoute.inspect(listOf(head()), listOf(a), listOf(p.copy(channels = setOf(0)))).issues.single().code)
    }
}
