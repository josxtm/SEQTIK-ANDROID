package org.mwave.seqtik.lab

import java.util.Locale

// One per stream. All timestamps are monotonic deltas on the audio worker.
// The first second of submitted PCM stays in the global H16 metrics only.
internal class Timing(private val block: Int) {
    private var start = 0L
    private var initialUnderruns = 0
    var samples = 0L
        private set
    var late = 0L
        private set
    private var run = 0L
    private var pcm = 0L
    private var bridge = 0L
    private var output = 0L
    private var calls = 0L
    private var total = 0L

    fun record(before: Long, t: Long, renderNs: Long, done: Long, d: LongArray, underruns: Int) {
        if (before < RATE) return
        if (samples == 0L) {
            start = t
            initialUnderruns = underruns
        }
        samples++
        if (renderNs * RATE > block * 1_000_000_000L) late++
        total += renderNs
        run += d[3]
        pcm += d[4] - d[3]
        bridge += renderNs - d[4]
        calls += d[5]
        output += done - t - renderNs
    }

    fun summary(now: Long, underruns: Int): String {
        if (samples == 0L) return "011 · calentamiento"
        val us = 1000.0 * samples
        val framesNs = samples * block * 1_000_000_000L
        return String.format(Locale.ROOT,
            "011 · régimen %d f/s · render %d f/s · tarde %d/%d · U +%d\n" +
            "µs/b · SoC %.1f (%.1f llamadas) · PCM %.1f · puente %.1f · salida %.1f",
            framesNs / maxOf(1, now-start), framesNs / maxOf(1, total), late, samples,
            underruns-initialUnderruns, run/us, calls.toDouble()/samples, pcm/us, bridge/us, output/us)
    }
}
