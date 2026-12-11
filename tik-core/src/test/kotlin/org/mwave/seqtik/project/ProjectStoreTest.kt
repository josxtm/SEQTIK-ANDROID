package org.mwave.seqtik.project

import java.io.ByteArrayInputStream
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.mwave.seqtik.multihead.HeadSettings
import org.mwave.seqtik.tik.Note
import org.mwave.seqtik.tik.Phrase

class ProjectStoreTest {
    @get:Rule val folder = TemporaryFolder()
    private fun document(id: String) = ProjectDocument(id, "120",
        Phrase("p", 3840, listOf(Note("n", 0, 240, 60))),
        listOf(HeadSettings("A", "slot-1", 3)),
        listOf(LogicalRoute("slot-1", TransportHint.USB, InstrumentHint.FM1, 3)))

    @Test fun savesAndKeepsPreviousExactBytesAndNoOpDoesNotRotate() {
        val dir = folder.root.toPath()
        val store = ProjectStore(dir)
        val a = document("first")
        val b = document("second")
        store.save(a)
        assertEquals(a, store.load())
        assertThrows(NoSuchFileException::class.java) { store.loadBackup() }
        // Preserve the actual valid bytes, not a canonicalized re-encoding.
        val old = (" " + ProjectJson.encode(a).toString(Charsets.UTF_8) + "\n").toByteArray()
        Files.write(dir.resolve("project-v1.json"), old)
        store.save(b)
        assertEquals(b, store.load())
        assertEquals(a, store.loadBackup())
        assertArrayEquals(old, Files.readAllBytes(dir.resolve("project-v1.previous.json")))
        store.save(b)
        assertArrayEquals(old, Files.readAllBytes(dir.resolve("project-v1.previous.json")))
        assertEquals(setOf("project-v1.json", "project-v1.previous.json"), folder.root.list()!!.toSet())
    }

    @Test fun invalidSaveAndImportCannotReplaceFiles() {
        val dir = folder.root.toPath()
        val store = ProjectStore(dir)
        val a = document("a")
        val b = document("b")
        store.save(a); store.save(b)
        assertThrows(IllegalArgumentException::class.java) { store.save(b.copy(tempoBpm = "0")) }
        assertThrows(IllegalArgumentException::class.java) {
            store.inspectImport(ByteArrayInputStream("{".toByteArray()))
        }
        assertEquals(b, store.load())
        assertEquals(a, store.loadBackup())
    }

    @Test fun validImportIsPreviewOnlyAndKeepsLogicalSlots() {
        val store = ProjectStore(folder.root.toPath())
        store.save(document("current"))
        val incoming = document("incoming")
        assertEquals(incoming, store.inspectImport(ByteArrayInputStream(ProjectJson.encode(incoming))))
        assertEquals("slot-1", incoming.heads.single().route)
        assertEquals("current", store.load().id)
        assertThrows(NoSuchFileException::class.java) { store.loadBackup() }
    }

    @Test fun corruptedPrimaryIsNeverSilentlyReplacedOrUsedAsBackup() {
        val dir = folder.root.toPath()
        val store = ProjectStore(dir)
        store.save(document("a")); store.save(document("b"))
        val bad = "{bad".toByteArray()
        val primary = dir.resolve("project-v1.json")
        Files.write(primary, bad)
        assertThrows(IllegalArgumentException::class.java) { store.load() }
        assertThrows(IllegalArgumentException::class.java) { store.save(document("c")) }
        assertArrayEquals(bad, Files.readAllBytes(primary))
        assertEquals(document("a"), store.loadBackup())
    }

    @Test fun failedBackupReplacementLeavesPrimaryAndNoTemporaryFiles() {
        val dir = folder.root.toPath()
        val store = ProjectStore(dir)
        store.save(document("a"))
        val obstruction = Files.createDirectory(dir.resolve("project-v1.previous.json"))
        Files.write(obstruction.resolve("keep"), byteArrayOf(1))
        assertThrows(java.io.IOException::class.java) { store.save(document("b")) }
        assertEquals(document("a"), store.load())
        assertTrue(Files.exists(obstruction.resolve("keep")))
        assertEquals(setOf("project-v1.json", "project-v1.previous.json"), folder.root.list()!!.toSet())
    }

    @Test fun failedPrimaryReplacementAfterBackupRotationKeepsBothValid() {
        val dir = folder.root.toPath()
        val normal = ProjectStore(dir)
        normal.save(document("a"))
        normal.save(document("b"))
        val primary = dir.resolve("project-v1.json")
        val backup = dir.resolve("project-v1.previous.json")
        val before = Files.readAllBytes(primary)
        val failure = ProjectStore(dir) { from, to ->
            if (to == primary) throw java.io.IOException("Injected primary rename failure")
            Files.move(from, to, java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                java.nio.file.StandardCopyOption.REPLACE_EXISTING)
        }
        assertThrows(java.io.IOException::class.java) { failure.save(document("c")) }
        assertEquals(document("b"), normal.load())
        assertEquals(document("b"), normal.loadBackup())
        assertArrayEquals(before, Files.readAllBytes(primary))
        assertArrayEquals(before, Files.readAllBytes(backup))
        assertEquals(setOf("project-v1.json", "project-v1.previous.json"), folder.root.list()!!.toSet())
    }

    @Test fun oversizedInputRejectedBeforeCommit() {
        val store = ProjectStore(folder.root.toPath())
        store.save(document("a"))
        assertThrows(IllegalArgumentException::class.java) {
            store.inspectImport(ByteArrayInputStream(ByteArray(ProjectJson.MAX_BYTES + 1)))
        }
        assertEquals(document("a"), store.load())
    }
}
