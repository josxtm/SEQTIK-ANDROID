package org.mwave.seqtik.router

import org.mwave.seqtik.editor.EditorDraft
import org.mwave.seqtik.editor.PhraseEditor
import org.mwave.seqtik.multihead.Compilation
import org.mwave.seqtik.multihead.HeadSettings
import org.mwave.seqtik.multihead.Multihead
import org.mwave.seqtik.multihead.TransposeOmission
import org.mwave.seqtik.tik.Project
import org.mwave.seqtik.tik.TikEngine
import org.mwave.seqtik.tik.TransportState

/**
 * I02-A: prepare off the musical owner; apply on that owner only.
 * The caller must capture the draft/settings and route snapshot on their respective
 * owners, and increment the revision on every route/arming/transport intent change
 * (including an ABA change). Revision is not an Android device ID.
 * No Play, producer unblock, recovery or physical I/O is performed here.
 */
object StoppedProjectBridge {
    internal data class Lease(val route: String, val session: String, val generation: Long, val channel: Int)

    class Prepared internal constructor(
        internal val project: Project,
        internal val leases: List<Lease>,
        internal val revision: Long,
        omissions: List<TransposeOmission>,
    ) {
        val omissions: List<TransposeOmission> = omissions.toList()
    }

    sealed interface Preparation {
        data class Ready(val value: Prepared) : Preparation
        data class Rejected(val reason: String, val omissions: List<TransposeOmission> = emptyList()) : Preparation
    }

    sealed interface Application {
        data class Applied(val omissions: List<TransposeOmission>) : Application
        data class Rejected(val reason: String) : Application
    }

    fun prepare(
        draft: EditorDraft,
        settings: List<HeadSettings>,
        routes: List<RouteView>,
        revision: Long,
    ): Preparation {
        if (revision < 0 || routes.map { it.route }.distinct().size != routes.size)
            return Preparation.Rejected("INVALID_ROUTE_SNAPSHOT")
        val compilation = try {
            val phrase = PhraseEditor("editor-project", draft).toPhrase()
            Multihead.compileWithDiagnostics(phrase, settings.toList())
        } catch (_: IllegalArgumentException) {
            return Preparation.Rejected("INVALID_PROJECT")
        } catch (_: ArithmeticException) {
            return Preparation.Rejected("PROJECT_LIMIT")
        }
        if (compilation is Compilation.Rejected) {
            return Preparation.Rejected(
                "OWNER_LIMIT at ${compilation.overflow.tick}: ${compilation.overflow.activeOwners} > ${compilation.overflow.limit}",
                compilation.omissions.toList(),
            )
        }
        val ready = compilation as Compilation.Ready
        if (ready.project.heads.isEmpty()) return Preparation.Rejected("NO_ACTIVE_HEAD")
        val byRoute = routes.associateBy { it.route }
        val leases = mutableListOf<Lease>()
        for (h in ready.project.heads) {
            val route = byRoute[h.routeId]
            if (route == null || !usable(route, h.channel))
                return Preparation.Rejected("ROUTE_NOT_READY: ${h.id}", ready.omissions.toList())
            leases += Lease(route.route, route.session, route.generation, h.channel)
        }
        return Preparation.Ready(Prepared(ready.project, leases.distinct(), revision, ready.omissions))
    }

    private fun usable(route: RouteView, channel: Int): Boolean =
        route.connected && channel in route.armed && route.queued == 0 &&
            !route.inFlight && route.pendingCleanup == 0 && route.possible.isEmpty()

    /**
     * Reusable pre-Play check for the caller. A successful apply is not a permanent
     * authorization to send. Call again immediately before explicit Play, on the owner.
     * Router admission remains the final authority for every individual event.
     */
    fun checkRoutes(prepared: Prepared, routes: List<RouteView>, revision: Long): String? {
        if (revision != prepared.revision) return "STALE_REVISION"
        if (routes.map { it.route }.distinct().size != routes.size) return "INVALID_ROUTE_SNAPSHOT"
        val byRoute = routes.associateBy { it.route }
        for (lease in prepared.leases) {
            val current = byRoute[lease.route] ?: return "ROUTE_MISSING"
            if (current.session != lease.session || current.generation != lease.generation)
                return "STALE_ROUTE"
            if (!usable(current, lease.channel)) return "ROUTE_NOT_READY"
        }
        return null
    }

    fun apply(
        prepared: Prepared,
        engine: TikEngine,
        routes: List<RouteView>,
        revision: Long,
    ): Application {
        val state = engine.snapshot()
        if (state.state != TransportState.STOPPED || state.uncertain ||
            state.activeOwners.isNotEmpty() || state.pendingEvents != 0
        ) return Application.Rejected("TRANSPORT_NOT_CLEAN_STOPPED")
        checkRoutes(prepared, routes, revision)?.let { return Application.Rejected(it) }
        // load validates/copies the entire project; no transport command is issued.
        try {
            engine.load(prepared.project)
        } catch (_: IllegalArgumentException) {
            return Application.Rejected("LOAD_REJECTED")
        } catch (_: ArithmeticException) {
            return Application.Rejected("LOAD_LIMIT")
        }
        return Application.Applied(prepared.omissions.toList())
    }
}
