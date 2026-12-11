package org.mwave.seqtik.router

import org.junit.Assert.*
import org.junit.Test

class OpeningGuardTest {
    @Test fun removalBeforeCallbackMatchesPendingIdentity() {
        assertTrue(OpeningGuard.matchesRemoval(10, null, 10))
        assertFalse(OpeningGuard.matchesRemoval(11, null, 10))
        assertTrue(OpeningGuard.matchesRemoval(null, 10, 10))
    }

    @Test fun lateNonNullResultCannotReviveInvalidatedGeneration() {
        assertFalse(OpeningGuard.canAccept(10, 10, 1, 2, true, true, true, true))
        assertFalse(OpeningGuard.canAccept(10, 10, 1, 2, true, false, true, true))
        assertTrue(OpeningGuard.canAccept(11, 11, 1, 1, true, false, true, true))
    }

    @Test fun removedOrWrongIdentityCannotBeAccepted() {
        assertFalse(OpeningGuard.canAccept(10, 10, 1, 1, true, false, false, false))
        assertFalse(OpeningGuard.canAccept(10, 11, 1, 1, true, false, true, true))
        assertFalse(OpeningGuard.canAccept(10, null, 1, 1, true, false, true, false))
        assertFalse(OpeningGuard.canAccept(10, 10, 1, 1, false, false, true, true))
    }

    @Test fun discardRetainsAnyUncertainClose() {
        assertFalse(OpeningGuard.retainAfterDiscard(true, false))
        assertTrue(OpeningGuard.retainAfterDiscard(false, false))
        assertTrue(OpeningGuard.retainAfterDiscard(true, true))
    }

    @Test fun directBleOpeningStillRequiresLiveGeneration() {
        assertTrue(OpeningGuard.canAccept(null, 10, 1, 1, true, false, true, true))
        assertFalse(OpeningGuard.canAccept(null, 10, 1, 2, true, false, true, true))
    }
}
