import com.fasterxml.jackson.databind.*
import com.fasterxml.jackson.core.JsonParser
import org.mwave.seqtik.project.*
import org.mwave.seqtik.tik.*

/** Laboratory profile. The native document is the mandatory companion to the web view. */
object Bridge {
    private val json = ObjectMapper().enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
        .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
    private val zero = Rational.ZERO
    private fun ticks(t:Rational):Long {
        require(t.denominator == java.math.BigInteger.ONE) { "fractional tick" }
        return t.numerator.longValueExact()
    }
    fun fromNative(bytes:ByteArray):Project {
        val d = ProjectJson.decode(bytes)
        require(d.id.startsWith("sqst-synthetic-")) { "laboratory only" }
        val channel = d.heads.map { it.channel }.distinct().single()
        val p = d.phrase
        val notes = p.notes.map { NoteEvent(it.id, Rational.of(it.startTick),
            Rational.of(it.endTick-it.startTick), it.pitch, it.velocity) }
        return Project(d.id, Transport(mapOf(zero to d.tempoBpm), mapOf(zero to (4 to 4))),
            listOf(Track(p.id, channel)), listOf(Pattern(p.id, Rational.of(p.lengthTicks),notes)),
            d.heads, listOf(Clip(p.id,p.id,zero)), d.routes, Metadata("ProjectJson/1","sqst-r1",48000))
    }
    fun native(p:Project):ByteArray {
        val a = p.patterns.single()
        val notes = a.notes.map {
            Note(it.id,ticks(it.start),ticks(it.start+it.duration),it.pitch,it.velocity)
        }
        val d = ProjectDocument(p.id,p.transport.tempos.getValue(zero),
            Phrase(a.id,ticks(a.length),notes),p.playheads,p.routing)
        val bytes = ProjectJson.encode(d)
        require(fromNative(bytes) == p) { "unsupported field or inconsistent projection" }
        return bytes
    }
    fun web(p:Project):ByteArray = projectView(p,p)

    private fun projectView(p:Project, base:Project):ByteArray {
        native(p)
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest(native(base))
        val revision = p.metadata.revision + "-" + java.util.HexFormat.of().formatHex(digest)
        val a = p.patterns.single()
        val notes = a.notes.map { mapOf("id" to it.id,"startTick" to ticks(it.start),
            "durationTicks" to ticks(it.duration),"velocity" to it.velocity,"pitch" to it.pitch) }
        val track = mapOf("id" to a.id,"kind" to "midi","name" to a.id,
            "channel" to p.tracks.single().channel,"notes" to notes)
        return json.writeValueAsBytes(mapOf("schema" to "seqtik.track-studio","schemaVersion" to 1,
            "id" to p.id,"ppqn" to p.ppqn,"durationTicks" to ticks(a.length),
            "sampleRate" to p.metadata.sampleRate,"tracks" to listOf(track),"assets" to emptyList<String>(),
            "meterMap" to listOf(mapOf("tick" to 0,"numerator" to 4,"denominator" to 4)),
            "tempoMap" to listOf(mapOf("tick" to 0,"bpm" to p.transport.tempos.getValue(zero))),
            "analysis" to mapOf("origin" to "synthetic","revision" to revision)))
    }
    // Only note edits may cross the boundary. All other fields must match the companion.
    fun fromWeb(bytes:ByteArray, companion:ByteArray):Project {
        require(bytes.size in 1..ProjectJson.MAX_BYTES)
        val base = fromNative(companion)
        val root = json.readTree(bytes.decodeToString(throwOnInvalidSequence=true))
        val track = root.required("tracks").single()
        val a = base.patterns.single()
        val notes = track.required("notes").map { n ->
            NoteEvent(n.required("id").asText(), Rational.of(n.required("startTick").longValue()),
                Rational.of(n.required("durationTicks").longValue()),n.required("pitch").intValue(),
                n.required("velocity").intValue())
        }
        val result = base.copy(patterns=listOf(a.copy(notes=notes)))
        require(json.readTree(projectView(result,base)) == root) { "incompatible TRACK snapshot" }
        return result
    }
}
