import org.mwave.seqtik.tik.Rational as Q

enum class Layout { PLANAR, INTERLEAVED }
data class Negotiated(val instanceId:String,val admission:Admission,val limits:Budget,
    val nominalHz:Q,val effective:Format,val layout:Layout,val options:Set<Capability>,val eventLimit:Int) {
    init {
        val hash=Regex("[0-9a-f]{64}")
        require(instanceId.isNotBlank() && admission.generation>=1 && admission.backend.isNotBlank())
        require(admission.revision.isNotBlank() && admission.profile.isNotBlank() && admission.firmware.version.isNotBlank())
        require(listOf(admission.backendSha256,admission.firmware.sha256).all { hash.matches(it) && it.any { c -> c!='0' } })
        require(nominalHz>Q.ZERO && effective.hz>Q.ZERO && effective.channels in 1..2)
        require(limits.maxFrames in 1..1024 && eventLimit in 1..4096)
        require(limits.maxBytes>=limits.maxFrames*effective.channels*(if(effective.encoding==Encoding.S16_LE) 2L else 4L))
    }
}
interface InstrumentFactory {
    // Must fail closed unless backend/profile, image and total resource budget are admitted.
    fun open(request:Negotiated):InstrumentSession
}
interface InstrumentSession:Session {
    val negotiated:Negotiated
    // Session.render remains the interleaved host boundary. Convert planar data before delivery.
    val overflowCount:Long
    fun recover(next:Negotiated):InstrumentSession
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
