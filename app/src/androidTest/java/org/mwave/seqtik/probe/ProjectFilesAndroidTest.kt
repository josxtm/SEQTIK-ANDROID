package org.mwave.seqtik.probe

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.mwave.seqtik.editor.EditorDraft
import org.mwave.seqtik.multihead.HeadSettings
import org.mwave.seqtik.probe.project.localProject
import org.mwave.seqtik.project.ProjectJson
import org.mwave.seqtik.project.ProjectStore
import org.mwave.seqtik.tik.Note
import java.nio.file.Files

@RunWith(AndroidJUnit4::class)
class ProjectFilesAndroidTest {
    @Test fun savesLogicalSnapshotOnAndroidAndReadsBackupWithoutSessionIds() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = Files.createTempDirectory(context.cacheDir.toPath(), "project-test-")
        try {
            val store = ProjectStore(directory)
            val draft = EditorDraft(1, listOf(Note("n", 0, 240, 60)))
            val heads = listOf(HeadSettings("A", "private-route-123", 3),
                HeadSettings("B", "private-route-123", 3, mute = true),
                HeadSettings("C", "", enabled = false))
            val first = localProject(draft, heads, emptyList())
            assertEquals(listOf("slot-1", "slot-1", ""), first.heads.map { it.route })
            assertEquals(1, first.routes.size)
            assertFalse(ProjectJson.encode(first).toString(Charsets.UTF_8).contains("private-route-123"))
            store.save(first)
            val second = localProject(draft.copy(notes = listOf(Note("n", 0, 240, 62))), heads, emptyList())
            store.save(second)
            assertEquals(second, store.load())
            assertEquals(first, store.loadBackup())
            assertEquals("private-route-123", heads.first().route)
        } finally {
            directory.toFile().deleteRecursively()
        }
    }
}
