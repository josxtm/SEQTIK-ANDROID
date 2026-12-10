package org.mwave.seqtik.router

/** Pure decisions shared by the Android coordinator and deterministic regressions.
 * All arguments are snapshots from the single owner executor. No I/O here.
 */
object OpeningGuard {
    fun matchesRemoval(requestedId: Int?, openedId: Int?, removedId: Int): Boolean =
        requestedId == removedId || openedId == removedId

    fun canAccept(
        requestedId: Int?,
        returnedId: Int?,
        requestGeneration: Long,
        currentGeneration: Long,
        active: Boolean,
        closing: Boolean,
        requestedPresent: Boolean,
        returnedPresent: Boolean,
    ): Boolean =
        active && !closing && requestGeneration == currentGeneration &&
            returnedId != null && returnedPresent &&
            (requestedId == null || (requestedId == returnedId && requestedPresent))

    fun retainAfterDiscard(closeSucceeded: Boolean, priorUncertainty: Boolean): Boolean =
        !closeSucceeded || priorUncertainty
}
