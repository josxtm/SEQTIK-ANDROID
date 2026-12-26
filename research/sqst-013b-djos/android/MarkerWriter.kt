package org.mwave.seqtik.soundlab

import android.net.Uri
import android.os.ParcelFileDescriptor
import java.security.MessageDigest

/** Only within LocalRoot.exclusive and a current admitted session. No audio or metadata leave SAF.
 * The controller validates schema, provenance and quality and performs pair readback before seal.
 * No general-purpose arbitrary destination or filename passed by the UI. */
internal class MarkerWriter(private val root: LocalRoot) {
    private fun putExact(name: String, data: ByteArray, max: Int): Uri {
        require(data.isNotEmpty() && data.size <= max)
        val uri = root.newChild(name, "application/octet-stream")
        val fd = requireNotNull(root.context.contentResolver.openFileDescriptor(uri, "rwt"))
        ParcelFileDescriptor.AutoCloseOutputStream(fd).use { out ->
            out.write(data); out.flush(); fd.fileDescriptor.sync()
        }
        val again = ByteArray(data.size)
        root.context.contentResolver.openInputStream(root.checkChild(uri)).use { maybe ->
            val input = requireNotNull(maybe)
            var cursor = 0
            while (cursor < again.size) {
                val n = input.read(again, cursor, again.size-cursor)
                require(n > 0) { "TRUNCATED_READBACK" }; cursor += n
            }
            require(input.read() == -1) { "TRAILING_DATA" }
        }
        require(MessageDigest.isEqual(data,again)) { "READBACK_MISMATCH" }
        return uri
    }
    fun stageSidecar(marker: CommitIndex.Marker, strictValidatedJson: ByteArray): Uri {
        require(SoundContract.hash(strictValidatedJson) == marker.sidecarSha())
        return putExact(marker.sidecarName(),strictValidatedJson,64*1024)
    }
    fun stageStamps(marker: CommitIndex.Marker, stampsJson: ByteArray): Uri {
        require(SoundContract.hash(stampsJson) == marker.stampsSha())
        return putExact(marker.stampsName(),stampsJson,2*1024*1024)
    }
    // Cancellation linearizes before entering this method under the controller's exclusive
    // publication lock. After the marker is complete and verified cancellation is too late.
    // Crash during marker: recovery revalidates the complete pair; partial marker never visible.
    fun publish(marker: CommitIndex.Marker, verified: SoundContract.Receipt,
                recipe: SoundContract.Recipe, current: SoundContract.LocalGrant,
                actualStampsSha: String, cancelled: () -> Boolean): Uri {
        current.verify()
        // Gate independently cross-checks all metadata; actual readback and admission must come
        // from the trusted controller, not an external JSON. Do not treat this as authentication.
        CommitIndex().admit(marker,recipe,verified,actualStampsSha,current)
        require(!cancelled()) { "CANCELLED" }
        val b = marker.encode()
        require(CommitIndex.Marker.parse(b)==marker)
        return putExact(marker.markerName(),b,512)
    }
}
