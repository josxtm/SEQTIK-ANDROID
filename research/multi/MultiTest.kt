import org.junit.Test
import org.junit.Assert.*
import java.io.File

class MultiTest {
    private fun reject(f:()->Unit) = assertThrows(Exception::class.java,f)
    private fun song(n:Int):Score {
        val names=listOf("Percusión","Bajo","Lead","Acordes","Cuerdas","Viento","Arpegio")
        val tracks=(1..n).map { i ->
            Lane("t$i",names.getOrElse(i-1) { "Test $i" },i,"slot$i",
                Voice("v$i","fixture/1","0".repeat(64),"test-only","a".repeat(64)),
                listOf(Point("0","1"),Point("320/3","1/2")))
        }
        val patterns=(1..n).map { i ->
            val kind=when(i) { 1->Form.DRUM;4->Form.CHORD;7->Form.ARP;else->Form.NOTE }
            val pitches=if(kind in listOf(Form.ARP,Form.CHORD)) listOf(42,47,51) else listOf(35+i)
            Part("p$i",(960+i*120).toString(),listOf(
                Hit("a",kind,"1/3","120",pitches,99,if(kind==Form.ARP) "40/3" else "0"),
                Hit("b",Form.NOTE,"1/3","80",listOf(70),84,"0")))
        }
        val clips=(1..n).map { Placement("c$it","t$it","p$it","0") }+Placement("again","t1","p1","3840")
        return Score(2,960,"sqst-synthetic-$n",0,mapOf("origin" to "synthetic","author" to "CJ"),
            listOf(Change("0","120"),Change("1920","60")),listOf(Meter("0",4,4),Meter("3840",3,4)),tracks,patterns,clips,"")
    }
    private fun checkSize(n:Int) {
        val s=song(n)
        val file=File("../multi/fixture-$n.json")
        if(System.getenv("GENERATE")=="1") file.writeBytes(Multi.encode(s))
        val saved=Multi.decode(file.readBytes())
        assertEquals(s,saved)
        assertEquals(s,Multi.importView(Multi.export(saved)))
        val events=Multi.cues(saved)
        assertEquals(n,events.map { it.track }.distinct().size)
        assertEquals(2*(2*n+2+(if(n>=4) 2 else 0)+(if(n>=7) 2 else 0)),events.size)
        assertTrue(events.map { Multi.frame(s,it.tick,q("44118")) }.zipWithNext().all { it.first<=it.second })
        assertEquals(events.count { it.on },events.count { !it.on })
        println("tracks=$n clips=${s.clips.size} cues=${events.size}")
    }
    @Test fun one()=checkSize(1)
    @Test fun two()=checkSize(2)
    @Test fun four()=checkSize(4)
    @Test fun eight()=checkSize(8)
    @Test fun sixteen()=checkSize(16)
    @Test fun edits() {
        val s=song(2)
        val h=History(s)
        val p=s.patterns.first()
        h.edit(0) { it.copy(patterns=listOf(p.copy(length="3000",hits=p.hits.map { a->a.copy(velocity=55) }))+it.patterns.drop(1),
            tempos=listOf(Change("0","110.5"))) }
        val edited=h.read()
        assertEquals(4,Multi.cues(edited).count { it.on && it.velocity==55 })
        assertEquals(edited,Multi.importView(Multi.export(edited)))
        reject { h.edit(0) { s } }
        h.undo(1)
        assertEquals(s.copy(revision=2),h.read())
        h.redo(2)
        assertEquals(edited.copy(revision=3),h.read())
        reject { h.edit(3) { it.copy(ppqn=48) } }
        assertEquals(3L,h.read().revision)
    }
    @Test fun legacy() {
        val bytes=File("project.json").readBytes()
        val migrated=Multi.migrate(bytes)
        assertArrayEquals(bytes,Multi.rollback(Multi.importView(Multi.export(migrated))))
        assertEquals(4,Multi.cues(migrated).size)
    }
    @Test fun negatives() {
        val s=song(2)
        for(bad in listOf(s.copy(tracks=s.tracks+s.tracks),s.copy(version=3),s.copy(metadata=emptyMap()),
            s.copy(patterns=s.patterns.drop(1)),s.copy(tempos=s.tempos.reversed()),s.copy(meters=emptyList()),
            s.copy(clips=listOf(Placement("a","t1","p1","1/0"))))) reject { Multi.encode(bad) }
        val raw=Multi.encode(s).decodeToString()
        for(key in listOf("\"ppqn\":960,","\"extra\":1,")) reject { Multi.decode(("{"+key+raw.drop(1)).toByteArray()) }
        reject { Multi.importView(Multi.export(s).decodeToString().replaceFirst("Percusión","other").toByteArray()) }
    }
    @Test fun timing() {
        val s=song(2)
        assertEquals(44118L,Multi.frame(s,q("1920"),q("44118")))
        assertEquals(88236L,Multi.frame(s,q("2880"),q("44118")))
        assertEquals(1080L,Multi.frame(s,q("58560"),q("44118"))-Multi.frame(s,q("58560"),q("44100")))
        assertEquals(1L,Multi.frame(s,q("1/20"),q("88235/2")))
        val arp=Multi.cues(song(8)).filter { it.on && it.track=="t7" && it.hit=="a" }
        assertEquals(listOf("1/3","41/3","27"),arp.map { it.tick.toString() })
    }
    @Test fun contract() {
        val a=Admission("test","r1","a".repeat(64),FirmwareRef("test","b".repeat(64)),ImageKind.FWSC,"lab",1)
        for(n in listOf(128,256,512,1024)) {
            val r=Negotiated("i",a,Budget(n,8192),q("44100"),Format(q("44118"),2,Encoding.F32_LE),Layout.PLANAR,emptySet(),1)
            reject { r.copy(limits=Budget(n,1)) }
            val w=Window(r)
            w.begin(0,n)
            assertEquals(DeliveryStatus.STALE,w.admit(0,0))
            assertEquals(DeliveryStatus.UNSUPPORTED,w.admit(1,1))
            reject { w.admit(1,n.toLong()) }
            assertEquals(DeliveryStatus.QUEUED,w.admit(1,0))
            assertEquals(DeliveryStatus.FULL,w.admit(1,0))
            assertTrue(w.fault)
            val v=Window(r.copy(options=setOf(Capability.FRAME_OFFSET)))
            v.begin(0,n)
            v.admit(1,2)
            reject { v.admit(1,1) }
            v.finish(n-1,0)
            assertTrue(v.fault)
        }
    }
    @Test fun historical() {
        val bytes=File(System.getenv("TS02")).readBytes()
        val h=Historical(bytes)
        val s=h.read()
        assertEquals(6400,Multi.cues(s).size)
        assertArrayEquals(bytes,h.write(Multi.importView(Multi.export(s))))
        val p=s.patterns.first()
        val note=p.hits.first().copy(velocity=71)
        val edited=s.copy(patterns=listOf(p.copy(hits=listOf(note)+p.hits.drop(1)))+s.patterns.drop(1))
        val json=com.fasterxml.jackson.databind.ObjectMapper()
        val expected=json.readTree(bytes)
        (expected["tracks"][0]["notes"][0] as com.fasterxml.jackson.databind.node.ObjectNode).put("velocity",71)
        assertEquals(expected,json.readTree(h.write(edited)))
        reject { Historical(bytes+1.toByte()) }
        reject { h.write(s.copy(tempos=s.tempos.take(1))) }
    }
    @Test fun recovery() {
        val dir=java.nio.file.Files.createTempDirectory("sqst")
        try {
            val store=Store(dir)
            val s=song(16)
            store.save(s,null)
            store.save(s.copy(revision=1),0)
            assertEquals(1L,Store(dir).open().revision)
            reject { store.save(s.copy(revision=2),0) }
            dir.resolve("current.json").toFile().writeText("{")
            reject { store.open() }
            assertEquals(s,Store(dir).recover())
        } finally { dir.toFile().deleteRecursively() }
    }
    @Test fun projectedCommands() {
        val s=song(8)
        val history=History(Multi.importView(Multi.export(s)))
        fun send(r:Int,op:String,id:String,key:String,value:String)=history.command(
            """{"project":"sqst-synthetic-8","revision":$r,"operation":"$op","target":"$id","member":"$key","value":"$value"}""".toByteArray())
        send(0,"velocity","p1","a","51")
        reject { send(0,"velocity","p1","a","52") }
        reject { send(1,"length","p1","","1") }
        send(1,"length","p1","","1920")
        send(2,"tempo","0","","121.25")
        val edited=Multi.importView(Multi.export(history.read()))
        assertEquals(2,Multi.cues(edited).count { it.velocity==51 })
        assertEquals("1920",edited.patterns.first().length)
        assertEquals("121.25",edited.tempos.first().bpm)
        assertEquals(q("1/2"),edited.tracks.first().gainAt(q("320/3")))
    }
    @Test fun h06Closed() {
        assertNull(H06.effectiveHz)
        assertTrue(H06.options.isEmpty())
        assertTrue(H06.checkLayout(Encoding.F32_LE,2,Layout.PLANAR,1024))
        assertFalse(H06.checkLayout(Encoding.F32_LE,2,Layout.PLANAR,1025))
        val a=Admission("FULL_SYSTEM_WASM","0.6.0",H06.backendSha,FirmwareRef("1.8.4",H06.firmwareSha),
            ImageKind.FWSC,"H06",1)
        reject { Negotiated("test",a,Budget(128,8192),H06.nominalHz,Format(H06.nominalHz,2,Encoding.F32_LE),
            Layout.PLANAR,H06.options,1) }
    }
}
