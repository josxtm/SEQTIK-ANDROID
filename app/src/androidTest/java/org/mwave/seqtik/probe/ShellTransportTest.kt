package org.mwave.seqtik.probe

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.mwave.seqtik.probe.router.RouterState
import org.mwave.seqtik.probe.router.RouteConfirmation
import org.mwave.seqtik.probe.ui.SeqtikTheme
import org.mwave.seqtik.probe.ui.ShellTransport

class ShellTransportTest {
    @get:Rule val compose = createComposeRule()

    @Test fun transportRespectsProjectReadinessAndNeverInvokesImplicitCommands() {
        val state = mutableStateOf(RouterState(projectMode = true))
        val calls = mutableListOf<String>()
        compose.setContent {
            SeqtikTheme {
                ShellTransport(state.value, { calls.add("play") }, { calls.add("pause") },
                    { calls.add("stop") }, { calls.add("panic") })
            }
        }
        val play = compose.onNodeWithContentDescription("Reproducir proyecto")
        play.assertIsNotEnabled()
        compose.runOnIdle { state.value = state.value.copy(projectReady = true, projectBusy = true) }
        play.assertIsNotEnabled()
        compose.runOnIdle {
            state.value = state.value.copy(projectBusy = false,
                routeConfirmation = RouteConfirmation(7, emptyList(), emptyList()))
        }
        play.assertIsNotEnabled()
        compose.runOnIdle {
            state.value = state.value.copy(routeConfirmation = null)
            assertEquals(emptyList<String>(), calls)
        }
        play.assertIsEnabled().performClick()
        compose.onNodeWithContentDescription("Pausar transporte").performClick()
        compose.onNodeWithContentDescription("Detener transporte").performClick()
        compose.onNodeWithContentDescription("Emergencia MIDI: todas las rutas").performClick()
        compose.runOnIdle { assertEquals(listOf("play", "pause", "stop", "panic"), calls) }
    }
}
