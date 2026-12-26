package org.mwave.seqtik.soundlab

import android.net.Uri
import android.os.ParcelFileDescriptor
import android.system.Os
import android.system.OsConstants
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.UUID

/** Proposed Android stream writer. Only called under LocalRoot.exclusive on admitted tablet.
 * No generated PCM, no temp elsewhere. Never marks a take playable itself. */
internal class WavStage private constructor(private val root: LocalRoot, val uri: Uri,
                                           private val fd: ParcelFileDescriptor) : AutoCloseable {
    private val out = ParcelFileDescriptor.AutoCloseOutputStream(fd)
    private val pcmHash = MessageDigest.getInstance("SHA-256")
    private var complete = false
    private var closed = false
    private var frameCount = 0L
    init {
        // Space for RIFF header only. Uncommitted files are invisible to the library.
        require(Os.lseek(fd.fileDescriptor, 0, OsConstants.SEEK_SET) == 0L)
        out.write(ByteArray(44))
    }
    fun append(interleaved: ShortArray, count: Int) {
        check(!closed && !complete)
        require(count in 2..16_384 && count % 2 == 0 && count <= interleaved.size)
        val next = Math.addExact(frameCount, count.toLong() / 2)
        SoundContract.pcmBytes(next)
        val b = ByteBuffer.allocate(count * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until count) b.putShort(interleaved[i])
        val raw = b.array()
        out.write(raw)
        pcmHash.update(raw)
        frameCount = next
    }
    data class Proof(val frames: Long, val bytes: Long, val pcmSha: String, val wavSha: String)
    // Finalize and independently read back. Caller still needs metadata/quality proof and durable marker.
    fun finish(): Proof {
        check(!closed && !complete)
        val bytes = SoundContract.pcmBytes(frameCount)
        val expectedPcm = pcmHash.digest()
        out.flush()
        require(Os.lseek(fd.fileDescriptor, 0, OsConstants.SEEK_SET) == 0L)
        out.write(SoundContract.header(frameCount))
        out.flush()
        fd.fileDescriptor.sync()
        close()
        val h = MessageDigest.getInstance("SHA-256")
        val p = MessageDigest.getInstance("SHA-256")
        val header = ByteArray(44)
        var got = 0L
        root.context.contentResolver.openInputStream(root.checkChild(uri)).use { maybe ->
            val input = requireNotNull(maybe)
            var pos = 0
            while (pos < header.size) {
                val n = input.read(header, pos, header.size - pos)
                require(n > 0) { "TRUNCATED_HEADER" }; pos += n
            }
            h.update(header)
            val chunk = ByteArray(32768)
            while (got < bytes) {
                val n = input.read(chunk, 0, minOf(chunk.size.toLong(), bytes-got).toInt())
                require(n > 0) { "TRUNCATED_PCM" }
                got += n; h.update(chunk, 0, n); p.update(chunk, 0, n)
            }
            require(input.read() == -1) { "TRAILING_BYTES" }
        }
        SoundContract.verifyHeader(header, frameCount, 44 + got)
        require(MessageDigest.isEqual(expectedPcm,p.digest())) { "PCM_CHANGED" }
        complete = true
        return Proof(frameCount,44+got,SoundContract.hex(expectedPcm),SoundContract.hex(h.digest()))
    }
    override fun close() { if (!closed) { closed = true; out.close() } }
    companion object {
        fun create(root: LocalRoot): WavStage {
            // Unique immutable attempt. No overwrite or provider rename required.
            val uri = root.newChild("take-"+UUID.randomUUID()+".wav","audio/wav")
            val fd = requireNotNull(root.context.contentResolver.openFileDescriptor(uri,"rwt"))
            try { return WavStage(root,uri,fd) } catch(t: Throwable) { fd.close(); throw t }
        }
    }
}
