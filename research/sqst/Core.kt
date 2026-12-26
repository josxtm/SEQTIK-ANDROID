import org.mwave.seqtik.tik.Rational
import org.mwave.seqtik.project.*
import org.mwave.seqtik.multihead.HeadSettings

data class FirmwareRef(val version:String, val sha256:String)
data class SnapshotRef(val firmware:FirmwareRef, val instance:String, val format:String, val sha256:String)
data class InstrumentRef(val instance:String, val firmware:FirmwareRef, val preset:String)
data class Transport(val tempos:Map<Rational,String>, val meters:Map<Rational,Pair<Int,Int>>)
data class NoteEvent(val id:String, val start:Rational, val duration:Rational, val pitch:Int, val velocity:Int)
data class DrumEvent(val lane:String, val trigger:NoteEvent)
data class Pattern(val id:String, val length:Rational, val notes:List<NoteEvent>, val drums:List<DrumEvent> = emptyList())
data class Track(val id:String, val channel:Int, val instrument:InstrumentRef? = null)
data class Clip(val track:String, val pattern:String, val start:Rational)
data class Automation(val track:String, val parameter:String, val points:Map<Rational,Rational>)
data class Metadata(val source:String, val revision:String, val sampleRate:Int)
data class Project(val id:String, val transport:Transport, val tracks:List<Track>, val patterns:List<Pattern>,
    val playheads:List<HeadSettings>, val arrangement:List<Clip>, val routing:List<LogicalRoute>,
    val metadata:Metadata, val automation:List<Automation> = emptyList(), val snapshots:List<SnapshotRef> = emptyList()) {
    val version = 1
    val ppqn = 960
}

data class Budget(val maxFrames:Int, val maxBytes:Long)
enum class Encoding { S16_LE, F32_LE }
enum class ImageKind { FWSC, APP_WASM }
enum class ClockMode { HOST, INTERNAL }
data class Admission(val backend:String, val revision:String, val backendSha256:String,
    val firmware:FirmwareRef, val kind:ImageKind, val profile:String, val generation:Long)
data class Format(val hz:Rational, val channels:Int, val encoding:Encoding)
data class Diagnostic(val activeBytes:Long, val underruns:Long, val droppedEvents:Long, val lastError:String?)
enum class DeliveryStatus { QUEUED, FULL, STALE, UNSUPPORTED }
enum class Capability { PRESET, SNAPSHOT, FRAME_OFFSET, STEM }
class RenderReport {
    var validFrames = 0
    var discontinuities = 0L
}
interface Factory {
    fun open(instanceId:String, admission:Admission, limits:Budget): Session
}
interface Session : AutoCloseable {
    val admission:Admission
    val format:Format
    val clock:ClockMode
    val capabilities:Set<Capability>
    fun preset(id:String)
    fun sync(tick:Rational, absoluteFrame:Long, bpm:Rational)
    fun event(generation:Long, offsetFrames:Int, channel:Int, pitch:Int, velocity:Int, on:Boolean):DeliveryStatus
    fun panic()
    fun render(frameStart:Long, requestedFrames:Int, interleaved:java.nio.ByteBuffer, report:RenderReport)
    fun snapshot():SnapshotRef
    /** Quiescent only. Verify digest, invalidate old generation and return readback. */
    fun restore(ref:SnapshotRef, newGeneration:Long):SnapshotRef
    fun diagnostics():Diagnostic
    fun cancelAndJoin():Boolean
    override fun close()
}
