package org.mwave.seqtik.project

import java.math.BigInteger
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import org.mwave.seqtik.editor.EditorDraft
import org.mwave.seqtik.editor.PhraseEditor
import org.mwave.seqtik.multihead.HeadSettings
import org.mwave.seqtik.multihead.Multihead
import org.mwave.seqtik.tik.*

enum class TransportHint { ANY, USB, BLE }
enum class InstrumentHint { UNKNOWN, FM1, TD3_MONO, GENERIC_NOTES, MIXER_CONTROL_ONLY }
enum class SavedMonoPolicy { OFF, LAST }

data class LogicalRoute(
    val id: String,
    val transport: TransportHint = TransportHint.ANY,
    val instrument: InstrumentHint = InstrumentHint.UNKNOWN,
    val channel: Int = 1,
    val monoPolicy: SavedMonoPolicy = SavedMonoPolicy.OFF,
)

/** Alpha document: one editable phrase, four head configurations and logical slots.
 * No live Android session, address, armed state or automatic connection is persisted.
 */
data class ProjectDocument(
    val id: String,
    val tempoBpm: String,
    val phrase: Phrase,
    val heads: List<HeadSettings>,
    val routes: List<LogicalRoute>,
)

object ProjectJson {
    const val VERSION = 1
    const val MAX_BYTES = 2 * 1024 * 1024
    private val slots = (1..8).map { "slot-$it" }.toSet()

    private fun validate(p: ProjectDocument) {
        require(p.id.isNotBlank() && p.id.length <= 128)
        require((listOf(p.id, p.phrase.id) + p.phrase.notes.map { it.id } + p.heads.map { it.id }).all(::validUnicode))
        Config().tempo(p.tempoBpm)
        require(p.phrase.lengthTicks in 3840L..30720L && p.phrase.lengthTicks % 3840L == 0L)
        PhraseEditor(p.phrase.id, EditorDraft((p.phrase.lengthTicks / 3840L).toInt(), p.phrase.notes))
        require(p.routes.size <= 8 && p.routes.map { it.id }.distinct().size == p.routes.size)
        val byRoute = p.routes.associateBy { it.id }
        require(p.routes.all { it.id in slots && it.channel in 1..16 })
        require(p.heads.size in 1..4 && p.heads.map { it.id }.distinct().size == p.heads.size)
        p.heads.forEach { h ->
            require(h.id.isNotBlank() && h.id.length <= 128)
            require(h.channel in 1..16 && h.rate in Multihead.alphaRates)
            require(h.phase.numerator.bitLength() <= 128 && h.phase.denominator.bitLength() <= 128)
            require(h.transpose in -127..127 && h.gatePercent in 1..100 && h.levelPercent in 1..100)
            // Blank = explicitly unassigned. Logical IDs are never accepted as live routes.
            require(h.route.isEmpty() || byRoute[h.route]?.channel == h.channel)
        }
    }

    fun encode(p: ProjectDocument): ByteArray {
        validate(p)
        val root = mapOf(
            "schemaVersion" to VERSION, "id" to p.id, "tempoBpm" to p.tempoBpm, "ppqn" to 960,
            "phrases" to listOf(mapOf("id" to p.phrase.id, "lengthTicks" to p.phrase.lengthTicks,
                "notes" to p.phrase.notes.map { n -> mapOf("id" to n.id, "startTick" to n.startTick,
                    "durationTicks" to n.endTick - n.startTick, "pitch" to n.pitch, "velocity" to n.velocity) })),
            "heads" to p.heads.map { h -> mapOf(
                "id" to h.id, "phraseId" to p.phrase.id, "enabled" to h.enabled, "mute" to h.mute,
                "solo" to h.solo, "rateNumerator" to h.rate.numerator.toString(),
                "rateDenominator" to h.rate.denominator.toString(), "direction" to h.direction.name,
                "phaseTick" to h.phase.toString(), "transpose" to h.transpose, "gate" to h.gatePercent,
                "velocityScale" to h.levelPercent, "routeId" to h.route, "channel" to h.channel) },
            "routes" to p.routes.map { r -> mapOf("id" to r.id, "transport" to r.transport.name,
                "instrumentHint" to r.instrument.name, "channel" to r.channel, "monoPolicy" to r.monoPolicy.name) },
        )
        return buildString { writeValue(root) }.toByteArray(Charsets.UTF_8).also { require(it.size <= MAX_BYTES) }
    }

    fun decode(bytes: ByteArray): ProjectDocument {
        require(bytes.size in 1..MAX_BYTES) { "Invalid JSON size" }
        val text = try {
            Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString()
        } catch (_: java.nio.charset.CharacterCodingException) { throw IllegalArgumentException("Invalid UTF-8") }
        val root = Obj(Parser(text).parse())
        require(root.int("schemaVersion") == VERSION) { "Unsupported schemaVersion" }
        root.keys("schemaVersion", "id", "tempoBpm", "ppqn", "phrases", "heads", "routes")
        require(root.int("ppqn") == 960)
        val phrases = root.array("phrases", 1)
        require(phrases.size == 1) { "Alpha requires one phrase" }
        val phrase = Obj(phrases.single())
        phrase.keys("id", "lengthTicks", "notes")
        val notes = phrase.array("notes", 4096).map {
            val n = Obj(it)
            n.keys("id", "startTick", "durationTicks", "pitch", "velocity")
            val start = n.long("startTick")
            val duration = n.long("durationTicks")
            require(start in 0..30720 && duration in 1..30720)
            Note(n.str("id"), start, start + duration, n.int("pitch"), n.int("velocity"))
        }
        val phraseId = phrase.str("id")
        val routes = root.array("routes", 8).map {
            val r = Obj(it); r.keys("id", "transport", "instrumentHint", "channel", "monoPolicy")
            LogicalRoute(r.str("id"), TransportHint.valueOf(r.str("transport")),
                InstrumentHint.valueOf(r.str("instrumentHint")), r.int("channel"),
                SavedMonoPolicy.valueOf(r.str("monoPolicy")))
        }
        val heads = root.array("heads", 4).map {
            val h = Obj(it)
            h.keys("id", "phraseId", "enabled", "mute", "solo", "rateNumerator", "rateDenominator",
                "direction", "phaseTick", "transpose", "gate", "velocityScale", "routeId", "channel")
            require(h.str("phraseId") == phraseId)
            val rate = fraction(h.str("rateNumerator"), h.str("rateDenominator"))
            val phaseParts = h.str("phaseTick").split('/')
            require(phaseParts.size in 1..2)
            val phase = fraction(phaseParts[0], phaseParts.getOrElse(1) { "1" })
            HeadSettings(h.str("id"), h.str("routeId"), h.int("channel"), h.bool("enabled"),
                h.bool("mute"), h.bool("solo"), rate, Direction.valueOf(h.str("direction")),
                phase, h.int("transpose"), h.int("gate"), h.int("velocityScale"))
        }
        return ProjectDocument(root.str("id"), root.str("tempoBpm"),
            Phrase(phraseId, phrase.long("lengthTicks"), notes), heads, routes).also(::validate)
    }

    private fun validUnicode(s: String): Boolean {
        var i = 0
        while (i < s.length) {
            val c = s[i++]
            if (Character.isHighSurrogate(c)) {
                if (i == s.length || !Character.isLowSurrogate(s[i++])) return false
            } else if (Character.isLowSurrogate(c)) return false
        }
        return true
    }

    private fun fraction(n: String, d: String): Rational {
        require(n.length <= 40 && d.length <= 40 && n.matches(Regex("-?[0-9]+")) && d.matches(Regex("[0-9]+")))
        val num = BigInteger(n); val den = BigInteger(d)
        require(num.bitLength() <= 128 && den.bitLength() <= 128 && den.signum() > 0)
        return Rational.of(num, den)
    }

    private class Obj(value: Any?) {
        private val fields = value as? Map<*, *> ?: throw IllegalArgumentException("Expected object")
        fun keys(vararg expected: String) { require(fields.keys == expected.toSet()) { "Unexpected or missing fields" } }
        fun str(k: String) = fields[k] as? String ?: throw IllegalArgumentException("Expected string")
        fun long(k: String) = fields[k] as? Long ?: throw IllegalArgumentException("Expected integer")
        fun int(k: String): Int = long(k).also { require(it in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) }.toInt()
        fun bool(k: String) = fields[k] as? Boolean ?: throw IllegalArgumentException("Expected boolean")
        fun array(k: String, max: Int): List<*> =
            (fields[k] as? List<*> ?: throw IllegalArgumentException("Expected array")).also { require(it.size <= max) }
    }

    private fun StringBuilder.writeValue(value: Any?) {
        when (value) {
            is String -> {
                append('"')
                value.forEach { c ->
                    when (c) {
                        '"' -> append("\\\"")
                        '\\' -> append("\\\\")
                        else -> if (c.code < 32 || c.isSurrogate()) append("\\u").append(c.code.toString(16).padStart(4, '0')) else append(c)
                    }
                }
                append('"')
            }
            is Int, is Long, is Boolean -> append(value)
            is List<*> -> { append('['); value.forEachIndexed { i, v -> if (i > 0) append(','); writeValue(v) }; append(']') }
            is Map<*, *> -> { append('{'); value.entries.forEachIndexed { i, e ->
                if (i > 0) append(','); writeValue(e.key); append(':'); writeValue(e.value)
            }; append('}') }
            else -> error("Unsupported internal JSON value")
        }
    }

    /** Strict bounded subset of JSON: schema uses only strings, integers, booleans, objects, arrays. */
    private class Parser(private val s: String) {
        private var i = 0
        private var tokens = 0
        private fun ws() { while (i < s.length && s[i] in " \t\r\n") i++ }
        private fun take(c: Char): Boolean { ws(); if (i < s.length && s[i] == c) { i++; return true }; return false }
        private fun expect(c: Char) { require(take(c)) { "Invalid JSON syntax" } }
        fun parse(): Any { val v = value(0); ws(); require(i == s.length); return v }
        private fun value(depth: Int): Any {
            require(depth <= 12 && ++tokens <= 60000)
            ws(); require(i < s.length)
            return when (s[i]) {
                '{' -> {
                    i++; val obj = linkedMapOf<String, Any>()
                    if (!take('}')) { do {
                        ws(); val key = string(); require(key !in obj); expect(':')
                        require(obj.size < 32); obj[key] = value(depth + 1)
                    } while (take(',')); expect('}') }
                    obj
                }
                '[' -> {
                    i++; val list = mutableListOf<Any>()
                    if (!take(']')) { do { require(list.size < 4096); list += value(depth + 1) } while (take(',')); expect(']') }
                    list
                }
                '"' -> string()
                't' -> { require(s.startsWith("true", i)); i += 4; true }
                'f' -> { require(s.startsWith("false", i)); i += 5; false }
                else -> integer()
            }
        }
        private fun string(): String {
            require(i < s.length && s[i++] == '"')
            val b = StringBuilder()
            while (i < s.length) {
                val c = s[i++]
                if (c == '"') return b.toString()
                require(c.code >= 32)
                b.append(if (c != '\\') c else {
                    require(i < s.length)
                    when (val e = s[i++]) {
                        '"', '\\', '/' -> e
                        'b' -> '\b'; 'f' -> '\u000c'; 'n' -> '\n'; 'r' -> '\r'; 't' -> '\t'
                        'u' -> {
                            require(i + 4 <= s.length)
                            val hex = s.substring(i, i + 4); require(hex.all { it in "0123456789abcdefABCDEF" })
                            i += 4; hex.toInt(16).toChar()
                        }
                        else -> throw IllegalArgumentException("Invalid escape")
                    }
                })
                require(b.length <= 256)
            }
            throw IllegalArgumentException("Unterminated string")
        }
        private fun integer(): Long {
            val start = i
            if (i < s.length && s[i] == '-') i++
            require(i < s.length && s[i] in '0'..'9')
            if (s[i] == '0') i++ else while (i < s.length && s[i] in '0'..'9') i++
            require(i - start <= 20)
            return s.substring(start, i).toLongOrNull() ?: throw IllegalArgumentException("Integer overflow")
        }
    }
}
