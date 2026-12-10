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

    val selected: Note? get() = draft.notes.find { it.id == selectedId }

    fun cursor(step: Int, pitch: Int) {
        if (busy) return
        cursorStep = step.coerceIn(0, draft.bars * 16 - 1)
        cursorPitch = pitch.coerceIn(0, 127)
    }

    fun tap(step: Int, pitch: Int) {
        if (busy) return
        cursor(step, pitch)
        val tick = cursorStep * PhraseEditor.STEP
        val matches = draft.notes.filter {
            it.pitch == cursorPitch && it.startTick < tick + PhraseEditor.STEP && it.endTick > tick
        }
        if (matches.isNotEmpty()) selectedId = matches.last().id
    }

    fun selectNext() {
        if (busy || draft.notes.isEmpty()) return
        val notes = draft.notes.sortedWith(compareBy<Note> { it.startTick }.thenBy { it.pitch }.thenBy { it.id })
        val index = notes.indexOfFirst { it.id == selectedId }
        val n = notes[(index + 1) % notes.size]
        selectedId = n.id
        cursor((n.startTick / PhraseEditor.STEP).toInt(), n.pitch)
    }

    private fun sync(message: String) {
        draft = editor.snapshot()
        if (selected == null) selectedId = null
        cursorStep = cursorStep.coerceIn(0, draft.bars * 16 - 1)
        canUndo = editor.canUndo()
        canRedo = editor.canRedo()
        status = message
    }

    private fun edit(message: String, action: () -> Boolean) {
        if (busy) return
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

    fun move() = edit("Nota desplazada") {
        selectedId?.let { editor.move(it, cursorStep * PhraseEditor.STEP, cursorPitch) } ?: false
    }
    fun delete() = edit("Nota eliminada") { selectedId?.let(editor::delete) ?: false }
    fun resize(steps: Int) = edit("Duración modificada") {
        selected?.let { editor.resize(it.id, it.endTick + steps * PhraseEditor.STEP) } ?: false
    }
    fun velocity(delta: Int) = edit("Intensidad modificada") {
        selected?.let { editor.velocity(it.id, (it.velocity + delta).coerceIn(1, 127)) } ?: false
    }
    fun quantize() = edit("Cuantización aplicada") {
        editor.quantize(selectedId?.let { setOf(it) } ?: draft.notes.map { it.id }.toSet())
    }
    fun applyScale(expected: EditorDraft, scale: ScaleSpec, selection: Set<String>?) {
        if (busy) return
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
        busy = true
        viewModelScope.launch {
            try {
                val restored: EditorDraft = withContext(Dispatchers.IO) {
                    val bytes = store.openRead().use { input ->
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
