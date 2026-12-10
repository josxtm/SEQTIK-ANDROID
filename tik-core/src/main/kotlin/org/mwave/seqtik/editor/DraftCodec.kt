package org.mwave.seqtik.editor

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.zip.CRC32
import org.mwave.seqtik.tik.Note

/** Local F04 draft format, not the public F06 project/SMF interchange format. */
object DraftCodec {
    const val MAX_BYTES = 2 * 1024 * 1024
    private const val MAGIC = 0x53514431 // SQD1
    private const val VERSION = 1

    fun encode(draft: EditorDraft): ByteArray {
        val checked = PhraseEditor("draft", draft).snapshot()
        val payload = ByteArrayOutputStream()
        DataOutputStream(payload).use { out ->
            out.writeInt(MAGIC)
            out.writeInt(VERSION)
            out.writeInt(checked.bars)
            out.writeInt(checked.notes.size)
            checked.notes.forEach { n ->
                out.writeUTF(n.id)
                out.writeLong(n.startTick)
                out.writeLong(n.endTick)
                out.writeInt(n.pitch)
                out.writeInt(n.velocity)
            }
        }
        val body = payload.toByteArray()
        val result = ByteArrayOutputStream()
        DataOutputStream(result).use { out ->
            out.write(body)
            out.writeLong(CRC32().apply { update(body) }.value)
        }
        return result.toByteArray().also { require(it.size <= MAX_BYTES) }
    }

    fun decode(bytes: ByteArray): EditorDraft {
        require(bytes.size in 24..MAX_BYTES) { "Invalid draft size" }
        val bodySize = bytes.size - 8
        val expected = DataInputStream(ByteArrayInputStream(bytes, bodySize, 8)).use { it.readLong() }
        require(CRC32().apply { update(bytes, 0, bodySize) }.value == expected) { "Invalid draft CRC" }
        val draft = DataInputStream(ByteArrayInputStream(bytes, 0, bodySize)).use { input ->
            require(input.readInt() == MAGIC && input.readInt() == VERSION) { "Unsupported draft format" }
            val bars = input.readInt()
            val count = input.readInt()
            require(bars in 1..8 && count in 0..PhraseEditor.MAX_NOTES)
            val notes = List(count) {
                Note(input.readUTF(), input.readLong(), input.readLong(), input.readInt(), input.readInt())
            }
            require(input.read() == -1) { "Unexpected trailing bytes" }
            EditorDraft(bars, notes)
        }
        return PhraseEditor("draft", draft).snapshot()
    }
}
