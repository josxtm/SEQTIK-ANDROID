package org.mwave.seqtik.lab

import DeliveryStatus
import RenderReport
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Debug
import android.os.SystemClock
import java.util.ArrayDeque
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.locks.LockSupport
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

internal data class Note(val gen: Long, val pitch: Int, val velocity: Int, val on: Boolean)

internal class Commands(private val gen: Long) {
    private val pending = ArrayDeque<Note>(64)
    private var silence = false
    @Volatile var lost = 0L
        private set
    @Synchronized fun offer(note: Note): DeliveryStatus {
        if (note.gen != gen) return DeliveryStatus.STALE
        if (lost > 0 || silence || pending.size == 64) {
            lost += pending.size + 1
            panic()
            return DeliveryStatus.FULL
        }
        pending.addLast(note)
        return DeliveryStatus.QUEUED
    }
    @Synchronized fun panic() { pending.clear(); silence = true }
    @Synchronized fun takePanic(): Boolean {
        val result = silence
        silence = false
        return result
    }
    @Synchronized fun poll(): Note? = pending.pollFirst()
}

// AudioTrack resets its unsigned playback head to zero on flush.
// With 15 seconds at 44.1 kHz this counter cannot wrap within a run.
internal class Playout {
    var submitted = 0L
        private set
    var presented = 0L
        private set
    var purged = 0L
        private set
    private var base = 0L
    fun write(count: Int) { require(count >= 0); submitted += count }
    fun observe(head: Int): Long {
        val position = base + (head.toLong() and 0xffffffffL)
        require(position in presented..submitted && position >= base) { "Cursor AudioTrack inválido" }
        presented = position
        return submitted - presented
    }
    fun flush(head: Int) {
        purged += observe(head)
        base = submitted
        presented = base
    }
    fun summary() = "Cursor ${presented - purged} f · purga $purged f"
}

internal class Meter {
    var count = 0L
    private var squares = 0.0
    var peak = 0f
    var rails = 0L
    val rms get() = if (count == 0L) 0.0 else sqrt(squares / count)
    fun sample(value: Float) {
        require(value.isFinite() && value in -1f..1f) { "PCM inválido" }
        squares += value.toDouble() * value
        peak = max(peak, abs(value))
        if (value <= -1f || value >= 32767f / 32768) rails++
        count++
    }
}

internal class Output(val gen: Long, private val block: Int, private val report: (String) -> Unit) {
    val commands = Commands(gen)
    val stop = AtomicBoolean()
    @Volatile var volume = 0.15f
    private val meter = Meter()
    private var frames = 0L
    private var renders = 0L
    private var totalNs = 0L
    private var worstNs = 0L
    private var jitterNs = 0L
    private var gaps = 0L
    private var panicCount = 0L
    private var sent = 0L
    private var lastEvent = -1L
    var last = ""
        private set

    private fun track(): AudioTrack {
        val format = AudioFormat.Builder().setSampleRate(RATE)
            .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build()
        val min = AudioTrack.getMinBufferSize(RATE, format.channelMask, format.encoding)
        check(min in 1..262144) { "Buffer Android $min" }
        return AudioTrack.Builder().setAudioAttributes(AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setAudioFormat(format).setBufferSizeInBytes(max(min, block * 8 * 4))
            .setTransferMode(AudioTrack.MODE_STREAM).build()
    }

    fun stream(session: NativeSession) {
        val audio = track()
        try {
            check(audio.state == AudioTrack.STATE_INITIALIZED && audio.sampleRate == RATE &&
                audio.channelCount == 2 && audio.audioFormat == AudioFormat.ENCODING_PCM_FLOAT &&
                audio.bufferSizeInFrames in 1..32768) { "Formato Android rechazado" }
            val timing = Timing(block)
            var gain = Float.NaN
            var underruns = audio.underrunCount
            val pcm = FloatArray(block * 2)
            val result = RenderReport()
            val queue = Playout()
            val start = SystemClock.elapsedRealtime()
            val cpu = Debug.threadCpuTimeNanos()
            var nextReport = start
            var previous = 0L
            var warm = 0
            var priming = true
            val limit = 15L * RATE
            while (!stop.get() && frames + block <= limit) {
                val now = SystemClock.elapsedRealtime()
                check(now - start < 60000) { "Límite de 60 s" }
                if (warm == 0) session.begin(block)
                if (commands.takePanic()) {
                    session.panic()
                    panicCount++
                    check(commands.lost == 0L) { "FULL · cola llena · descartes ${commands.lost} · reinicializar" }
                    if (!priming) {
                        audio.pause()
                        queue.flush(audio.playbackHeadPosition)
                        audio.flush()
                        priming = true
                    }
                }
                if (frames > 0) {
                    var budget = 64
                    while (budget-- > 0) {
                        val note = commands.poll() ?: break
                        val status = session.event(note.gen, 0, 0, note.pitch, note.velocity, note.on)
                        check(status == DeliveryStatus.QUEUED) { "MIDI $status" }
                        sent++
                        lastEvent = frames
                    }
                }
                if (frames >= RATE && timing.samples == 0L) underruns = audio.underrunCount
                val t = System.nanoTime()
                session.renderAudio(frames, block, pcm, result)
                val elapsed = System.nanoTime() - t
                if (stop.get()) break
                val d = session.counters()
                check(d[2] == 0L) { "FM1 detenido" }
                if (frames == 0L && result.validFrames == 0) {
                    check(++warm < 64) { "Arranque sin PCM" }
                    continue
                }
                warm = 0
                gaps += result.discontinuities
                check(result.validFrames == block) { "PCM parcial ${result.validFrames}/$block · cortes $gaps" }
                totalNs += elapsed
                worstNs = max(worstNs, elapsed)
                renders++
                if (previous != 0L) jitterNs = max(jitterNs, abs(t - previous - block * 1000000000L / RATE))
                previous = t
                for (value in pcm) meter.sample(value)
                val desired = volume.coerceIn(0f, 1f)
                if (gain != desired) {
                    check(audio.setVolume(desired) == AudioTrack.SUCCESS)
                    gain = desired
                }
                var pos = 0
                val deadline = SystemClock.elapsedRealtime() + 1000
                while (pos < pcm.size && !stop.get()) {
                    val n = audio.write(pcm, pos, pcm.size - pos, AudioTrack.WRITE_NON_BLOCKING)
                    check(n >= 0 && n % 2 == 0) { "AudioTrack.write $n" }
                    if (n == 0) {
                        check(SystemClock.elapsedRealtime() < deadline) { "Salida sin avance" }
                        LockSupport.parkNanos(500000)
                    }
                    pos += n
                }
                // Prime a complete bounded block before initial play and after flush.
                if (priming && !stop.get()) {
                    audio.play()
                    priming = false
                }
                queue.write(pos / 2)
                if (pos == pcm.size) timing.record(frames, t, elapsed, System.nanoTime(), d, underruns)
                frames += pos / 2
                if (now >= nextReport || frames + block > limit) {
                    underruns = audio.underrunCount
                    val ms = max(1L, SystemClock.elapsedRealtime() - start)
                    val cpuPct = (Debug.threadCpuTimeNanos() - cpu) / (ms * 10000.0)
                    val ram = Runtime.getRuntime()
                    last = String.format(Locale.ROOT,
                        "F32 L/R · %d Hz · %d f · %d enviados · %d f/s host\n" +
                        "RMS %.5f · pico %.4f · rail %d\n" +
                        "Cortes %d · underruns %d · starved %d · FM1 %d ms\n" +
                        "Render %.2f / máx %.2f ms · jitter máx %.2f ms\n" +
                        "CPU hilo %.1f%% · heap JVM %d MiB · nativo %d MiB\n" +
                        "MIDI %d @ %d · panic %d · descartes %d",
                        RATE, block, frames, frames * 1000 / ms, meter.rms, meter.peak, meter.rails,
                        gaps, underruns, d[1], d[0], totalNs / renders / 1e6,
                        worstNs / 1e6, jitterNs / 1e6, cpuPct, (ram.totalMemory()-ram.freeMemory()) shr 20,
                        Debug.getNativeHeapAllocatedSize() shr 20, sent, lastEvent, panicCount, commands.lost)
                    last += "\n" + timing.summary(System.nanoTime(), underruns)
                    report(last)
                    nextReport = now + 500
                }
            }
            // Natural completion only. Stop and cancellation always take the fast path.
            if (!stop.get()) {
                val deadline = SystemClock.elapsedRealtime() + 1500
                while (!stop.get() && queue.observe(audio.playbackHeadPosition) > 0) {
                    check(SystemClock.elapsedRealtime() < deadline) { "Drenaje agotado · " + queue.summary() }
                    LockSupport.parkNanos(2000000)
                }
                last += "\n" + queue.summary()
            }
        } finally {
            try { if (audio.playState == AudioTrack.PLAYSTATE_PLAYING) audio.pause(); audio.flush() }
            finally { audio.release() }
        }
    }
}
