package org.mwave.seqtik.soundlab

import android.util.JsonReader
import android.util.JsonToken
import java.io.StringReader
import org.mwave.seqtik.tik.Rational as Q

private typealias Obj = Map<String,Any>
private fun JsonReader.value(depth:Int):Any {
    require(depth<=10)
    return when(peek()){
        JsonToken.BEGIN_OBJECT -> {
            beginObject()
            val m=linkedMapOf<String,Any>()
            while(hasNext()){
                val key=nextName()
                require(key.length<=128 && key !in m)
                m[key]=value(depth+1)
            }
            endObject()
            m
        }
        JsonToken.BEGIN_ARRAY -> {
            beginArray()
            val a=ArrayList<Any>()
            while(hasNext()){require(a.size<8192);a.add(value(depth+1))}
            endArray()
            a
        }
        JsonToken.STRING -> nextString()
        JsonToken.NUMBER -> nextString().toLong()
        else -> error("Tipo de campo no admitido")
    }
}
private fun Any.obj(vararg fields:String):Obj {
    val m=(this as Map<*,*>).entries.associate { (k,v)->k as String to requireNotNull(v) }
    require(m.keys==fields.toSet())
    return m
}
private fun Obj.s(k:String)=getValue(k) as String
private fun Obj.i(k:String)=Math.toIntExact(getValue(k) as Long)
private fun <T> Obj.items(key:String,f:(Any)->T)=(getValue(key) as List<*>).map { f(requireNotNull(it)) }

data class Edge7(val frame:Long,val owner:Int,val lane:Int,val channel:Int,val note:Int,val velocity:Int,val gain:Float)
object ScoreInput {
    @JvmStatic fun decode(data:ByteArray):Score {
        require(data.size in 1..524288)
        val r=JsonReader(StringReader(data.decodeToString(throwOnInvalidSequence=true)))
        val o=r.value(0).obj("id","revision","version","ppqn","metadata","tracks","patterns","clips","meters","tempos","original")
        require(r.peek()==JsonToken.END_DOCUMENT)
        val score=Score(o.i("version"),o.i("ppqn"),o.s("id"),o.getValue("revision") as Long,
            (o["metadata"] as Map<*,*>).entries.associate{it.key as String to it.value as String},
            o.items("tempos"){it.obj("tick","bpm").run{Change(s("tick"),s("bpm"))}},
            o.items("meters"){it.obj("tick","beats","unit").run{Meter(s("tick"),i("beats"),i("unit"))}},
            o.items("tracks"){it.obj("id","name","channel","route","voice","gain").run{
                val v=getValue("voice").obj("instance","firmware","sha256","preset","snapshotSha")
                Lane(s("id"),s("name"),i("channel"),s("route"),
                    Voice(v.s("instance"),v.s("firmware"),v.s("sha256"),v.s("preset"),v.s("snapshotSha")),
                    items("gain"){it.obj("tick","value").run{Point(s("tick"),s("value"))}})
            }},
            o.items("patterns"){it.obj("id","length","hits").run{
                Part(s("id"),s("length"),items("hits"){
                    it.obj("id","form","start","duration","pitches","velocity","stride").run{
                        Hit(s("id"),Form.valueOf(s("form")),s("start"),s("duration"),items("pitches"){Math.toIntExact(it as Long)},i("velocity"),s("stride"))
                    }
                })
            }},
            o.items("clips"){it.obj("id","lane","pattern","tick").run{Placement(s("id"),s("lane"),s("pattern"),s("tick"))}},
            o.s("original"))
        require(score.tempos.size<=64 && score.tracks.sumOf{it.gain.size}<=4096)
        Multi.validate(score)
        return score
    }

    @JvmStatic fun timeline(score:Score,rate:Int,codeSha:String,firmwareSha:String):List<Edge7>{
        val hz=Q.of(rate.toLong())
        val timeline=ArrayList<Edge7>()
        val owners=HashMap<Triple<String,String,Int>,Pair<Int,Long>>()
        var id=0
        val frames=HashMap<Q,Long>()
        fun at(t:Q)=frames.getOrPut(t){Multi.frame(score,t,hz).also{require(it in 0..rate*1200L)}}
        val cues=Multi.cues(score)
        require(cues.size in 2..16384)
        score.tracks.forEachIndexed { i,lane ->
            for(point in lane.gain){
                val v=q(point.value)
                timeline.add(Edge7(at(q(point.tick)),-1,i,lane.channel,0,0,(v.numerator.toDouble()/v.denominator.toDouble()).toFloat()))
            }
        }
        for(c in cues){
            val key=Triple(c.clip,c.hit,c.index)
            val lane=score.tracks.indexOfFirst{it.id==c.track}
            val frame=at(c.tick)
            val owner=if(c.on){
                owners[key]=Pair(++id,frame)
                id
            }else{
                val pair=owners.remove(key)!!
                require(frame>pair.second){"Nota inferior a un frame"}
                pair.first
            }
            timeline.add(Edge7(frame,owner,lane,score.tracks[lane].channel,c.pitch,c.velocity,1f))
        }
        require(owners.isEmpty())
        timeline.sortWith(compareBy(Edge7::frame,{it.owner>=0},{it.velocity>0}))
        // Runtime admission is completed before opening the audio device.
        val contract=Negotiated("local-pcm",Admission("sampler","R7",codeSha,
            FirmwareRef("Felucca 1.8.4",firmwareSha),ImageKind.FWSC,"verified-pcm",1),
            Budget(256,1024),hz,Format(hz,2,Encoding.S16_LE),Layout.INTERLEAVED,setOf(Capability.FRAME_OFFSET),512)
        val window=Window(contract)
        var cursor=0
        var start=0L
        while(cursor<timeline.size){
            window.begin(start,256)
            while(cursor<timeline.size && timeline[cursor].frame<start+256){
                require(window.admit(1,timeline[cursor++].frame)==DeliveryStatus.QUEUED)
            }
            window.finish(256,0)
            start+=256
        }
        return timeline
    }
}
