package org.mwave.seqtik.probe

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EditorUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun click(text: String) {
        val node = compose.onNodeWithText(text, substring = false)
        if (text == "Deshacer" || text == "Rehacer") {
            // Fixed history bar: verify a genuinely visible, enabled target.
            node.assertIsDisplayed().assertIsEnabled().performTouchInput { click() }
        } else {
            node.performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()
        }
    }

    private fun awaitText(text: String) {
        try {
            compose.waitUntil(5000) {
                compose.onAllNodesWithText(text, substring = false).fetchSemanticsNodes().isNotEmpty()
            }
        } catch (e: ComposeTimeoutException) {
            compose.onRoot().printToLog("SEQTIK_EDITOR_TIMEOUT")
            throw AssertionError("Expected editor text: $text", e)
        }
    }

    @Test fun editUndoRedoSaveRestoreAndReturn() {
        compose.onNodeWithText("Abrir Piano roll F04").performClick()
        awaitText("PIANO ROLL")
        compose.onNodeWithText("PANIC").assertIsDisplayed()
        click("Añadir nota")
        awaitText("Notas: 1")
        click("Deshacer")
        awaitText("Notas: 0")
        compose.onNodeWithText("Deshacer", substring = false).assertIsNotEnabled()
        click("Rehacer")
        awaitText("Notas: 1")
        click("Guardar")
        awaitText("Borrador guardado")
        click("Añadir nota")
        awaitText("Notas: 2")
        click("Recuperar")
        awaitText("Borrador recuperado")
        awaitText("Notas: 1")
        compose.onNodeWithText("Volver", substring = false).performClick()
        compose.onNodeWithText("Abrir Router F03").assertIsDisplayed()
    }

    @Test fun scalePreviewCancelApplyAndUndoAreExplicit() {
        compose.onNodeWithText("Abrir Piano roll F04").performClick()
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

    @Test fun recreationPreservesDraftAndEditorNavigation() {
        compose.onNodeWithText("Abrir Piano roll F04").performClick()
        click("Añadir nota")
        awaitText("Notas: 1")
        compose.activityRule.scenario.recreate()
        awaitText("PIANO ROLL")
        awaitText("Notas: 1")
        click("Deshacer")
        awaitText("Notas: 0")
        compose.onNodeWithText("PANIC").assertIsDisplayed()
    }
}
