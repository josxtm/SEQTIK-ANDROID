import com.fasterxml.jackson.core.JsonParser
import com.fasterxml.jackson.databind.*
import org.mwave.seqtik.tik.Rational as Q
import org.mwave.seqtik.tik.MusicalTime
import java.util.Base64

// Canonical ticks are integer strings or reduced fractions, independent of JS number limits.
fun q(s:String):Q {
    require(s.length in 1..36)
    val a=s.split('/')
    val r=Q.of(a.first().toLong(),a.getOrNull(1)?.toLong() ?: 1)
    require(r.toString()==s && r>=Q.ZERO)
    return r
}
@JvmRecord data class Change(val tick:String,val bpm:String)
@JvmRecord data class Meter(val tick:String,val beats:Int,val unit:Int)
@JvmRecord data class Point(val tick:String,val value:String)
@JvmRecord data class Voice(val instance:String,val firmware:String,val sha256:String,val preset:String,val snapshotSha:String)
@JvmRecord data class Lane(val id:String,val name:String,val channel:Int,val route:String,val voice:Voice,val gain:List<Point>)
enum class Form { NOTE, DRUM, CHORD, ARP }
@JvmRecord data class Hit(val id:String,val form:Form,val start:String,val duration:String,val pitches:List<Int>,val velocity:Int,val stride:String)
@JvmRecord data class Part(val id:String,val length:String,val hits:List<Hit>)
@JvmRecord data class Placement(val id:String,val lane:String,val pattern:String,val tick:String)
@JvmRecord data class Score(val version:Int,val ppqn:Int,val id:String,val revision:Long,val metadata:Map<String,String>,
    val tempos:List<Change>,val meters:List<Meter>,val tracks:List<Lane>,val patterns:List<Part>,val clips:List<Placement>,val original:String)
data class Cue(val track:String,val clip:String,val hit:String,val index:Int,val pitch:Int,val velocity:Int,val tick:Q,val on:Boolean,val duration:Q)

object Multi {
    private val mapper=ObjectMapper().enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
        .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS,DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
    private val digest=Regex("[0-9a-f]{64}")
    private fun ids(list:List<String>) {
        require(list.isNotEmpty() && list.distinct().size==list.size && list.all { it.isNotBlank() && it.length<=128 })
    }
    private fun ordered(ticks:List<String>) {
        require(ticks.first()=="0" && ticks.map(::q).zipWithNext().all { it.first<it.second })
    }
    fun validate(s:Score) {
        require(s.version==2 && s.ppqn==960 && s.id.startsWith("sqst-synthetic-") && s.revision>=0)
        require(s.metadata["origin"]=="synthetic" && s.metadata.all { it.key.isNotBlank() && it.value.length<=4096 })
        if(s.original.isNotEmpty()) require(Bridge.fromNative(Base64.getDecoder().decode(s.original)).id==s.id)
        ordered(s.tempos.map { it.tick })
        s.tempos.forEach { require(it.bpm.length<=12 && Q.decimal(it.bpm) in q("1")..q("999")) }
        ordered(s.meters.map { it.tick })
        s.meters.forEach { require(it.beats in 1..32 && it.unit in setOf(1,2,4,8,16,32)) }
        ids(s.tracks.map { it.id })
        ids(s.tracks.map { it.voice.instance })
        require(s.tracks.size<=16)
        for(t in s.tracks) {
            require(t.channel in 1..16 && t.route.isNotBlank() && t.name.isNotBlank())
            with(t.voice) {
                require(firmware.isNotBlank() && digest.matches(sha256) && (snapshotSha=="" || digest.matches(snapshotSha)))
                require(preset.length<=128)
            }
            ordered(t.gain.map { it.tick })
            t.gain.forEach { require(q(it.value)<=Q.ONE) }
        }
        ids(s.patterns.map { it.id })
        for(p in s.patterns) {
            require(q(p.length)>Q.ZERO)
            if(p.hits.isNotEmpty()) ids(p.hits.map { it.id })
            for(h in p.hits) {
                require(h.velocity in 1..127 && h.pitches.all { it in 0..127 })
                require(h.pitches.size in (if(h.form in setOf(Form.CHORD,Form.ARP)) 2..16 else 1..1))
                require(h.pitches.distinct()==h.pitches && (q(h.stride)>Q.ZERO)==(h.form==Form.ARP))
                require(q(h.duration)>Q.ZERO && q(h.start)+q(h.duration)+q(h.stride)*Q.of(h.pitches.lastIndex.toLong())<=q(p.length))
            }
        }
        ids(s.clips.map { it.id })
        val sizes=s.patterns.associate { it.id to it.hits.sumOf { h -> h.pitches.size } }
        var count=0L
        for(c in s.clips) {
            q(c.tick)
            require(s.tracks.any { it.id==c.lane })
            count+=sizes.getValue(c.pattern)
            require(count<=65536)
        }
    }
    fun cues(s:Score):List<Cue> {
        validate(s)
        val patterns=s.patterns.associateBy { it.id }
        return buildList {
            for(c in s.clips) for(h in patterns.getValue(c.pattern).hits) h.pitches.forEachIndexed { i,p ->
                val t=q(c.tick)+q(h.start)+q(h.stride)*Q.of(i.toLong())
                val e=Cue(c.lane,c.id,h.id,i,p,h.velocity,t,true,q(h.duration))
                add(e)
                add(e.copy(tick=t+q(h.duration),on=false,velocity=0))
            }
        }.sortedWith(compareBy(Cue::tick,Cue::on,Cue::track,Cue::clip,Cue::hit,Cue::index))
    }
    // Floor only once at the absolute output boundary. Never add rounded durations.
    fun frame(s:Score,t:Q,hz:Q):Long {
        require(hz>Q.ZERO && t>=Q.ZERO)
        var ns=Q.ZERO
        for((i,m) in s.tempos.withIndex()) {
            val start=q(m.tick)
            if(t<=start) break
            val end=minOf(t,s.tempos.getOrNull(i+1)?.let { q(it.tick) } ?: t)
            ns+=MusicalTime.ticksToNs(end-start,Q.decimal(m.bpm))
        }
        return (ns*hz/Q.of(1000000000)).floorLong()
    }
    private fun tree(bytes:ByteArray):JsonNode {
        require(bytes.size in 1..4194304)
        return mapper.readTree(bytes.decodeToString(throwOnInvalidSequence=true))
    }
    fun encode(s:Score):ByteArray {
        validate(s)
        return mapper.writeValueAsBytes(s).also { require(it.size<=4194304) }
    }
    fun decode(bytes:ByteArray):Score {
        val root=tree(bytes)
        val s=mapper.treeToValue(root,Score::class.java)
        require(tree(encode(s))==root)
        return s
    }
    // TRACK extension: exact flattened note view plus mandatory pattern companion.
    fun export(s:Score):ByteArray {
        val notes=cues(s).groupBy { it.track }
        val tracks=s.tracks.map { t ->
            val rows=notes[t.id].orEmpty().filter { it.on }.map { e ->
                mapOf("id" to listOf(e.clip,e.hit,e.index),"startTick" to e.tick.toString(),
                    "durationTicks" to e.duration.toString(),"pitch" to e.pitch,"velocity" to e.velocity)
            }
            mapOf("id" to t.id,"kind" to "midi","name" to t.name,"channel" to t.channel,"notes" to rows)
        }
        return mapper.writeValueAsBytes(mapOf("schema" to "seqtik.track-studio","schemaVersion" to 2,
            "ppqn" to 960,"id" to s.id,"tempoMap" to s.tempos,"meterMap" to s.meters,
            "tracks" to tracks,"companion" to s)).also { require(it.size<=4194304) }
    }
    fun importView(bytes:ByteArray):Score {
        val v=tree(bytes)
        val s=decode(mapper.writeValueAsBytes(v.required("companion")))
        require(tree(export(s))==v) { "projection mismatch" }
        return s
    }
    fun migrate(bytes:ByteArray):Score {
        val p=Bridge.fromNative(bytes)
        val a=p.patterns.single()
        val hits=a.notes.map { Hit(it.id,Form.NOTE,it.start.toString(),it.duration.toString(),listOf(it.pitch),it.velocity,"0") }
        val track=Lane(a.id,a.id,p.tracks.single().channel,"unassigned",
            Voice("offline","unassigned","0".repeat(64),"",""),listOf(Point("0","1")))
        return Score(2,960,p.id,0,mapOf("origin" to "synthetic","source" to "ProjectJson/1"),
            listOf(Change("0",p.transport.tempos.values.single())),listOf(Meter("0",4,4)),listOf(track),
            listOf(Part(a.id,a.length.toString(),hits)),listOf(Placement("initial",a.id,a.id,"0")),
            Base64.getEncoder().encodeToString(bytes)).also(::validate)
    }
    fun rollback(s:Score):ByteArray {
        require(s.original.isNotEmpty())
        return Base64.getDecoder().decode(s.original).also { require(migrate(it).id==s.id) }
    }
}

class History(initial:Score) {
    private val past=ArrayDeque<ByteArray>()
    private val future=ArrayDeque<ByteArray>()
    private var data=Multi.encode(initial)
    fun read()=Multi.decode(data)
    private fun apply(expected:Long,s:Score,target:ArrayDeque<ByteArray>) {
        val current=read()
        require(current.revision==expected && current.id==s.id && current.original==s.original)
        val next=Multi.encode(s.copy(revision=Math.incrementExact(expected)))
        if(target.size==32) target.removeFirst()
        target.addLast(data)
        data=next
    }
    fun edit(expected:Long,change:(Score)->Score) {
        apply(expected,change(read()),past)
        future.clear()
    }
    fun undo(expected:Long) {
        apply(expected,Multi.decode(past.last()),future)
        past.removeLast()
    }
    fun redo(expected:Long) {
        apply(expected,Multi.decode(future.last()),past)
        future.removeLast()
    }
}

// A view is an assertion about a revision. Commands target source IDs, never a flattened row number.
@JvmRecord data class Edit(val project:String,val revision:Long,val operation:String,val target:String,
                           val member:String,val value:String)
fun History.command(payload:ByteArray) {
    require(payload.size in 1..8192)
    val json=ObjectMapper().enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
        .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
    val raw=json.readTree(payload.decodeToString(throwOnInvalidSequence=true))
    val e=json.treeToValue(raw,Edit::class.java)
    require(json.readTree(json.writeValueAsBytes(e))==raw)
    edit(e.revision) { s ->
        require(e.project==s.id)
        when(e.operation) {
            "tempo" -> {
                require(e.member.isEmpty() && s.tempos.any { it.tick==e.target })
                s.copy(tempos=s.tempos.map { if(it.tick==e.target) it.copy(bpm=e.value) else it })
            }
            "length","velocity" -> {
                val p=s.patterns.single { it.id==e.target }
                val next=if(e.operation=="length") {
                    require(e.member.isEmpty())
                    p.copy(length=e.value)
                } else {
                    require(p.hits.any { it.id==e.member })
                    p.copy(hits=p.hits.map { if(it.id==e.member) it.copy(velocity=e.value.toInt()) else it })
                }
                s.copy(patterns=s.patterns.map { if(it.id==p.id) next else it })
            }
            else -> error("unsupported operation")
        }
    }
}

fun Lane.gainAt(t:Q):Q = q(gain.last { q(it.tick)<=t }.value)
