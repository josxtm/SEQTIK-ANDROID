package org.mwave.seqtik.probe

import android.graphics.Bitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Rule
import org.junit.Test

class RouterUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun routerOpensDisarmedAndExplainsPhysicalLimits() {
        compose.onNodeWithText("Abrir Router F03").performClick()
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("Router F03").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("PANIC GLOBAL · todas las rutas").assertIsDisplayed().performClick()
        compose.onNodeWithText("Ayuda router").performClick()
        compose.onNodeWithText("Ayuda router F03").assertIsDisplayed()
        compose.onNodeWithText("Entendido").performClick()
        val directory = File(compose.activity.filesDir, "probe-evidence").apply { mkdirs() }
        File(directory, "router-f03.png").outputStream().use {
            InstrumentationRegistry.getInstrumentation()
                .uiAutomation
                .takeScreenshot()
                .compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        compose.onNodeWithText("Play", substring = false).performScrollTo().performClick()
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("Conecta al menos un TX").fetchSemanticsNodes().isNotEmpty()
        }
    }
}
