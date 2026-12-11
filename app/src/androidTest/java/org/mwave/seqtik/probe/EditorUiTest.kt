package org.mwave.seqtik.probe

import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mwave.seqtik.editor.DraftCodec
import org.mwave.seqtik.editor.EditorDraft
import org.mwave.seqtik.probe.editor.EditorViewModel
import org.mwave.seqtik.tik.Note

@RunWith(AndroidJUnit4::class)
class EditorUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun click(text: String) {
        val matcher =
            hasText(text, substring = false) or hasContentDescription(text, substring = false)
        if (compose.onAllNodes(matcher).fetchSemanticsNodes().isEmpty()) {
            compose
                .onNodeWithContentDescription("Más herramientas")
                .performScrollTo()
                .performClick()
        }
        val node = compose.onNode(matcher)
        if (text == "Deshacer" || text == "Rehacer")
            node.assertIsDisplayed().assertIsEnabled().performTouchInput { click() }
        else node.performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()
    }

    private fun openEditor() {
        compose.onNodeWithTag("nav-editor").assertIsSelected()
        awaitText("PIANO ROLL")
    }

    private fun model() = ViewModelProvider(compose.activity)[EditorViewModel::class.java]

    private fun point(step: Float, pitch: Int): Offset {
        var result = Offset.Zero
        compose.runOnIdle {
            val m = model()
            val density = compose.activity.resources.displayMetrics.density
            result =
                Offset(
                    (52 + (step - m.firstStep) * m.cellDp) * density,
                    (24 + (127 - pitch - m.firstRow + .5f) * m.rowDp) * density,
                )
        }
        return result
    }

    private fun grid() = compose.onNodeWithTag("piano-grid")

    private fun awaitText(text: String) {
        try {
            compose.waitUntil(5000) {
                compose
                    .onAllNodesWithText(text, substring = false)
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
        } catch (e: ComposeTimeoutException) {
            compose.onRoot().printToLog("SEQTIK_EDITOR_TIMEOUT")
            throw AssertionError("Expected editor text: $text", e)
        }
    }

    @Test
    fun editorProjectsAndInstalledIdentityDoNotChangeModeOrDraft() {
        openEditor()
        val before = compose.runOnIdle { model().draft }
        compose.onNodeWithTag("nav-projects").performScrollTo().performClick()
        compose.onNodeWithText("Proyecto JSON local").assertIsDisplayed()
        compose.onNodeWithText("Cerrar", substring = false).performClick()
        compose.onNodeWithTag("nav-editor").assertIsSelected()
        compose.onNodeWithTag("nav-build-info").performScrollTo().performClick()
        compose.onNodeWithText("Información de la APK").assertIsDisplayed()
        compose.waitUntil(15000) {
            compose.onAllNodes(hasText("SHA-256 APK base: ", substring = true))
                .fetchSemanticsNodes().any { node ->
                    node.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Text)
                        ?.any { Regex("SHA-256 APK base: [0-9a-f]{64}").matches(it.text) } == true
                }
        }
        compose.onNodeWithTag("installed-signer-sha").assertExists()
        compose.onNodeWithText("Cerrar información").performClick()
        compose.onNodeWithTag("nav-editor").assertIsSelected()
        compose.runOnIdle {
            assertEquals(before, model().draft)
            assertFalse(ViewModelProvider(compose.activity)[ProbeViewModel::class.java].routerMode)
        }
    }

    @Test
    fun editUndoRedoSaveRestoreAndReturn() {
        compose.onNodeWithTag("nav-editor").assertIsSelected()
        awaitText("PIANO ROLL")
        compose.onNodeWithText("PANIC").assertIsDisplayed()
        click("Añadir nota")
        awaitText("Notas: 1")
        click("Deshacer")
        awaitText("Notas: 0")
        compose.onNodeWithContentDescription("Deshacer").assertIsNotEnabled()
        click("Rehacer")
        awaitText("Notas: 1")
        click("Guardar")
        awaitText("Borrador guardado")
        click("Añadir nota")
        awaitText("Notas: 2")
        click("Recuperar")
        awaitText("Borrador recuperado")
        awaitText("Notas: 1")
        compose.onNodeWithContentDescription("Volver").performClick()
        compose.onNodeWithTag("nav-diagnostic").assertIsSelected()
    }

    @Test
    fun scalePreviewCancelApplyAndUndoAreExplicit() {
        compose.onNodeWithTag("nav-editor").assertIsSelected()
        awaitText("PIANO ROLL")
        click("Nota +")
        click("Añadir nota")
        awaitText("C♯4 · 240 ticks · Vel 100")
        click("SMART SCALE")
        awaitText("1 notas cambiarán")
        compose.onNodeWithText("Cancelar", substring = false).performClick()
        awaitText("C♯4 · 240 ticks · Vel 100")
        click("SMART SCALE")
        compose.onNodeWithText("Aplicar escala", substring = false).assertIsEnabled().performClick()
        awaitText("C4 · 240 ticks · Vel 100")
        awaitText("SMART SCALE · 1 notas cambiadas")
        click("Deshacer")
        awaitText("C♯4 · 240 ticks · Vel 100")
        click("Rehacer")
        awaitText("C4 · 240 ticks · Vel 100")
        awaitText("Notas: 1")
    }

    @Test
    fun recreationPreservesDraftAndEditorNavigation() {
        compose.onNodeWithTag("nav-editor").assertIsSelected()
        click("Añadir nota")
        awaitText("Notas: 1")
        compose.activityRule.scenario.recreate()
        awaitText("PIANO ROLL")
        awaitText("Notas: 1")
        click("Deshacer")
        awaitText("Notas: 0")
        compose.onNodeWithText("PANIC").assertIsDisplayed()
    }

    @Test
    fun pencilTapCreatesNoteAndDragCommitsOnceWithStableIdentity() {
        openEditor()
        val start = point(1.5f, 63)
        grid().performTouchInput { click(start) }
        var id = ""
        compose.runOnIdle {
            val n = model().draft.notes.single()
            id = n.id
            assertEquals(240L, n.startTick)
            assertEquals(63, n.pitch)
        }
        click("Seleccionar y mover")
        val destination = point(3.5f, 64)
        grid().performTouchInput {
            down(start)
            moveTo(destination)
        }
        compose.runOnIdle {
            assertEquals(240L, model().draft.notes.single().startTick)
            assertEquals(720L, model().previewNote!!.startTick)
        }
        grid().performTouchInput { up() }
        compose.runOnIdle {
            val n = model().draft.notes.single()
            assertEquals(id, n.id)
            assertEquals(720L, n.startTick)
            assertEquals(64, n.pitch)
        }
        click("Deshacer")
        compose.runOnIdle {
            assertEquals(240L, model().draft.notes.single().startTick)
            assertEquals(63, model().draft.notes.single().pitch)
        }
        click("Deshacer")
        awaitText("Notas: 0")
        click("Rehacer")
        awaitText("Notas: 1")
    }

    @Test
    fun offGridPitchDragPreservesExactTimingAndUndoWhileHorizontalDragSnaps() {
        openEditor()
        val original = Note("off-grid", 119, 439, 63, 83)
        val file = File(compose.activity.filesDir, "seqtik-editor-f04.sqd")
        val previous = file.takeIf { it.isFile }?.readBytes()
        try {
            file.writeBytes(DraftCodec.encode(EditorDraft(1, listOf(original))))
            click("Recuperar")
            awaitText("Borrador recuperado")
        } finally {
            if (previous == null) file.delete() else file.writeBytes(previous)
        }
        click("Seleccionar y mover")
        val start = point(.75f, 63)
        val vertical = point(.75f, 64)
        grid().performTouchInput {
            down(start)
            moveTo(vertical)
        }
        compose.runOnIdle {
            assertEquals(original, model().draft.notes.single())
            assertEquals(original.copy(pitch = 64), model().previewNote)
        }
        grid().performTouchInput { cancel() }
        compose.runOnIdle {
            assertEquals(original, model().draft.notes.single())
            assertNull(model().previewNote)
        }
        val drift = point(.95f, 64)
        grid().performTouchInput {
            down(start)
            moveTo(drift)
            up()
        }
        compose.runOnIdle { assertEquals(original.copy(pitch = 64), model().draft.notes.single()) }
        click("Deshacer")
        compose.runOnIdle { assertEquals(original, model().draft.notes.single()) }

        val horizontal = point(1.75f, 63)
        grid().performTouchInput {
            down(start)
            moveTo(horizontal)
            up()
        }
        compose.runOnIdle {
            assertEquals(original.copy(startTick = 240, endTick = 560), model().draft.notes.single())
        }
        click("Deshacer")
        compose.runOnIdle { assertEquals(original, model().draft.notes.single()) }
    }

    @Test
    fun resizeGesturePreviewsAndUndoRestoresWholeDuration() {
        openEditor()
        val start = point(1.5f, 63)
        grid().performTouchInput { click(start) }
        click("Cambiar duración")
        val end = point(4.5f, 63)
        grid().performTouchInput {
            down(start)
            moveTo(end)
        }
        compose.runOnIdle {
            assertEquals(240L, model().selected!!.endTick - model().selected!!.startTick)
            assertEquals(1200L, model().previewNote!!.endTick)
        }
        grid().performTouchInput { up() }
        compose.runOnIdle { assertEquals(1200L, model().selected!!.endTick) }
        click("Deshacer")
        compose.runOnIdle { assertEquals(480L, model().selected!!.endTick) }
    }

    @Test
    fun cancelledTouchAndSecondPointerNeverCommitDraft() {
        openEditor()
        val start = point(1.5f, 63)
        val end = point(3.5f, 63)
        grid().performTouchInput {
            down(start)
            moveTo(end)
            cancel()
        }
        compose.runOnIdle {
            assertTrue(model().draft.notes.isEmpty())
            assertNull(model().previewNote)
            assertFalse(model().canUndo)
        }
        grid().performTouchInput {
            down(0, start)
            moveTo(0, end)
            down(1, pointForSecond(end))
            up(1)
            up(0)
        }
        compose.runOnIdle {
            assertTrue(model().draft.notes.isEmpty())
            assertNull(model().previewNote)
            assertFalse(model().canUndo)
        }
    }

    private fun pointForSecond(p: Offset) = p + Offset(15f, 25f)

    @Test
    fun twoFingerZoomAndHandPanNeverEditMusic() {
        openEditor()
        compose.runOnIdle { model().bars(7) }
        val center = point(3.5f, 63)
        var oldZoom = 0f
        compose.runOnIdle { oldZoom = model().cellDp }
        grid().performTouchInput {
            down(0, center - Offset(30f, 0f))
            down(1, center + Offset(30f, 0f))
            moveTo(0, center - Offset(60f, 0f))
            moveTo(1, center + Offset(60f, 0f))
            up(0)
            up(1)
        }
        compose.runOnIdle {
            assertTrue(model().cellDp > oldZoom)
            assertTrue(model().draft.notes.isEmpty())
            assertEquals(8, model().draft.bars)
        }
        click("Desplazar rejilla")
        var before = 0f
        compose.runOnIdle { before = model().firstStep }
        grid().performTouchInput { swipe(center, center - Offset(80f, 0f), 300) }
        compose.runOnIdle {
            assertTrue(model().firstStep > before)
            assertTrue(model().draft.notes.isEmpty())
        }
        click("Deshacer")
        compose.runOnIdle {
            assertEquals(1, model().draft.bars)
            assertTrue(model().draft.notes.isEmpty())
        }
    }

    @Test
    fun gestureBoundsStaleDraftAndRecreationAreSafe() {
        openEditor()
        compose.runOnIdle {
            val m = model()
            m.beginGesture(15, 127, null)
            m.updateGesture(999, 999)
            assertTrue(m.draft.notes.isEmpty())
            m.commitGesture()
            assertEquals(3840L, m.selected!!.endTick)
            m.tool(EditorViewModel.Tool.SELECT)
            m.beginGesture(15, 127, m.selectedId)
            m.updateGesture(-999, -999)
            m.commitGesture()
            assertEquals(0, m.selected!!.pitch)
            assertEquals(0L, m.selected!!.startTick)
            m.undo()
            assertEquals(127, m.selected!!.pitch)
            m.beginGesture(15, 127, m.selectedId)
            m.updateGesture(-2, -2)
            m.undo()
            m.commitGesture()
            assertTrue(m.draft.notes.isEmpty())
            m.tool(EditorViewModel.Tool.DRAW)
            m.beginGesture(1, 60, null)
        }
        compose.activityRule.scenario.recreate()
        compose.runOnIdle {
            assertTrue(model().draft.notes.isEmpty())
            assertNull(model().previewNote)
        }
    }

    @Test
    fun smartScaleSelectedScopeNamesAndHelpRemainExplicit() {
        openEditor()
        compose.runOnIdle {
            model().cursor(0, 61)
            model().add()
            model().cursor(2, 63)
            model().add()
        }
        click("SMART SCALE")
        compose.onNodeWithText("Toda la frase (2 notas)").assertExists()
        compose.onNodeWithContentDescription("Ayuda SMART SCALE").performClick()
        compose.onNodeWithText("Solo nota seleccionada").performScrollTo().performClick()
        compose.onNodeWithText("Alcance: D♯4 · 1 nota").performScrollTo().assertExists()
        compose.onNodeWithText("D♯4 → D4 (MIDI 63 → 62)").performScrollTo().assertExists()
        compose.onNodeWithText("Aplicar escala").performClick()
        compose.runOnIdle { assertEquals(listOf(61, 62), model().draft.notes.map { it.pitch }) }
        click("Deshacer")
        compose.runOnIdle { assertEquals(listOf(61, 63), model().draft.notes.map { it.pitch }) }
    }

    @Test
    fun allNumericToolsRemainReachableAndEquivalent() {
        openEditor()
        click("Añadir nota")
        click("Duración +")
        click("Vel −")
        click("Paso +")
        click("Nota +")
        click("Mover aquí")
        compose.runOnIdle {
            val n = model().selected!!
            assertEquals(240L, n.startTick)
            assertEquals(720L, n.endTick)
            assertEquals(61, n.pitch)
            assertEquals(92, n.velocity)
        }
        click("Compás +")
        click("Cuantizar")
        click("Zoom +")
        click("Zoom −")
        click("Siguiente nota")
        click("Borrar")
        awaitText("Notas: 0")
        click("Deshacer")
        awaitText("Notas: 1")
    }

    @Test
    fun capturePortraitLandscapeReturnAndLastTool() {
        openEditor()
        compose.runOnIdle {
            model().cursor(1, 63)
            model().add()
            model().cursor(4, 60)
            model().add()
            model().resize(2)
        }
        val folder = File(compose.activity.filesDir, "probe-evidence").apply { mkdirs() }
        for ((name, orientation) in
            listOf(
                "portrait" to ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
                "landscape" to ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
            )) {
            compose.activityRule.scenario.onActivity { it.requestedOrientation = orientation }
            compose.waitUntil(5000) {
                compose.activity.resources.configuration.orientation ==
                    if (name == "portrait") 1 else 2
            }
            compose.waitForIdle()
            grid().assertIsDisplayed()
            compose.onNodeWithText("PANIC").assertIsDisplayed()
            File(folder, "gui2-editor-$name.png").outputStream().use {
                compose
                    .onRoot()
                    .captureToImage()
                    .asAndroidBitmap()
                    .compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            File(folder, "gui2-display-$name.png").outputStream().use {
                InstrumentationRegistry.getInstrumentation()
                    .uiAutomation
                    .takeScreenshot()
                    .compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        }
        click("Recuperar") // last menu item remains reachable in landscape; never auto-load.
        compose.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
        compose.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        compose.waitForIdle()
        grid().assertIsDisplayed()
        compose.onNodeWithText("PANIC").assertIsDisplayed()
        compose.activityRule.scenario.onActivity {
            it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }
}
