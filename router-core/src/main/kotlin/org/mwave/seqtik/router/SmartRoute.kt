package org.mwave.seqtik.router

import org.mwave.seqtik.multihead.HeadSettings

/** Declared usage, never inferred from USB/BLE names or assumed firmware capabilities. */
enum class RouteRole { UNKNOWN, FM1_UNVERIFIED, TD3_MONO, GENERIC_NOTES, MIXER_CONTROL_ONLY }

data class RouteProfile(
    val route: String,
    val session: String,
    val generation: Long,
    val role: RouteRole,
    val channels: Set<Int>,
    val monoEnabled: Boolean = false,
)

enum class RouteSeverity { BLOCK, CONFIRM }
enum class RouteIssueCode {
    INVALID_SNAPSHOT, INVALID_HEADS, NO_ACTIVE_HEAD,
    UNASSIGNED, MISSING, DISCONNECTED, DISARMED, OCCUPIED,
    ALIASED_SESSION, PROFILE_STALE, CHANNEL_UNSUPPORTED,
    CONTROL_ONLY, MONO_REQUIRED, SHARED_CHANNEL, UNKNOWN_CAPACITY, ASSIGNMENT_CHANGED,
}

data class RouteIssue(
    val code: RouteIssueCode,
    val severity: RouteSeverity,
    val heads: List<String>,
    val route: String? = null,
    val channel: Int? = null,
)

data class RouteAssignment(
    val head: String, val route: String, val session: String, val generation: Long, val channel: Int,
)

data class RouteReport(val assignments: List<RouteAssignment>, val issues: List<RouteIssue>) {
    val blocked: Boolean get() = issues.any { it.severity == RouteSeverity.BLOCK }
    val confirmationRequired: Boolean get() = !blocked && issues.any { it.severity == RouteSeverity.CONFIRM }
}

/**
 * Advisory STOPPED preflight only. No router operations, no MIDI, no automatic
 * reassignment, no authority to Play. Profiles are explicitly session-bound
 * declarations; they are not device discovery or measured voice limits.
 * The future caller must obtain explicit confirmation and recheck a fresh
 * owner-thread snapshot before applying; confirmation never overrides BLOCK.
 */
object SmartRoute {
    fun inspect(
        settings: List<HeadSettings>,
        routes: List<RouteView>,
        profiles: List<RouteProfile>,
        previous: List<RouteAssignment> = emptyList(),
    ): RouteReport {
        val issues = mutableListOf<RouteIssue>()
        val assignments = mutableListOf<RouteAssignment>()
        fun add(code: RouteIssueCode, severity: RouteSeverity, heads: List<String> = emptyList(),
                route: String? = null, channel: Int? = null) {
            issues += RouteIssue(code, severity, heads.sorted(), route, channel)
        }
        val block = RouteSeverity.BLOCK
        val confirm = RouteSeverity.CONFIRM
        if (settings.size !in 1..4 || settings.map { it.id }.distinct().size != settings.size ||
            settings.any { it.id.isBlank() || it.id.length > 128 || it.channel !in 1..16 || it.route.length > 128 }) {
            add(RouteIssueCode.INVALID_HEADS, block)
            return RouteReport(emptyList(), issues.toList())
        }
        if (routes.size > 64 || profiles.size > 64 || previous.size > 4 ||
            routes.map { it.route }.distinct().size != routes.size ||
            profiles.map { it.route }.distinct().size != profiles.size ||
            previous.map { it.head }.distinct().size != previous.size ||
            routes.any { it.route.isBlank() || it.session.isBlank() || it.generation < 0 ||
                it.queued < 0 || it.pendingCleanup < 0 || it.armed.any { ch -> ch !in 1..16 } } ||
            profiles.any { it.route.isBlank() || it.session.isBlank() || it.generation < 0 ||
                it.channels.isEmpty() || it.channels.any { ch -> ch !in 1..16 } ||
                (it.role == RouteRole.TD3_MONO && it.channels.size != 1) }) {
            add(RouteIssueCode.INVALID_SNAPSHOT, block)
            return RouteReport(emptyList(), issues.toList())
        }
        val eligible = settings.filter { it.enabled && !it.mute }
        val active = if (eligible.any { it.solo }) eligible.filter { it.solo } else eligible
        if (active.isEmpty()) add(RouteIssueCode.NO_ACTIVE_HEAD, block)
        val byRoute = routes.associateBy { it.route }
        val byProfile = profiles.associateBy { it.route }
        val byPrevious = previous.associateBy { it.head }
        for (h in active.sortedBy { it.id }) {
            val ids = listOf(h.id)
            fun issue(code: RouteIssueCode, severity: RouteSeverity = block) =
                add(code, severity, ids, h.route, h.channel)
            if (h.route.isBlank()) { issue(RouteIssueCode.UNASSIGNED); continue }
            val v = byRoute[h.route]
            if (v == null) { issue(RouteIssueCode.MISSING); continue }
            if (!v.connected) issue(RouteIssueCode.DISCONNECTED)
            if (h.channel !in v.armed) issue(RouteIssueCode.DISARMED)
            if (v.queued != 0 || v.inFlight || v.pendingCleanup != 0 || v.possible.isNotEmpty())
                issue(RouteIssueCode.OCCUPIED)
            // Even a differently named alias can share the same writer and physical keys.
            if (routes.count { it.session == v.session } != 1) issue(RouteIssueCode.ALIASED_SESSION)
            val profile = byProfile[h.route]
            if (profile != null && (profile.session != v.session || profile.generation != v.generation)) {
                issue(RouteIssueCode.PROFILE_STALE)
            } else if (profile == null) {
                issue(RouteIssueCode.UNKNOWN_CAPACITY, confirm)
            } else {
                if (h.channel !in profile.channels) issue(RouteIssueCode.CHANNEL_UNSUPPORTED)
                when (profile.role) {
                    RouteRole.TD3_MONO -> if (!profile.monoEnabled) issue(RouteIssueCode.MONO_REQUIRED)
                    RouteRole.MIXER_CONTROL_ONLY -> issue(RouteIssueCode.CONTROL_ONLY)
                    RouteRole.UNKNOWN, RouteRole.FM1_UNVERIFIED, RouteRole.GENERIC_NOTES ->
                        issue(RouteIssueCode.UNKNOWN_CAPACITY, confirm)
                }
            }
            val assignment = RouteAssignment(h.id, h.route, v.session, v.generation, h.channel)
            assignments += assignment
            if (previous.isNotEmpty() && byPrevious[h.id] != assignment)
                issue(RouteIssueCode.ASSIGNMENT_CHANGED, confirm)
        }
        val removed = byPrevious.keys - active.map { it.id }.toSet()
        if (removed.isNotEmpty()) add(RouteIssueCode.ASSIGNMENT_CHANGED, confirm, removed.toList())
        assignments.groupBy { Triple(it.session, it.generation, it.channel) }.values
            .filter { it.size > 1 }.forEach { group ->
                add(RouteIssueCode.SHARED_CHANNEL, confirm, group.map { it.head }, group.first().route, group.first().channel)
            }
        return RouteReport(assignments.toList(), issues.toList())
    }
}
