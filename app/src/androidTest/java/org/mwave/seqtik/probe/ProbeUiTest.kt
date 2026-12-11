package org.mwave.seqtik.probe

import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Path
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.mwave.seqtik.probe.core.ProbeEvent
import org.mwave.seqtik.probe.ui.MonitorKind
import org.mwave.seqtik.probe.ui.describeProbeEvent
import org.mwave.seqtik.probe.ui.groupProbeClock
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class ProbeUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Before fun openDiagnostic() {
        compose.onNodeWithTag("nav-diagnostic").performClick()
        compose.onNodeWithTag("nav-diagnostic").assertIsSelected()
    }

    @Test
    fun disconnectedScreenHasSafeControlsAndHelp() {
        compose.onNodeWithText("SEQTIK").assertIsDisplayed()
        compose.onNodeWithText("PANIC · liberar canal 1").assertIsDisplayed().performClick()
        compose.onNodeWithText("Ayuda ⓘ", substring = false).performClick()
        compose.onNodeWithText("Ayuda MIDI Probe").assertIsDisplayed()
        compose.onNodeWithText("Volver al probe").performClick()
        compose.onNodeWithText("Probar C4 · 350 ms").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun channelSelectionSurvivesRecreation() {
        compose.onNodeWithText("Canal 1", substring = false).performScrollTo().performClick()
        compose.onNodeWithText("Canal 4", substring = false).performClick()
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("PANIC · liberar canal 4").fetchSemanticsNodes().isNotEmpty()
        }
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("PANIC · liberar canal 4").assertIsDisplayed()
    }

    @Test
    fun noteNamesRunningStatusAndRealtimeUseActualBytes() {
        val lines = describeProbeEvent(ProbeEvent(0, "USB 1", "RX", "92 3C F8 64 3D 00 F8"))
        assertEquals(
            listOf("Do4 On · canal 3 · vel 100", "Do♯4 Off · canal 3 · vel 0"),
            lines.filter { it.kind == MonitorKind.NOTES }.map { it.text },
        )
        assertEquals("Pulso MIDI ×2", lines.single { it.kind == MonitorKind.CLOCK }.text)
        val tx = describeProbeEvent(ProbeEvent(1, "USB 1", "TX", "PANIC · B2 7B 00"))
        assertEquals("CC 123 = 0 · canal 3", tx.single().text)
    }

    @Test
    fun partialOrLostCallbackCannotInventNotes() {
        fun decode(hex: String) = describeProbeEvent(ProbeEvent(0, "USB 1", "RX", hex))
        for (fragment in listOf("90 3C", "64", "3C 64 … (66 bytes)", "90 3C F1 00 64", "F0 3C F8 64 F7")) {
            assertTrue(decode(fragment).none { it.kind == MonitorKind.NOTES })
        }
        assertEquals(1, decode("F0 3C F8 64 F7").count { it.kind == MonitorKind.CLOCK })
        assertTrue(decode("2 fragmentos omitidos por límite de monitor").single().text.contains("omitidos"))
    }

    @Test
    fun onlyAdjacentClockRecordsFromSameRouteAreGrouped() {
        val events = listOf(
            ProbeEvent(0, "USB 1", "RX", "F8"),
            ProbeEvent(1, "USB 1", "RX", "F8 F8"),
            ProbeEvent(2, "USB 2", "RX", "F8"),
            ProbeEvent(3, "USB 2", "RX", "FA"),
            ProbeEvent(4, "USB 2", "RX", "F8"),
        ).map { it to describeProbeEvent(it) }
        assertEquals(listOf(3, 1, 0, 1), groupProbeClock(events, false).map { it.second.single().pulses })
        assertEquals(events, groupProbeClock(events, true))
    }

    @Test
    fun monitorFiltersDoNotHidePanicOrPretendAConnection() {
        compose.onNodeWithText("↓ RX —").assertIsDisplayed()
        compose.onNodeWithText("↑ TX —").assertIsDisplayed()
        compose.onNodeWithText("Todo", substring = false).performScrollTo().performClick()
        compose.onNodeWithText("Reloj", substring = false).performClick()
        compose.onNodeWithText("RX + TX", substring = false).performScrollTo().performClick()
        compose.onNodeWithText("RX", substring = false).performClick()
        compose.onNodeWithText("Avanzado").performScrollTo().performClick()
        compose.onNodeWithText("PANIC · liberar canal 1").performClick()
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("Sin puerto. Silencio físico sin confirmar").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Sin puerto. Silencio físico sin confirmar").assertExists()
    }

    private fun save(name: String, bitmap: Bitmap) {
        val folder = File(compose.activity.filesDir, "probe-evidence").apply { mkdirs() }
        File(folder, name).outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test
    fun capturePortraitLandscapeAndLauncherMasks() {
        compose.activityRule.scenario.onActivity {
            it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        compose.waitUntil(5000) {
            compose.activity.resources.configuration.orientation ==
                android.content.res.Configuration.ORIENTATION_PORTRAIT
        }
        compose.waitForIdle()
        compose.onNodeWithText("SEQTIK").assertIsDisplayed()
        save(
            "portrait.png",
            InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot(),
        )
        compose.activityRule.scenario.onActivity {
            it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        }
        compose.waitUntil(5000) {
            compose.activity.resources.configuration.orientation ==
                android.content.res.Configuration.ORIENTATION_LANDSCAPE
        }
        compose.waitForIdle()
        compose.onNodeWithText("PANIC · liberar canal 1").assertIsDisplayed()
        save(
            "landscape.png",
            InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot(),
        )
        val icon = compose.activity.packageManager.getApplicationIcon(compose.activity.packageName)
        assertTrue(icon is AdaptiveIconDrawable)
        for (circular in listOf(false, true)) {
            val bitmap = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            if (circular)
                canvas.clipPath(Path().apply { addCircle(96f, 96f, 96f, Path.Direction.CW) })
            icon.setBounds(0, 0, 192, 192)
            icon.draw(canvas)
            save(if (circular) "icon-circle.png" else "icon-system.png", bitmap)
        }
        compose.activityRule.scenario.onActivity {
            it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    @Test
    fun panicWithoutDeviceReportsUnconfirmedSilence() {
        compose.onNodeWithText("PANIC · liberar canal 1").performClick()
        compose.waitUntil(5000) {
            compose
                .onAllNodesWithText("Sin puerto. Silencio físico sin confirmar")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        compose
            .onNodeWithText("Sin puerto. Silencio físico sin confirmar")
            .performScrollTo()
            .assertExists()
    }
}
