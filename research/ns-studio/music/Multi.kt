package org.mwave.seqtik.soundlab
// SQST-CJ-002 b56de23, research/multi/Multi.kt. Keep timing and cue expansion shared.
import org.mwave.seqtik.tik.Rational as Q
import org.mwave.seqtik.tik.MusicalTime

// Canonical ticks are integer strings or reduced fractions, independent of JS number limits.
fun q(s:String):Q {
    require(s.length in 1..36)
    val a=s.split('/')
    val r=Q.of(a.first().toLong(),a.getOrNull(1)?.toLong() ?: 1)
    require(r.toString()==s && r>=Q.ZERO)
    return r
}
data class Change(val tick:String,val bpm:String)
data class Meter(val tick:String,val beats:Int,val unit:Int)
data class Point(val tick:String,val value:String)
data class Voice(val instance:String,val firmware:String,val sha256:String,val preset:String,val snapshotSha:String)
data class Lane(val id:String,val name:String,val channel:Int,val route:String,val voice:Voice,val gain:List<Point>)
enum class Form { NOTE, DRUM, CHORD, ARP }
data class Hit(val id:String,val form:Form,val start:String,val duration:String,val pitches:List<Int>,val velocity:Int,val stride:String)
data class Part(val id:String,val length:String,val hits:List<Hit>)
data class Placement(val id:String,val lane:String,val pattern:String,val tick:String)
data class Score(val version:Int,val ppqn:Int,val id:String,val revision:Long,val metadata:Map<String,String>,
    val tempos:List<Change>,val meters:List<Meter>,val tracks:List<Lane>,val patterns:List<Part>,val clips:List<Placement>,val original:String)
data class Cue(val track:String,val clip:String,val hit:String,val index:Int,val pitch:Int,val velocity:Int,val tick:Q,val on:Boolean,val duration:Q)

object Multi {
    private val digest=Regex("[0-9a-f]{64}")
    private fun ids(list:List<String>) {
        require(list.isNotEmpty() && list.distinct().size==list.size && list.all { it.isNotBlank() && it.length<=128 })
    }
    private fun ordered(ticks:List<String>) {
        require(ticks.first()=="0" && ticks.map(::q).zipWithNext().all { it.first<it.second })
    }
    fun validate(s:Score) {
        require(s.version==2 && s.ppqn==960 && s.id.isNotBlank() && s.id.length<=128 && s.revision>=0)
        require(s.metadata.all { it.key.isNotBlank() && it.value.length<=4096 })
        require(s.original.isEmpty()) { "Se requiere Score v2 sin original embebido" }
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
}
