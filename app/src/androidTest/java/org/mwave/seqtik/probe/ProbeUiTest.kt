package org.mwave.seqtik.probe

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertTrue
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Path
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File

class ProbeUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun disconnectedScreenHasSafeControlsAndHelp() {
        compose.onNodeWithText("SEQTIK").assertIsDisplayed()
        compose.onNodeWithText("PANIC · liberar canal 1").assertIsDisplayed().performClick()
        compose.onNodeWithText("Ayuda", substring = false).performClick()
        compose.onNodeWithText("Ayuda MIDI Probe").assertIsDisplayed()
        compose.onNodeWithText("Volver al probe").performClick()
        compose.onNodeWithText("Probar C4 · 350 ms").performScrollTo().assertIsNotEnabled()
    }

    @Test fun channelSelectionSurvivesRecreation() {
        compose.onNodeWithText("Canal 1", substring = false).performScrollTo().performClick()
        compose.onNodeWithText("Canal 4", substring = false).performClick()
        compose.waitUntil(5000) { compose.onAllNodesWithText("PANIC · liberar canal 4").fetchSemanticsNodes().isNotEmpty() }
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("PANIC · liberar canal 4").assertIsDisplayed()
    }

    private fun save(name: String, bitmap: Bitmap) {
        val folder = File(compose.activity.filesDir, "probe-evidence").apply { mkdirs() }
        File(folder, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun capturePortraitLandscapeAndLauncherMasks() {
        compose.onNodeWithText("SEQTIK").assertIsDisplayed()
        save("portrait.png", InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        compose.activityRule.scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
        compose.waitForIdle()
        compose.onNodeWithText("PANIC · liberar canal 1").assertIsDisplayed()
        save("landscape.png", InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        val icon = compose.activity.packageManager.getApplicationIcon(compose.activity.packageName)
        assertTrue(icon is AdaptiveIconDrawable)
        for (circular in listOf(false, true)) {
            val bitmap = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            if (circular) canvas.clipPath(Path().apply { addCircle(96f, 96f, 96f, Path.Direction.CW) })
            icon.setBounds(0, 0, 192, 192)
            icon.draw(canvas)
            save(if (circular) "icon-circle.png" else "icon-system.png", bitmap)
        }
        compose.activityRule.scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }

    @Test fun panicWithoutDeviceReportsUnconfirmedSilence() {
        compose.onNodeWithText("PANIC · liberar canal 1").performClick()
        compose.onNodeWithText("Sin puerto. Silencio físico sin confirmar").performScrollTo().assertExists()
    }
}
