import org.junit.Test
import org.junit.Assert.*
import org.mwave.seqtik.project.*
import org.mwave.seqtik.tik.*
import org.mwave.seqtik.multihead.HeadSettings
import java.io.File

class BridgeTest {
    private val doc = ProjectDocument("sqst-synthetic-1","123.75",
        Phrase("midi-3",3840,listOf(Note("edge",3839,3840,127,1),Note("low",0,320,0,127))),
        listOf(HeadSettings("a","slot-1",phase=Rational.of(1,3)),HeadSettings("b","",mute=true)),
        listOf(LogicalRoute("slot-1")))
    private val bytes = ProjectJson.encode(doc)
    private val p = Bridge.fromNative(bytes)
    private val view = Bridge.web(p)
    private fun reject(block:()->Unit) = assertThrows(Exception::class.java, block)

    @Test fun reversible() {
        assertArrayEquals(bytes,Bridge.native(Bridge.fromWeb(view,bytes)))
        assertEquals(Rational.of(1,3),p.playheads.first().phase)
        assertEquals(Rational.of(1,3),p.patterns.single().notes.last().duration/Rational.of(960))
        assertEquals(doc,ProjectJson.decode(Bridge.native(p)))
    }
    @Test fun fixtures() {
        for ((name,data) in listOf("project.json" to bytes,"track.json" to view)) {
            if (System.getenv("GENERATE")=="1") File(name).writeBytes(data)
            assertArrayEquals(File(name).readBytes(),data)
        }
    }
    @Test fun editAndRollback() {
        val edit = view.decodeToString().replace("\"pitch\":127","\"pitch\":60")
        val next = Bridge.fromWeb(edit.toByteArray(),bytes)
        assertEquals(60,ProjectJson.decode(Bridge.native(next)).phrase.notes.first().pitch)
        assertEquals(doc,ProjectJson.decode(bytes))
    }
    @Test fun incompatible() {
        val a = p.patterns.single()
        reject { Bridge.native(p.copy(automation=listOf(Automation("x","gain",emptyMap())))) }
        reject { Bridge.web(p.copy(patterns=listOf(a.copy(length=Rational.of(1,7))))) }
        reject { Bridge.fromNative(ProjectJson.encode(doc.copy(id="outside"))) }
        reject { Bridge.fromNative(ProjectJson.encode(doc.copy(heads=doc.heads+HeadSettings("c","",2)))) }
        reject { Bridge.fromNative(bytes.decodeToString().replace("960","480").toByteArray()) }
    }
    @Test fun staleCompanion() {
        val changed = doc.copy(heads=doc.heads.map { it.copy(mute=true) })
        reject { Bridge.fromWeb(view,ProjectJson.encode(changed)) }
    }
    @Test fun invalidWeb() {
        for ((a,b) in listOf("synthetic\"" to "real\"","960" to "480","\"low\"" to "\"edge\"",
            "3839" to "3840","3839" to "1.5","127" to "128","\"assets\"" to "\"extra\"",
            "\"ppqn\"" to "\"ppqn\":960,\"ppqn\"")) {
            val changed = view.decodeToString().replace(a,b).toByteArray()
            reject { Bridge.fromWeb(changed,bytes) }
        }
        reject { Bridge.fromWeb(view+"{}".toByteArray(),bytes) }
    }
}
