import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.node.ObjectNode
import java.security.MessageDigest
import java.util.HexFormat

/** Companion retained verbatim. Admit only the reviewed synthetic #59 snapshot. */
class Historical(input:ByteArray) {
    private val source=input.copyOf()
    private val json=ObjectMapper()
    private val sha="fea4dbe61ca41c73c4631f49c62c71a64c8510a33d4e7814437347a4a3c51521"
    init { require(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(source))==sha) }
    fun restore()=source.copyOf()
    fun read():Score {
        val root=json.readTree(source)
        val midi=root["tracks"].filter { it["kind"].asText()=="midi" }
        val tracks=midi.map { t ->
            val id=t["id"].asText()
            Lane(id,t["name"].asText(),t["channel"].asInt(),"offline-$id",
                Voice(id,"unassigned","0".repeat(64),"",""),listOf(Point("0","1")))
        }
        val parts=midi.map { t ->
            Part(t["id"].asText(),root["durationTicks"].asText(),t["notes"].map { n ->
                Hit(n["id"].asText(),Form.NOTE,n["startTick"].asText(),n["durationTicks"].asText(),
                    listOf(n["pitch"].asInt()),n["velocity"].asInt(),"0")
            })
        }
        return Score(2,960,"sqst-synthetic-ts02",0,mapOf("origin" to "synthetic","requiredCompanion" to sha,
            "excludedFromPlayback" to "audio-0,audio-1"),
            root["tempoMap"].map { Change(it["tick"].asText(),it["bpm"].asText()) },
            root["meterMap"].map { Meter(it["tick"].asText(),it["numerator"].asInt(),it["denominator"].asInt()) },
            tracks,parts,tracks.map { Placement("clip-"+it.id,it.id,it.id,"0") },"").also(Multi::validate)
    }
    /** Only note values may change. Preserve confidence, asset placeholders, tracks and original IDs. */
    fun write(score:Score):ByteArray {
        Multi.validate(score)
        val base=read()
        val root=json.readTree(source)
        val allowed=base.patterns.mapIndexed { i,p ->
            val notes=root["tracks"][i]["notes"]
            p.copy(hits=p.hits.mapIndexed { j,old ->
                val h=score.patterns[i].hits[j]
                val row=notes[j] as ObjectNode
                row.put("pitch",h.pitches.single()).put("velocity",h.velocity)
                    .put("startTick",h.start.toInt()).put("durationTicks",h.duration.toInt())
                old.copy(start=h.start,duration=h.duration,pitches=h.pitches,velocity=h.velocity)
            })
        }
        require(score==base.copy(patterns=allowed,revision=score.revision))
        return if(score.patterns==base.patterns) restore() else json.writeValueAsBytes(root)
    }
}
