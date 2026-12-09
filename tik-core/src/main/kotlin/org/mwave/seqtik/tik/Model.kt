package org.mwave.seqtik.tik

fun interface Clock {
    fun nowNs(): Long
}

fun interface EventSink {
    fun send(event: PlannedEvent): Delivery
}

enum class Delivery {
    CONFIRMED,
    UNCERTAIN,
}

enum class Kind {
    OFF,
    ON,
}

enum class Direction {
    FWD,
    REV,
    PING,
}

enum class TransportState {
    STOPPED,
    PLAYING,
    PAUSED,
    FAULT,
}

data class Note(
    val id: String,
    val startTick: Long,
    val endTick: Long,
    val pitch: Int,
    val velocity: Int = 100,
)

data class Phrase(val id: String, val lengthTicks: Long, val notes: List<Note>)

data class Head(
    val id: String,
    val phraseId: String,
    val routeId: String,
    val channel: Int = 1,
    val rate: Rational = Rational.ONE,
    val direction: Direction = Direction.FWD,
    val phase: Rational = Rational.ZERO,
    val transpose: Int = 0,
)

data class Project(val phrases: List<Phrase>, val heads: List<Head>)

data class OwnerId(val headId: String, val noteId: String) : Comparable<OwnerId> {
    override fun compareTo(other: OwnerId): Int =
        compareValuesBy(this, other, { it.headId }, { it.noteId })
}

data class PlannedEvent(
    val absoluteNs: Long,
    val exactNs: Rational,
    val logicalTick: Rational,
    val routeId: String,
    val channel: Int,
    val pitch: Int,
    val velocity: Int,
    val kind: Kind,
    val ownerId: OwnerId,
    val generationId: Long,
    val sequence: Long,
    val dispatchedAtNs: Long,
    val reconstructed: Boolean = false,
)

data class Diagnostic(val atNs: Long, val code: String, val detail: String)

data class Counters(
    val emitted: Long,
    val omittedAttacks: Long,
    val reconciledBoundaries: Long,
    val lateWarnings: Long,
    val rejectedCommands: Long,
)

data class HeadSnapshot(
    val id: String,
    val rate: Rational,
    val direction: Direction,
    val travelPosition: Rational,
    val routeId: String,
    val channel: Int,
)

data class Snapshot(
    val state: TransportState,
    val tempo: Rational,
    val position: Rational,
    val generation: Long,
    val activeOwners: Set<OwnerId>,
    val pendingEvents: Int,
    val uncertain: Boolean,
    val heads: List<HeadSnapshot>,
    val counters: Counters,
    val diagnostics: List<Diagnostic>,
)

data class Config(
    val minBpm: String = "1",
    val maxBpm: String = "1000",
    val planningWindowNs: Long = 100_000_000,
    val maxPlannedEvents: Int = 4096,
    val maxActiveOwners: Int = 1024,
    val lateWarningNs: Long = 20_000_000,
) {
    init {
        require(
            Rational.decimal(minBpm) > Rational.ZERO &&
                Rational.decimal(maxBpm) >= Rational.decimal(minBpm)
        )
        require(
            planningWindowNs > 0 &&
                maxPlannedEvents in 1..1_000_000 &&
                maxActiveOwners in 1..100_000 &&
                lateWarningNs >= 0
        )
    }

    fun tempo(text: String): Rational =
        Rational.decimal(text).also {
            require(it >= Rational.decimal(minBpm) && it <= Rational.decimal(maxBpm)) {
                "Tempo outside configured range"
            }
        }
}

sealed interface Command {
    data object Play : Command

    data object Pause : Command

    data object Stop : Command

    data class SetTempo(val bpm: String) : Command

    data class SetRate(val headId: String, val rate: Rational) : Command
}

data class Request(val id: Long, val command: Command)

data class CommandResult(
    val id: Long,
    val effectiveNs: Long,
    val accepted: Boolean,
    val detail: String,
)

internal fun Project.checkedCopy(): Project {
    require(phrases.size <= 100_000 && heads.size <= 100_000)
    require(
        phrases.map { it.id }.distinct().size == phrases.size &&
            heads.map { it.id }.distinct().size == heads.size
    )
    var expanded = 0L
    val copied =
        phrases.map { phrase ->
            require(phrase.id.isNotBlank() && phrase.id.length <= 128 && phrase.lengthTicks > 0)
            require(
                phrase.notes.size <= 100_000 &&
                    phrase.notes.map { it.id }.distinct().size == phrase.notes.size
            )
            phrase.copy(
                notes =
                    phrase.notes.map { note ->
                        require(note.id.isNotBlank() && note.id.length <= 128)
                        require(
                            note.startTick >= 0 &&
                                note.endTick > note.startTick &&
                                note.endTick <= phrase.lengthTicks
                        )
                        require(note.pitch in 0..127 && note.velocity in 1..127)
                        note.copy()
                    }
            )
        }
    val map = copied.associateBy { it.id }
    heads.forEach {
        require(
            it.id.isNotBlank() &&
                it.id.length <= 128 &&
                it.routeId.isNotBlank() &&
                it.routeId.length <= 128 &&
                it.channel in 1..16
        )
        require(it.rate > Rational.ZERO)
        require(it.rate.numerator.bitLength() <= 128 && it.rate.denominator.bitLength() <= 128)
        require(it.phase.numerator.bitLength() <= 128 && it.phase.denominator.bitLength() <= 128)
        expanded += requireNotNull(map[it.phraseId]) { "Unknown phrase" }.notes.size
        require(expanded <= 100_000) { "Expanded model limit" }
    }
    return Project(copied, heads.map { it.copy() })
}

/** Nonblocking logical admission, explicitly separate from physical delivery. */
fun interface IntentSink {
    fun submit(event: PlannedEvent): Admission
}

sealed interface Admission {
    val recordId: Long
    val routeEpoch: Long

    data class Recorded(override val recordId: Long, override val routeEpoch: Long) : Admission

    data class RouteRejected(
        override val recordId: Long,
        override val routeEpoch: Long,
        val reason: String,
    ) : Admission
}
