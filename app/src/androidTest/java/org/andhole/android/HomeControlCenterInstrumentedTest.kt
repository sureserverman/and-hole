package org.andhole.android

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.andhole.android.data.prefs.AppPreferences
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeControlCenterInstrumentedTest {
    @Before
    fun completeOnboarding() {
        runBlocking {
            AppPreferences(ApplicationProvider.getApplicationContext())
                .setOnboardingCompleted(true)
        }
    }

    @get:Rule
    val composeRule = createAndroidComposeRule<ComposeHostActivity>()

    @Test
    fun home_showsControlCenterCardsAndActions() {
        composeRule.onNodeWithTag("home_control_status_card", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("home_action_start", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("home_action_stop", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("home_action_refresh_lists", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("home_runtime_summary_card", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("home_counts_card", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("home_recent_blocked_card", useUnmergedTree = true).assertExists()
    }
}
