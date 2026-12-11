package org.mwave.seqtik.probe

import android.graphics.Bitmap
import android.graphics.Color
import android.os.SystemClock
import android.util.Log
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class RouterVisualLifecycleTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    // Sample the central display region, excluding system bars. Require dark
    // theme pixels AND contrasting foreground; all-white/all-black frames fail.
    // These are coarse visual readiness checks, not a pixel-perfect golden test.
    private data class Frame(val dark: Double, val light: Double) {
        val ready: Boolean get() = dark >= 0.30 && light >= 0.001
    }

    private fun measure(bitmap: Bitmap): Frame {
        var dark = 0
        var light = 0
        var count = 0
        for (y in 1..60) for (x in 1..60) {
            val px = bitmap.getPixel(
                (bitmap.width * (0.10 + 0.80 * x / 61)).toInt(),
                (bitmap.height * (0.10 + 0.80 * y / 61)).toInt(),
            )
            val r = Color.red(px)
            val g = Color.green(px)
            val b = Color.blue(px)
            if (maxOf(r, g, b) <= 80) dark++
            if (minOf(r, g, b) >= 145) light++
            count++
        }
        return Frame(dark.toDouble() / count, light.toDouble() / count)
    }

    private fun save(bitmap: Bitmap, name: String) {
        val folder = File(compose.activity.filesDir, "probe-evidence").apply { mkdirs() }
        File(folder, name).outputStream().use {
            assertTrue("Cannot encode screenshot $name", bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }

    private fun checkControls() {
        compose.onNodeWithText("Conexiones MIDI", substring = false).assertIsDisplayed()
        compose.onNodeWithContentDescription("Emergencia MIDI: todas las rutas").assertIsDisplayed()
    }

    private fun captureSettled(stage: String) {
        compose.waitForIdle()
        checkControls()
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val started = SystemClock.elapsedRealtime()
        val deadline = started + 3000L
        var attempts = 0
        var consecutive = 0
        var lastReady = false
        do {
            val screen = requireNotNull(automation.takeScreenshot()) { "No display screenshot: $stage" }
            val frame = measure(screen)
            val elapsed = SystemClock.elapsedRealtime() - started
            attempts++
            // Preserve the first real screen even if blank; never replace it
            // with a later success frame. Retain the last frame on failure.
            if (attempts == 1) save(screen, "gui2-router-$stage-first.png")
            consecutive = if (frame.ready) consecutive + 1 else 0
            lastReady = consecutive >= 2 && elapsed <= 3000L
            Log.i("SEQTIK_VISUAL", "$stage attempt=$attempts elapsedMs=$elapsed dark=${frame.dark} light=${frame.light} ready=${frame.ready}")
            if (lastReady || elapsed >= 3000L) {
                save(screen, "gui2-router-$stage.png")
            }
            screen.recycle()
            if (lastReady || SystemClock.elapsedRealtime() >= deadline) break
            SystemClock.sleep(150)
        } while (true)
        // Capture Compose's own root separately; a good tree/render with a
        // blank display points to a different layer than a blank Compose root.
        val root = compose.onRoot().captureToImage().asAndroidBitmap()
        val rootFrame = measure(root)
        save(root, "gui2-router-$stage-compose.png")
        Log.i("SEQTIK_VISUAL", "$stage result=$lastReady attempts=$attempts rootDark=${rootFrame.dark} rootLight=${rootFrame.light}")
        assertTrue("Compose root not visually ready at $stage: $rootFrame", rootFrame.ready)
        assertTrue("Display not stably ready within 3000 ms at $stage", lastReady)
        checkControls()
    }

    @Test fun routerControlsRemainReachableAfterBackgroundAndRecreation() {
        compose.onNodeWithTag("nav-connections").performClick()
        compose.waitUntil(5000) {
            compose.onAllNodesWithContentDescription("Emergencia MIDI: todas las rutas").fetchSemanticsNodes().isNotEmpty()
        }
        captureSettled("before-background")
        repeat(3) { cycle ->
            compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
            compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
            captureSettled(if (cycle == 0) "after-resume" else "after-resume-${cycle + 1}")
        }
        compose.activityRule.scenario.recreate()
        captureSettled("after-recreate")
    }
}
