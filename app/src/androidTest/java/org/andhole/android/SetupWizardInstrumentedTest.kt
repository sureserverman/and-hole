package org.andhole.android

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.andhole.android.data.prefs.AppPreferences
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.junit.runners.model.Statement

@RunWith(AndroidJUnit4::class)
class SetupWizardInstrumentedTest {

    // Reset prefs BEFORE the activity launches; otherwise the activity reads stale
    // `onboardingCompleted = true` from a prior test, and the post-launch flow re-emit
    // races with `composeRule.waitUntil` (BL-001).
    private val resetPrefsRule = TestRule { base, _ ->
        object : Statement() {
            override fun evaluate() {
                runBlocking {
                    val prefs = AppPreferences(ApplicationProvider.getApplicationContext())
                    prefs.setOnboardingCompleted(false)
                    prefs.setSetupClientMode("")
                    prefs.setSetupBindAllInterfacesDismissed(false)
                }
                base.evaluate()
            }
        }
    }

    private val composeRule = createAndroidComposeRule<ComposeHostActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(resetPrefsRule).around(composeRule)

    @Test
    fun onboarding_appearsWhenIncomplete_andCanBeDismissed() {
        composeRule.onNodeWithTag("setup_wizard_card", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("setup_mode_sing_box", useUnmergedTree = true).performClick()
        composeRule.onNodeWithTag("setup_complete_button", useUnmergedTree = true).performClick()
    }
}
