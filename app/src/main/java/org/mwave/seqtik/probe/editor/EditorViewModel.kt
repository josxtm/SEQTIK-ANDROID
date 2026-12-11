package org.mwave.seqtik.probe.editor

import android.app.Application
import android.util.AtomicFile
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.mwave.seqtik.editor.DraftCodec
import org.mwave.seqtik.editor.EditorDraft
import org.mwave.seqtik.editor.PhraseEditor
import org.mwave.seqtik.editor.applySmartScale
import org.mwave.seqtik.smart.ScaleSpec
import org.mwave.seqtik.tik.Note

/** Owner is the UI thread; only byte I/O and codec work run on Dispatchers.IO. */
class EditorViewModel(application: Application) : AndroidViewModel(application) {
    private val editor = PhraseEditor("editor-draft")
    private val store = AtomicFile(File(application.filesDir, "seqtik-editor-f04.sqd"))

    var draft by mutableStateOf(editor.snapshot())
        private set

    var selectedId by mutableStateOf<String?>(null)
        private set

    var cursorStep by mutableStateOf(0)
        private set

    var cursorPitch by mutableStateOf(60)
        private set

    var busy by mutableStateOf(false)
        private set

    var status by mutableStateOf("Borrador local · sin salida MIDI")
        private set

    var canUndo by mutableStateOf(false)
        private set

    var canRedo by mutableStateOf(false)
        private set

    val selected: Note?
        get() = draft.notes.find { it.id == selectedId }

    enum class Tool {
        DRAW,
        SELECT,
        RESIZE,
        PAN,
    }

    var tool by mutableStateOf(Tool.DRAW)
        private set

    var cellDp by mutableStateOf(40f)
        private set

    var rowDp by mutableStateOf(26f)
        private set

    var firstStep by mutableStateOf(0f)
        private set

    var firstRow by mutableStateOf(63f)
        private set

    var previewNote by mutableStateOf<Note?>(null)
        private set

    private data class Gesture(
        val base: EditorDraft,
        val original: Note,
        val create: Boolean,
        val resize: Boolean,
    )

    private var gesture: Gesture? = null

    fun tool(value: Tool) {
        cancelGesture()
        tool = value
    }

    fun viewport(step: Float, row: Float, cell: Float = cellDp, height: Float = rowDp) {
        firstStep = step.coerceIn(0f, (draft.bars * 16 - 1).toFloat())
        firstRow = row.coerceIn(0f, 127f)
        cellDp = cell.coerceIn(24f, 100f)
        rowDp = height.coerceIn(20f, 48f)
    }

    fun select(id: String?) {
        if (!busy) selectedId = id?.takeIf { id -> draft.notes.any { it.id == id } }
    }

    fun beginGesture(step: Int, pitch: Int, hitId: String?, resize: Boolean = false) {
        cancelGesture()
        if (busy || tool == Tool.PAN) return
        cursor(step, pitch)
        val hit = draft.notes.find { it.id == hitId }
        if (hit != null) selectedId = hit.id
        else if (tool != Tool.DRAW) {
            selectedId = null
            return
        }
        val note =
            hit
                ?: Note(
                    UUID.randomUUID().toString(),
                    cursorStep * PhraseEditor.STEP,
                    (cursorStep + 1) * PhraseEditor.STEP,
                    cursorPitch,
                    100,
                )
        gesture = Gesture(draft, note, hit == null, resize || tool == Tool.RESIZE)
        previewNote = note
    }

    fun updateGesture(deltaSteps: Int, deltaPitch: Int) {
        val g = gesture ?: return
        val n = g.original
        if (deltaSteps == 0) {
            // A vertical move (including horizontal drift below half a cell) keeps exact timing.
            previewNote =
                if (g.resize || g.create) n else n.copy(pitch = (n.pitch + deltaPitch).coerceIn(0, 127))
            return
        }
        val length = draft.bars * PhraseEditor.BAR
        previewNote =
            if (g.resize || g.create) {
                val end =
                    (((n.endTick + deltaSteps * PhraseEditor.STEP + PhraseEditor.STEP / 2) /
                            PhraseEditor.STEP) * PhraseEditor.STEP)
                        .coerceIn((n.startTick / PhraseEditor.STEP + 1) * PhraseEditor.STEP, length)
                n.copy(endTick = end)
            } else {
                val duration = n.endTick - n.startTick
                val last = ((length - duration) / PhraseEditor.STEP) * PhraseEditor.STEP
                val start =
                    (((n.startTick + deltaSteps * PhraseEditor.STEP + PhraseEditor.STEP / 2) /
                            PhraseEditor.STEP) * PhraseEditor.STEP)
                        .coerceIn(0, last)
                n.copy(
                    startTick = start,
                    endTick = start + duration,
                    pitch = (n.pitch + deltaPitch).coerceIn(0, 127),
                )
            }
    }

    fun commitGesture() {
        val g = gesture ?: return
        val candidate = previewNote ?: return cancelGesture()
        cancelGesture()
        if (busy || draft != g.base) {
            status = "Gesto cancelado: el borrador cambió"
            return
        }
        edit(
            if (g.create) "Nota añadida"
            else if (g.resize) "Duración modificada" else "Nota desplazada"
        ) {
            val notes =
                if (g.create) g.base.notes + candidate
                else g.base.notes.map { if (it.id == candidate.id) candidate else it }
            editor.restore(g.base.copy(notes = notes)).also { if (it) selectedId = candidate.id }
        }
        cursor((candidate.startTick / PhraseEditor.STEP).toInt(), candidate.pitch)
    }

    fun cancelGesture() {
        gesture = null
        previewNote = null
    }

    fun cursor(step: Int, pitch: Int) {
        if (busy) return
        cursorStep = step.coerceIn(0, draft.bars * 16 - 1)
        cursorPitch = pitch.coerceIn(0, 127)
    }

    fun tap(step: Int, pitch: Int) {
        if (busy) return
        cursor(step, pitch)
        val tick = cursorStep * PhraseEditor.STEP
        val matches =
            draft.notes.filter {
                it.pitch == cursorPitch &&
                    it.startTick < tick + PhraseEditor.STEP &&
                    it.endTick > tick
            }
        if (matches.isNotEmpty()) selectedId = matches.last().id
    }

    fun selectNext() {
        if (busy || draft.notes.isEmpty()) return
        val notes =
            draft.notes.sortedWith(
                compareBy<Note> { it.startTick }.thenBy { it.pitch }.thenBy { it.id }
            )
        val index = notes.indexOfFirst { it.id == selectedId }
        val n = notes[(index + 1) % notes.size]
        selectedId = n.id
        cursor((n.startTick / PhraseEditor.STEP).toInt(), n.pitch)
    }

    private fun sync(message: String) {
        draft = editor.snapshot()
        if (selected == null) selectedId = null
        cursorStep = cursorStep.coerceIn(0, draft.bars * 16 - 1)
        firstStep = firstStep.coerceIn(0f, (draft.bars * 16 - 1).toFloat())
        canUndo = editor.canUndo()
        canRedo = editor.canRedo()
        status = message
    }

    private fun edit(message: String, action: () -> Boolean) {
        if (busy) return
        cancelGesture()
        val changed = action()
        sync(if (changed) message else "Sin cambio: revisa selección y límites")
    }

    fun add() {
        if (busy) return
        val id = UUID.randomUUID().toString()
        val start = cursorStep * PhraseEditor.STEP
        edit("Nota añadida") {
            editor.insert(Note(id, start, start + PhraseEditor.STEP, cursorPitch, 100)).also {
                if (it) selectedId = id
            }
        }
    }

    fun move() =
        edit("Nota desplazada") {
            selectedId?.let { editor.move(it, cursorStep * PhraseEditor.STEP, cursorPitch) }
                ?: false
        }

    fun delete() = edit("Nota eliminada") { selectedId?.let(editor::delete) ?: false }

    fun resize(steps: Int) =
        edit("Duración modificada") {
            selected?.let { editor.resize(it.id, it.endTick + steps * PhraseEditor.STEP) } ?: false
        }

    fun velocity(delta: Int) =
        edit("Intensidad modificada") {
            selected?.let { editor.velocity(it.id, (it.velocity + delta).coerceIn(1, 127)) }
                ?: false
        }

    fun quantize() =
        edit("Cuantización aplicada") {
            editor.quantize(selectedId?.let { setOf(it) } ?: draft.notes.map { it.id }.toSet())
        }

    fun applyScale(expected: EditorDraft, scale: ScaleSpec, selection: Set<String>?) {
        if (busy) return
        cancelGesture()
        if (editor.snapshot() != expected) {
            status = "Borrador cambiado; revisa SMART SCALE de nuevo"
            return
        }
        try {
            val result = editor.applySmartScale(scale, selection)
            sync("SMART SCALE · ${result.changes.size} notas cambiadas")
            selected?.let { cursorPitch = it.pitch }
        } catch (_: IllegalArgumentException) {
            status = "SMART SCALE rechazado; borrador conservado"
        }
    }

    fun bars(delta: Int) = edit("Compases modificados") { editor.setBars(draft.bars + delta) }

    fun undo() = edit("Deshecho") { editor.undo() }

    fun redo() = edit("Rehecho") { editor.redo() }

    fun save() {
        if (busy) return
        cancelGesture()
        val snapshot = editor.snapshot()
        busy = true
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val bytes = DraftCodec.encode(snapshot)
                    val output = store.startWrite()
                    try {
                        output.write(bytes)
                        store.finishWrite(output)
                    } catch (e: Exception) {
                        store.failWrite(output)
                        throw e
                    }
                }
                status = "Borrador guardado"
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                status = "No se pudo guardar; borrador actual conservado"
            } finally {
                busy = false
            }
        }
    }

    fun load() {
        if (busy) return
        cancelGesture()
        busy = true
        viewModelScope.launch {
            try {
                val restored: EditorDraft =
                    withContext(Dispatchers.IO) {
                        val bytes =
                            store.openRead().use { input ->
                                val out = ByteArrayOutputStream()
                                val buffer = ByteArray(8192)
                                while (true) {
                                    val count = input.read(buffer)
                                    if (count < 0) break
                                    require(out.size() + count <= DraftCodec.MAX_BYTES)
                                    out.write(buffer, 0, count)
                                }
                                out.toByteArray()
                            }
                        DraftCodec.decode(bytes)
                    }
                editor.restore(restored)
                selectedId = null
                sync("Borrador recuperado")
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                status = "Borrador ausente o inválido; sesión actual conservada"
            } finally {
                busy = false
            }
        }
    }
}
