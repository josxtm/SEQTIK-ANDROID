package org.mwave.seqtik.lab

import Admission
import Budget
import Capability
import ClockMode
import DeliveryStatus
import Diagnostic
import Encoding
import FirmwareRef
import Format
import H06
import ImageKind
import InstrumentFactory
import InstrumentSession
import Layout
import Negotiated
import RenderReport
import SnapshotRef
import Window
import org.mwave.seqtik.tik.Rational
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean

internal const val RATE = 44100
internal const val FW_BYTES = 610286
internal const val REVISION = "6aa022580b3f264b58ff60a73896436c0775c5e8"
internal val blocks = listOf(128, 256, 512, 1024)

internal fun digest(data: ByteArray) = MessageDigest.getInstance("SHA-256")
    .digest(data).joinToString("") { "%02x".format(it) }

internal fun firmware(input: InputStream): ByteArray {
    val data = ByteArray(FW_BYTES)
    var pos = 0
    while (pos < data.size) {
        val n = input.read(data, pos, data.size - pos)
        require(n > 0) { "Felucca incompleto" }
        pos += n
    }
    require(input.read() == -1 && digest(data) == H06.firmwareSha) { "Felucca 1.8.4 · SHA-256 o tamaño incorrecto" }
    return data
}

internal fun contract(gen: Long, frames: Int): Negotiated {
    require(frames in blocks)
    val admission = Admission("FM1-STOCK-arm64", REVISION, ENGINE_SHA,
        FirmwareRef("1.8.4", H06.firmwareSha), ImageKind.FWSC, "CJ004-local", gen)
    // Effective here describes the host PCM port, never the measured guest clock.
    return Negotiated("fm1", admission, Budget(frames, frames * 8L), H06.nominalHz,
        Format(H06.nominalHz, 2, Encoding.F32_LE), Layout.INTERLEAVED, emptySet(), 64)
}

internal class LabFactory(private val image: ByteArray, private val admit: () -> Unit) : InstrumentFactory {
    companion object { private val occupied = AtomicBoolean() }
    private var last = 0L
    @Synchronized override fun open(request: Negotiated): NativeSession {
        val gen = request.admission.generation
        require(gen > last && request == contract(gen, request.limits.maxFrames)) { "Identidad o generación" }
        check(occupied.compareAndSet(false, true)) { "Sesión ocupada" }
        try {
            val bridge = Bridge.afterAdmission(image, gen) { admit() }
            last = gen
            return try { NativeSession(request, bridge, this) }
            catch (error: Throwable) { bridge.close(); throw error }
        } catch (error: Throwable) {
            occupied.set(false)
            throw error
        }
    }
    fun release() { occupied.set(false) }
}

internal class NativeSession(
    override val negotiated: Negotiated,
    private val bridge: Bridge,
    private val factory: LabFactory
) : InstrumentSession {
    private val owner = Thread.currentThread()
    private var closed = false
    private val window = Window(negotiated)
    private var cursor = 0L
    private val notes = BooleanArray(128)
    private val scratch = FloatArray(negotiated.limits.maxFrames * 2)
    override val admission = negotiated.admission
    override val format = negotiated.effective
    override val clock = ClockMode.HOST
    override val capabilities = emptySet<Capability>()
    override var overflowCount = 0L
        private set
    private var requested = 0
    private var gaps = 0L
    private fun live() = check(Thread.currentThread() === owner && !closed) { "Sesión cerrada o hilo incorrecto" }

    fun begin(n: Int) {
        live()
        window.begin(cursor, n)
        requested = n
    }
    override fun sync(tick: Rational, absoluteFrame: Long, bpm: Rational) {
        live()
        require(absoluteFrame == cursor && bpm > Rational.ZERO &&
            tick == Rational.of(cursor) * bpm * Rational.of(960) / Rational.of(60L * RATE))
    }
    private fun send(status: Int, pitch: Int, velocity: Int) {
        val code = bridge.midi(admission.generation, status, pitch, velocity)
        check(code == 0) { "MIDI $code" }
    }
    override fun event(generation: Long, offsetFrames: Int, channel: Int, pitch: Int,
                       velocity: Int, on: Boolean): DeliveryStatus {
        live()
        if (generation != admission.generation) return DeliveryStatus.STALE
        if (channel != 0 || offsetFrames != 0 || pitch !in 0..127 || velocity !in 0..127)
            return DeliveryStatus.UNSUPPORTED
        val status = window.admit(generation, cursor)
        if (status == DeliveryStatus.QUEUED) {
            send(if (on) 0x90 else 0x80, pitch, velocity)
            notes[pitch] = on && velocity != 0
        } else if (status == DeliveryStatus.FULL) overflowCount++
        return status
    }
    override fun panic() {
        live()
        for (i in notes.indices) if (notes[i]) {
            send(0x80, i, 0)
            notes[i] = false
        }
        send(0xb0, 120, 0)
        send(0xb0, 123, 0)
    }
    override fun render(frameStart: Long, requestedFrames: Int, interleaved: ByteBuffer, report: RenderReport) {
        renderInto(frameStart, requestedFrames, interleaved, scratch, report)
    }
    fun renderAudio(frameStart: Long, n: Int, pcm: FloatArray, report: RenderReport) {
        renderInto(frameStart, n, null, pcm, report)
    }
    private fun renderInto(frameStart: Long, requestedFrames: Int, interleaved: ByteBuffer?,
                           target: FloatArray, report: RenderReport) {
        live()
        require(frameStart == cursor && requestedFrames == requested && requested > 0)
        require(target.size >= requested * 2)
        if (interleaved != null) require(!interleaved.isReadOnly && interleaved.remaining() >= requested * 8)
        report.validFrames = 0
        report.discontinuities = 0
        val valid = bridge.render(requested, target)
        check(valid in 0..requested) { "Render JNI $valid" }
        // Start-up may consume cycles without any audio. Do not advance the PCM clock.
        if (valid == 0 && cursor == 0L) return
        report.validFrames = valid
        if (valid != requested) { gaps++; report.discontinuities = 1 }
        window.finish(valid, report.discontinuities)
        if (interleaved != null) {
            interleaved.order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until 2 * valid) interleaved.putFloat(target[i])
        }
        cursor += valid
        requested = 0
    }
    fun counters(): LongArray { live(); return bridge.diagnostics() }
    override fun diagnostics(): Diagnostic {
        val d = counters()
        return Diagnostic(negotiated.limits.maxBytes, gaps, overflowCount, if (d[2] == 0L) null else "halt")
    }
    override fun preset(id: String): Unit = throw UnsupportedOperationException()
    override fun snapshot(): SnapshotRef = throw UnsupportedOperationException()
    override fun restore(ref: SnapshotRef, newGeneration: Long): SnapshotRef = throw UnsupportedOperationException()
    override fun recover(next: Negotiated): InstrumentSession {
        live()
        require(next.admission.generation > admission.generation)
        close()
        return factory.open(next)
    }
    override fun cancelAndJoin(): Boolean { close(); return true }
    override fun close() {
        check(Thread.currentThread() === owner)
        if (!closed) {
            closed = true
            try { bridge.close() } finally { factory.release() }
        }
    }
}
