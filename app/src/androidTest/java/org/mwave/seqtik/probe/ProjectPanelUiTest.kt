package org.mwave.seqtik.probe

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mwave.seqtik.editor.EditorDraft
import org.mwave.seqtik.multihead.HeadSettings
import org.mwave.seqtik.probe.router.*
import org.mwave.seqtik.probe.ui.SeqtikTheme
import org.mwave.seqtik.router.RouteView
import org.mwave.seqtik.tik.Note
import org.mwave.seqtik.tik.Rational

@RunWith(AndroidJUnit4::class)
class ProjectPanelUiTest {
    @get:Rule val compose = createComposeRule()

    private val draft = EditorDraft(1, listOf(Note("song", 0, 240, 55)))
    private val config = HeadConfiguration()
    private val row = RouterRow(
        "R1", "Instrumento A", emptyList(), emptyList(), 3, 0, null,
        RouteView("R1", "session-a", 1, true, setOf(3), 0, false, 0, emptySet(), "ARMED"), "",
    )
    private val state = mutableStateOf(RouterState(rows = listOf(row)))
    private val source = mutableStateOf(draft)
    private val submitted = mutableListOf<Pair<EditorDraft, List<HeadSettings>>>()

    private fun show() {
        compose.setContent {
            SeqtikTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    ProjectPanel(state.value, source.value, false, config) { d, h -> submitted += d to h }
                }
            }
        }
    }

    private fun tag(id: String) = compose.onNodeWithTag(id).performScrollTo()
    private fun route() {
        tag("select-project-route").performClick()
        compose.onNodeWithTag("project-route-option-R1").assertTextContains("Ruta R1 · Instrumento A · ch3").performClick()
    }

    @Test fun routeDiagramDistinguishesAssignmentsFromPreparedTx() {
        val displayed = mutableStateOf(row.copy(txPort = null, view = null))
        compose.setContent {
            SeqtikTheme { RouteDiagram(displayed.value) }
        }
        compose.onNodeWithTag("route-tx-R1").assertTextEquals("TX sin asignar")
        compose.onNodeWithTag("route-rx-R1").assertTextEquals("RX sin asignar")
        compose.runOnIdle { displayed.value = row.copy(rxPort = 1, view = null) }
        compose.onNodeWithTag("route-tx-R1").assertTextEquals("TX 1 · Sin preparar")
        compose.onNodeWithTag("route-rx-R1").assertTextEquals("RX 2 · Asignado")
        compose.runOnIdle { displayed.value = row.copy(rxPort = 1) }
        compose.onNodeWithTag("route-tx-R1").assertTextEquals("TX 1 · Preparado")
        compose.onNodeWithTag("route-rx-R1").assertTextEquals("RX 2 · Asignado")
        compose.runOnIdle {
            displayed.value = row.copy(view = row.view!!.copy(connected = false))
        }
        compose.onNodeWithTag("route-tx-R1").assertTextEquals("TX 1 · Sin preparar")
    }

    @Test fun explicitHeadRouteAndApplySubmitSnapshotNotPlay() {
        show()
        tag("apply-musical-project").assertIsNotEnabled()
        route()
        tag("head-B").performClick()
        tag("head-enabled").performClick()
        route()
        tag("head-rate").performClick()
        compose.onNodeWithTag("rate-1/2").performClick()
        tag("apply-musical-project").assertIsEnabled().performClick()
        compose.runOnIdle {
            assertEquals(1, submitted.size)
            assertEquals(draft, submitted.single().first)
            val h = submitted.single().second
            assertEquals(listOf("A", "B"), h.map { it.id })
            assertTrue(h.all { it.route == "R1" && it.channel == 3 })
            assertEquals(Rational.of(1, 2), h.last().rate)
        }
    }

    @Test fun sameNameAndChannelRoutesShowDistinctChoicesAndSubmitTheSelectedId() {
        val second = row.copy(
            id = "R2",
            view = RouteView("R2", "session-b", 1, true, setOf(3), 0, false, 0, emptySet(), "ARMED"),
        )
        state.value = RouterState(rows = listOf(row, second))
        show()

        tag("select-project-route").performClick()
        compose.onNodeWithTag("project-route-option-R1").assertTextContains("Ruta R1 · Instrumento A · ch3").assertIsDisplayed()
        compose.onNodeWithTag("project-route-option-R2").assertTextContains("Ruta R2 · Instrumento A · ch3").assertIsDisplayed().performClick()
        tag("select-project-route").assertTextContains("Ruta R2 · Instrumento A · ch3")
        tag("apply-musical-project").assertIsEnabled().performClick()

        compose.runOnIdle {
            val head = submitted.single().second.single()
            assertEquals("R2", head.route)
            assertEquals(3, head.channel)
        }
    }

    @Test fun pendingRouteConsentFreezesConfigurationAndApply() {
        show()
        route()
        tag("apply-musical-project").assertIsEnabled()
        compose.runOnIdle {
            state.value = RouterState(rows = listOf(row), projectMode = true,
                routeConfirmation = RouteConfirmation(7, listOf("A → Ruta R1 · Instrumento A · ch3"), listOf("Capacidad no verificada")))
        }
        tag("head-enabled").assertIsNotEnabled()
        tag("select-project-route").assertIsNotEnabled()
        tag("apply-musical-project").assertIsNotEnabled()
        compose.runOnIdle { state.value = RouterState(rows = listOf(row)) }
        tag("apply-musical-project").assertIsEnabled()
        compose.runOnIdle { assertTrue(submitted.isEmpty()) }
    }

    @Test fun lostRouteBusyAndAppliedStateDisableSubmission() {
        show()
        route()
        tag("apply-musical-project").assertIsEnabled()
        compose.runOnIdle { state.value = RouterState(rows = emptyList()) }
        tag("apply-musical-project").assertIsNotEnabled()
        compose.runOnIdle { state.value = RouterState(rows = listOf(row), projectBusy = true) }
        tag("apply-musical-project").assertIsNotEnabled()
        tag("head-enabled").assertIsNotEnabled()
        compose.runOnIdle { state.value = RouterState(rows = listOf(row), projectMode = true, projectReady = true) }
        tag("head-enabled").assertIsNotEnabled()
        tag("apply-musical-project").assertIsNotEnabled()
        compose.runOnIdle {
            state.value = RouterState(rows = listOf(row))
            source.value = EditorDraft(1, emptyList())
        }
        tag("apply-musical-project").assertIsNotEnabled()
        compose.runOnIdle { assertTrue(submitted.isEmpty()) }
    }
    @Test fun compactCardsExposeIndependentHeadStateAndKeepApplyExplicit() {
        show()
        compose.onNodeWithTag("head-state-A", useUnmergedTree = true).performScrollTo().assertTextContains("Sin preparar")
        compose.onNodeWithTag("head-state-B", useUnmergedTree = true).performScrollTo().assertTextContains("Apagado")
        route()
        compose.onNodeWithTag("head-state-A", useUnmergedTree = true).performScrollTo().assertTextContains("Preparado")
        tag("head-B").performClick()
        tag("head-enabled").performClick()
        compose.onNodeWithTag("head-state-B", useUnmergedTree = true).performScrollTo().assertTextContains("Sin preparar")
        route()
        tag("head-rate").performClick()
        compose.onNodeWithTag("rate-2").performClick()
        tag("head-A").performClick()
        tag("head-rate").assertTextContains("Vel. 1×")
        tag("head-B").performClick()
        tag("head-rate").assertTextContains("Vel. 2×")
        compose.runOnIdle {
            assertEquals(Rational.ONE, config.heads[0].rate)
            assertEquals(Rational.of(2), config.heads[1].rate)
            assertTrue(submitted.isEmpty())
        }
        tag("apply-musical-project").assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals(1, submitted.size) }
    }
}
