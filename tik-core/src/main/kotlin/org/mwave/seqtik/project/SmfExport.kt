package org.mwave.seqtik.project

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream

/** Already-rendered finite note intervals. No clock, scheduler, file I/O or Android dependency. */
data class RenderedNote(
    val routeId: String,
    val channel: Int,
    val pitch: Int,
    val velocity: Int,
    val startTick: Long,
    val endTick: Long,
)

data class FinitePerformance(
    val durationTicks: Long,
    val tempoMicrosPerQuarter: Int,
    val notes: List<RenderedNote>,
)

data class SmfResult(val bytes: ByteArray, val trackRoutes: List<String>)

/**
 * SMF format 1, 960 PPQN, constant tempo and 4/4.
 * One conductor track and one track per logical route. Track labels are generic:
 * the private route mapping is returned separately, never embedded in the MIDI bytes.
 * Intervals are half-open. Same route/channel/pitch overlap is reference-counted;
 * coincident attacks use maximum velocity. At a full release/re-attack boundary,
 * OFF precedes ON. This exports a finite interpretation, not the generative project.
 */
object SmfExport {
    const val PPQN = 960
    const val MAX_DURATION = 256L * 4 * PPQN
    const val MAX_NOTES = 65_536
    const val MAX_ROUTES = 8

    private data class Key(val channel: Int, val pitch: Int)
    private data class Edge(val tick: Long, val key: Key, val on: Boolean, val velocity: Int)

    fun encode(performance: FinitePerformance): SmfResult {
        require(performance.durationTicks in 1..MAX_DURATION)
        require(performance.tempoMicrosPerQuarter in 1..0xFFFFFF)
        require(performance.notes.size <= MAX_NOTES)
        val notes = performance.notes.toList()
        notes.forEach {
            require(it.routeId.isNotBlank() && it.routeId.length <= 128)
            require(it.channel in 1..16 && it.pitch in 0..127 && it.velocity in 1..127)
            require(it.startTick >= 0 && it.endTick > it.startTick && it.endTick <= performance.durationTicks)
        }
        val routes = notes.map { it.routeId }.distinct().sorted()
        require(routes.size <= MAX_ROUTES)
        val output = ByteArrayOutputStream()
        DataOutputStream(output).use { out ->
            out.writeBytes("MThd")
            out.writeInt(6)
            out.writeShort(1)
            out.writeShort(1 + routes.size)
            out.writeShort(PPQN)
            writeTrack(out, conductor(performance))
            routes.forEachIndexed { index, route ->
                writeTrack(out, routeTrack(notes.filter { it.routeId == route }, performance.durationTicks, index + 1))
            }
        }
        return SmfResult(output.toByteArray(), routes)
    }

    private fun conductor(p: FinitePerformance): ByteArray = ByteArrayOutputStream().apply {
        meta(0, 0x03, "SEQTIK".toByteArray(Charsets.US_ASCII))
        val t = p.tempoMicrosPerQuarter
        meta(0, 0x51, byteArrayOf((t shr 16).toByte(), (t shr 8).toByte(), t.toByte()))
        meta(0, 0x58, byteArrayOf(4, 2, 24, 8))
        meta(p.durationTicks, 0x2F, byteArrayOf())
    }.toByteArray()

    private fun routeTrack(notes: List<RenderedNote>, duration: Long, index: Int): ByteArray {
        val edges = notes.flatMap { n ->
            val key = Key(n.channel, n.pitch)
            listOf(Edge(n.startTick, key, true, n.velocity), Edge(n.endTick, key, false, 0))
        }.sortedWith(compareBy<Edge> { it.tick }.thenBy { it.key.channel }.thenBy { it.key.pitch }.thenBy { it.on })
        val active = mutableMapOf<Key, Int>()
        val stream = ByteArrayOutputStream()
        stream.meta(0, 0x03, "Route $index".toByteArray(Charsets.US_ASCII))
        var previousTick = 0L
        var position = 0
        fun emit(tick: Long, key: Key, on: Boolean, velocity: Int) {
            stream.vlq(tick - previousTick)
            stream.write((if (on) 0x90 else 0x80) or (key.channel - 1))
            stream.write(key.pitch)
            stream.write(velocity)
            previousTick = tick
        }
        // Process all releases at each tick before any attacks (including different keys).
        while (position < edges.size) {
            val tick = edges[position].tick
            var end = position
            while (end < edges.size && edges[end].tick == tick) end++
            val groups = edges.subList(position, end).groupBy { it.key }
            groups.forEach { (key, list) ->
                val before = active[key] ?: 0
                val count = before - list.count { !it.on }
                check(count >= 0)
                if (before > 0 && count == 0) emit(tick, key, false, 0)
                if (count == 0) active.remove(key) else active[key] = count
            }
            groups.forEach { (key, list) ->
                val attacks = list.filter { it.on }
                if (attacks.isNotEmpty()) {
                    val before = active[key] ?: 0
                    if (before == 0) emit(tick, key, true, attacks.maxOf { it.velocity })
                    active[key] = before + attacks.size
                }
            }
            position = end
        }
        check(active.isEmpty())
        stream.meta(duration - previousTick, 0x2F, byteArrayOf())
        return stream.toByteArray()
    }

    private fun writeTrack(out: DataOutputStream, bytes: ByteArray) {
        out.writeBytes("MTrk")
        out.writeInt(bytes.size)
        out.write(bytes)
    }

    private fun ByteArrayOutputStream.meta(delta: Long, type: Int, data: ByteArray) {
        vlq(delta)
        write(0xFF)
        write(type)
        vlq(data.size.toLong())
        write(data)
    }

    private fun ByteArrayOutputStream.vlq(value: Long) {
        require(value in 0..0x0FFFFFFF)
        var v = value
        val groups = IntArray(4)
        var count = 0
        groups[count++] = (v and 127).toInt()
        v = v shr 7
        while (v != 0L) {
            groups[count++] = ((v and 127).toInt() or 128)
            v = v shr 7
        }
        for (i in count - 1 downTo 0) write(groups[i])
    }
}
