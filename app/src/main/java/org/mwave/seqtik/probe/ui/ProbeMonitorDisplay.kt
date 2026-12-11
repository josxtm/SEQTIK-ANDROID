package org.mwave.seqtik.probe.ui

import org.mwave.seqtik.probe.core.ProbeEvent

internal enum class MonitorKind(val label: String) {
    NOTES("Notas"), CLOCK("Reloj"), CONTROL("Control"), OTHER("Otros")
}

internal data class MonitorLine(val kind: MonitorKind, val text: String, val pulses: Int = 0)

private val NoteNames =
    listOf("Do", "Do♯", "Re", "Re♯", "Mi", "Fa", "Fa♯", "Sol", "Sol♯", "La", "La♯", "Si")

private val HexBytes = Regex("[0-9a-fA-F]{2}(?: [0-9a-fA-F]{2})*")

internal fun isProbeHexFragment(detail: String): Boolean =
    HexBytes.matches(detail.substringBefore(" …"))

private fun pulseLine(pulses: Int) = MonitorLine(MonitorKind.CLOCK, "Pulso MIDI ×$pulses", pulses)

/** Group only adjacent F8-only records on the same route/direction, before applying filters. */
internal fun groupProbeClock(
    records: List<Pair<ProbeEvent, List<MonitorLine>>>,
    advanced: Boolean,
): List<Pair<ProbeEvent, List<MonitorLine>>> {
    if (advanced) return records
    val grouped = mutableListOf<Pair<ProbeEvent, List<MonitorLine>>>()
    for ((event, lines) in records) {
        val pulses = lines.singleOrNull()?.pulses ?: 0
        val last = grouped.lastOrNull()
        val previous = last?.second?.singleOrNull()?.pulses ?: 0
        if (last != null && previous > 0 && pulses > 0 &&
            last.first.kind == event.kind && last.first.route == event.route
        ) {
            grouped[grouped.lastIndex] = event to listOf(pulseLine(previous + pulses))
        } else {
            grouped += event to lines
        }
    }
    return grouped
}

/**
 * Display only. The bounded Probe journal contains hex previews, not a lossless MIDI stream.
 * Without a per-open RX token and lossless callback bytes, never carry status or data across
 * journal rows (even if both rows have the same route alias).
 */
internal fun describeProbeEvent(event: ProbeEvent): List<MonitorLine> {
    if (event.kind != "RX" && event.kind != "TX")
        return listOf(MonitorLine(MonitorKind.OTHER, event.detail))

    val fragment = if (event.kind == "TX") event.detail.substringAfterLast(" · ") else event.detail
    val hex = fragment.substringBefore(" …")
    if (!HexBytes.matches(hex)) return listOf(MonitorLine(MonitorKind.OTHER, event.detail))
    val lines = mutableListOf<MonitorLine>()
    var channelStatus = 0
    var pendingStatus = 0
    var inSysex = false
    var incomplete = fragment != hex
    val data = ArrayList<Int>(2)
    var ticks = 0

    fun add(kind: MonitorKind, text: String) {
        lines += MonitorLine(kind, text)
    }

    for (word in hex.split(' ')) {
        val b = word.toInt(16)
        if (b >= 0xF8) {
            when (b) {
                0xF8 -> ticks++
                0xFA -> add(MonitorKind.CLOCK, "Inicio MIDI")
                0xFB -> add(MonitorKind.CLOCK, "Continuar MIDI")
                0xFC -> add(MonitorKind.CLOCK, "Parada MIDI")
                0xFE -> add(MonitorKind.OTHER, "Active Sensing")
                0xFF -> {
                    add(MonitorKind.OTHER, "Reset MIDI")
                    incomplete = incomplete || data.isNotEmpty() || inSysex
                    data.clear()
                    channelStatus = 0
                    pendingStatus = 0
                    inSysex = false
                }
                else -> add(MonitorKind.OTHER, "Tiempo real sin asignar")
            }
            continue
        }
        if (inSysex) {
            if (b == 0xF7) {
                inSysex = false
                add(MonitorKind.OTHER, "SysEx")
                continue
            }
            if (b < 0x80) continue
            inSysex = false
            incomplete = true
        }
        if (b >= 0x80) {
            incomplete = incomplete || data.isNotEmpty() || pendingStatus != 0
            data.clear()
            channelStatus = if (b < 0xF0) b else 0
            pendingStatus = 0
            when (b) {
                in 0x80..0xEF, 0xF1, 0xF2, 0xF3 -> pendingStatus = b
                0xF0 -> inSysex = true
                0xF6 -> add(MonitorKind.OTHER, "Petición de afinación")
                else -> incomplete = true
            }
            continue
        }
        val status = pendingStatus.takeIf { it != 0 } ?: channelStatus
        if (status == 0) {
            incomplete = true
            continue
        }
        data += b
        val type = status and 0xF0
        val size = if (type == 0xC0 || type == 0xD0 || status == 0xF1 || status == 0xF3) 1 else 2
        if (data.size != size) continue
        val channel = "canal ${(status and 15) + 1}"
        val value = data[0]
        when (type) {
            0x80, 0x90 -> {
                val note = "${NoteNames[value % 12]}${value / 12 - 1}"
                val action = if (type == 0x80 || data[1] == 0) "Off" else "On"
                add(MonitorKind.NOTES, "$note $action · $channel · vel ${data[1]}")
            }
            0xA0 -> add(MonitorKind.CONTROL, "Presión de nota · $channel")
            0xB0 -> add(MonitorKind.CONTROL, "CC $value = ${data[1]} · $channel")
            0xC0 -> add(MonitorKind.CONTROL, "Programa $value · $channel")
            0xD0 -> add(MonitorKind.CONTROL, "Presión de canal $value · $channel")
            0xE0 -> add(MonitorKind.CONTROL, "Pitch Bend ${(data[1] shl 7) + value - 8192} · $channel")
            else -> if (status == 0xF2) {
                add(MonitorKind.CLOCK, "Posición de canción ${(data[1] shl 7) + value}")
            } else {
                add(MonitorKind.OTHER, if (status == 0xF1) "MIDI Time Code" else "Selección de canción $value")
            }
        }
        data.clear()
        pendingStatus = 0
    }
    if (ticks > 0) lines += pulseLine(ticks)
    if (incomplete || data.isNotEmpty() || pendingStatus != 0 || inSysex)
        add(MonitorKind.OTHER, "Fragmento parcial · sin interpretar")
    return lines
}
