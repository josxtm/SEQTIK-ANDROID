package org.mwave.seqtik.probe

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import org.junit.Rule
import org.junit.Test

class RouterVisualLifecycleTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun routerControlsRemainReachableAfterBackgroundAndRecreation() {
        compose.onNodeWithText("Abrir Router F03").performClick()
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("PANIC GLOBAL · todas las rutas").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Router F03", substring = false).assertIsDisplayed()
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.onNodeWithText("Router F03", substring = false).assertIsDisplayed()
        compose.onNodeWithText("PANIC GLOBAL · todas las rutas").assertIsDisplayed()
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Router F03", substring = false).assertIsDisplayed()
        compose.onNodeWithText("PANIC GLOBAL · todas las rutas").assertIsDisplayed()
    }
}
