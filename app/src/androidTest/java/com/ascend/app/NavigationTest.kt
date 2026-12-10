package com.ascend.app

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Launches the real app and walks every tab and secondary module, failing on any crash. */
@RunWith(AndroidJUnit4::class)
class NavigationTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun tab(label: String) =
        rule.onNode(hasText(label) and hasClickAction() and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)).performClick()

    /** CI emulators render slower than local ones, so wait for the text instead of asserting immediately. */
    private fun waitForText(text: String) =
        rule.waitUntil(10_000) { rule.onAllNodesWithText(text, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun allTabsRender() {
        waitForText("Today")
        tab("Planner"); waitForText("Add block")
        tab("Career"); waitForText("Applied AI/ML Engineer by December 2027")
        tab("Money"); waitForText("Add expense")
        tab("You"); waitForText("Modules")
        tab("Home"); waitForText("Today")
    }

    @Test
    fun everySecondaryModuleOpensAndReturns() {
        rule.waitUntil(10_000) { rule.onAllNodesWithText("You").fetchSemanticsNodes().isNotEmpty() }
        val modules = listOf("Fitness", "Academics", "Nutrition", "Communication", "Grooming", "Posture", "Social confidence", "Analytics", "AI Coach", "Settings")
        modules.forEach { name ->
            tab("You")
            rule.onNode(hasScrollAction()).performScrollToNode(hasText(name) and hasClickAction())
            rule.onNode(hasText(name) and hasClickAction()).performClick()
            rule.waitForIdle()
            Espresso.pressBack()
            rule.waitForIdle()
        }
    }

    @Test
    fun focusSessionStartsPausesAndShowsCloudTimer() {
        waitForText("Today")
        tab("Career")
        rule.onNodeWithText("Learning timer").performClick()
        waitForText("Start focus")
        rule.onNodeWithText("Start focus").performClick()
        waitForText("of 60 min")
        rule.onNodeWithText("Pause").performClick()
        waitForText("Paused")
        // Leave the session cleanly so later tests start from Setup.
        rule.onNodeWithText("End").performClick()
        rule.onNodeWithText("Discard").performClick()
    }

    @Test
    fun quickAddLogsAnExpenseOnMoney() {
        waitForText("Today")
        tab("Money")
        waitForText("Add expense")
        rule.onNode(hasSetTextAction() and hasText("chai 20, 250ml water, 45m gym")).performTextInput("chai 20")
        rule.onNode(hasSetTextAction()).performImeAction()
        waitForText("Logged ₹20 in Food")
    }
}
