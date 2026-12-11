package org.mwave.seqtik.probe

import android.graphics.Bitmap
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import org.junit.Rule
import org.junit.Test

class RouterVisualLifecycleTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun capture(name: String) {
        compose.waitForIdle()
        val folder = File(compose.activity.filesDir, "probe-evidence").apply { mkdirs() }
        File(folder, name).outputStream().use {
            InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
                .compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test fun routerControlsRemainReachableAfterBackgroundAndRecreation() {
        compose.onNodeWithTag("nav-connections").performClick()
        compose.waitUntil(5000) {
            compose.onAllNodesWithContentDescription("Emergencia MIDI: todas las rutas").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Conexiones MIDI", substring = false).assertIsDisplayed()
        capture("gui2-router-before-background.png")
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.onNodeWithText("Conexiones MIDI", substring = false).assertIsDisplayed()
        compose.onNodeWithContentDescription("Emergencia MIDI: todas las rutas").assertIsDisplayed()
        capture("gui2-router-after-resume.png")
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Conexiones MIDI", substring = false).assertIsDisplayed()
        compose.onNodeWithContentDescription("Emergencia MIDI: todas las rutas").assertIsDisplayed()
        capture("gui2-router-after-recreate.png")
    }
}
