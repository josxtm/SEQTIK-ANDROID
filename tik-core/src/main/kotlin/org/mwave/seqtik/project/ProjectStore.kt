package org.mwave.seqtik.project

import java.io.ByteArrayOutputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

/**
 * Local project-file storage. One instance/owner per trusted app-private directory.
 * Call on the I/O worker; no controller, session, MIDI or UI references.
 * A previous valid primary is copied byte-for-byte before replacing it.
 * A corrupt primary is never silently overwritten; the backup can be read explicitly.
 * Atomic rename is required, not emulated. File contents are synced before rename;
 * directory fsync / power-loss durability across both files is not guaranteed.
 */
class ProjectStore internal constructor(
    private val directory: Path,
    private val atomicReplace: (Path, Path) -> Unit,
) {
    constructor(directory: Path) : this(directory, { from, to ->
        Files.move(from, to, ATOMIC_MOVE, REPLACE_EXISTING)
    })
    private val primary = directory.resolve("project-v1.json")
    private val backup = directory.resolve("project-v1.previous.json")

    @Synchronized fun save(document: ProjectDocument) {
        val next = ProjectJson.encode(document)
        // Validate the existing file before making any change. An unreadable or corrupt
        // primary must not replace a known-good backup.
        val previous = try {
            readFile(primary)
        } catch (_: NoSuchFileException) {
            null
        }
        if (previous != null) {
            ProjectJson.decode(previous)
            if (previous.contentEquals(next)) return
            replace(backup, previous)
        }
        replace(primary, next)
    }

    @Synchronized fun load(): ProjectDocument = ProjectJson.decode(readFile(primary))

    @Synchronized fun loadBackup(): ProjectDocument = ProjectJson.decode(readFile(backup))

    /** Preview only: caller owns stream and must explicitly accept a decoded document.
     * No disk write, session mutation, auto-mapping, or fallback on invalid input.
     */
    fun inspectImport(input: InputStream): ProjectDocument =
        ProjectJson.decode(readBounded(input))

    private fun readFile(path: Path): ByteArray =
        Files.newInputStream(path).use { readBounded(it) }

    private fun replace(target: Path, bytes: ByteArray) {
        val temporary = Files.createTempFile(directory, ".seqtik-", ".tmp")
        try {
            FileOutputStream(temporary.toFile()).use { output ->
                output.write(bytes)
                output.fd.sync()
            }
            atomicReplace(temporary, target)
        } finally {
            // If rename succeeded the temporary name no longer exists.
            Files.deleteIfExists(temporary)
        }
    }

    private fun readBounded(input: InputStream): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            // Some non-file providers can return zero; avoid a busy loop.
            if (n == 0) {
                val one = input.read()
                if (one < 0) break
                require(out.size() < ProjectJson.MAX_BYTES) { "Project too large" }
                out.write(one)
            } else {
                require(n <= ProjectJson.MAX_BYTES - out.size()) { "Project too large" }
                out.write(buffer, 0, n)
            }
        }
        return out.toByteArray()
    }
}
