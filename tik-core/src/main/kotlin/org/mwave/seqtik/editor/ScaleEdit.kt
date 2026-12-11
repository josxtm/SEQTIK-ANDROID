package org.mwave.seqtik.editor

import org.mwave.seqtik.smart.ScaleResult
import org.mwave.seqtik.smart.ScaleSpec
import org.mwave.seqtik.smart.SmartScale

/** One explicit editor transaction; no change means no history entry. */
fun PhraseEditor.applySmartScale(scale: ScaleSpec, selection: Set<String>? = null): ScaleResult {
    val result = SmartScale.apply(toPhrase(), scale, selection)
    if (result.changes.isNotEmpty()) {
        val before = snapshot()
        check(restore(before.copy(notes = result.quantized.notes))) { "Scale edit rejected" }
    }
    return result
}
