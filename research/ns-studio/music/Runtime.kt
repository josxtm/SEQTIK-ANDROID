package org.mwave.seqtik.soundlab
// SQST-CJ-002 b56de23: Runtime.kt and admission contracts from Core.kt
import org.mwave.seqtik.tik.Rational as Q
data class FirmwareRef(val version:String, val sha256:String)
data class Budget(val maxFrames:Int, val maxBytes:Long)
enum class Encoding { S16_LE, F32_LE }
enum class ImageKind { FWSC, APP_WASM, STUDIO_MIX }
enum class ClockMode { HOST, INTERNAL }
data class Admission(val backend:String, val revision:String, val backendSha256:String,
    val firmware:FirmwareRef, val kind:ImageKind, val profile:String, val generation:Long)
data class Format(val hz:Q, val channels:Int, val encoding:Encoding)
data class Diagnostic(val activeBytes:Long, val underruns:Long, val droppedEvents:Long, val lastError:String?)
enum class DeliveryStatus { QUEUED, FULL, STALE, UNSUPPORTED }
enum class Capability { PRESET, SNAPSHOT, FRAME_OFFSET, STEM }
enum class Layout { PLANAR, INTERLEAVED }
data class Negotiated(val instanceId:String,val admission:Admission,val limits:Budget,
    val nominalHz:Q,val effective:Format,val layout:Layout,val options:Set<Capability>,val eventLimit:Int) {
    init {
        require(admission.backendSha256!=H06.backendSha || H06.blockers.isEmpty()) { "H06 blocked" }
        val hash=Regex("[0-9a-f]{64}")
        require(instanceId.isNotBlank() && admission.generation>=1 && admission.backend.isNotBlank())
        require(admission.revision.isNotBlank() && admission.profile.isNotBlank() && admission.firmware.version.isNotBlank())
        require(listOf(admission.backendSha256,admission.firmware.sha256).all { hash.matches(it) && it.any { c -> c!='0' } })
        require(nominalHz>Q.ZERO && effective.hz>Q.ZERO && effective.channels in 1..2)
        require(limits.maxFrames in 1..1024 && eventLimit in 1..4096)
        require(limits.maxBytes>=limits.maxFrames*effective.channels*(if(effective.encoding==Encoding.S16_LE) 2L else 4L))
    }
}
// Control-thread admission, not a PCM producer. FULL requires panic before resuming.
class Window(val contract:Negotiated) {
    private var end=0L
    private var start=0L
    private var last=-1L
    private var count=0
    var fault=false
        private set
    fun begin(frame:Long,frames:Int) {
        require(start==end && !fault && frame==end && frames in 1..contract.limits.maxFrames)
        end=Math.addExact(frame,frames.toLong())
        start=frame
        count=0
    }
    fun admit(generation:Long,frame:Long):DeliveryStatus {
        if(generation!=contract.admission.generation) return DeliveryStatus.STALE
        require(frame in start until end && frame>=last)
        if(frame!=start && Capability.FRAME_OFFSET !in contract.options) return DeliveryStatus.UNSUPPORTED
        if(fault || count>=contract.eventLimit) {
            fault=true
            return DeliveryStatus.FULL
        }
        count++
        last=frame
        return DeliveryStatus.QUEUED
    }
    fun finish(validFrames:Int,discontinuities:Long) {
        require(end>start && validFrames.toLong() in 0..(end-start) && discontinuities>=0)
        if(validFrames.toLong()!=end-start || discontinuities>0) fault=true
        start=end
    }
}

// H06 is a source/build observation. It is intentionally not an executable admission.
object H06 {
    const val backendSha="02b623a0d59d280ccbd37dc0d491f9b2295bee9f2ed71562fb1d79de61a34de6"
    const val firmwareSha="fdc33af18a8af69a5c4a490afe94e116a5b486608ebb0a17ecb6e539ee3c4ebe"
    val nominalHz=Q.of(44100)
    val effectiveHz:Q?=null
    val options=emptySet<Capability>()
    val blockers=setOf("B02_ADMISSION","G04_BOOT","G05_PCM_RATE","G06_SYNC","PANIC_UNVERIFIED")
    fun checkLayout(encoding:Encoding,channels:Int,layout:Layout,frames:Int) =
        encoding==Encoding.F32_LE && channels==2 && layout==Layout.PLANAR && frames in 1..1024
}
