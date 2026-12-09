package com.codone.notiring

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** On-device UI tests: `./gradlew connectedDebugAndroidTest` (needs a phone or emulator). */
@RunWith(AndroidJUnit4::class)
class UiTest {
    @get:org.junit.Rule val compose = createComposeRule()

    private fun store() = Store(InstrumentationRegistry.getInstrumentation().targetContext)

    @Before fun clean() { store().resetAll() }

    @Test fun onboardingNextAdvancesAndSkipFinishes() {
        var done = false
        compose.setContent { NotiTheme { OnboardingScreen(store(), 0) { done = true } } }
        compose.onNodeWithText("NotiRing").assertIsDisplayed()
        compose.onNodeWithText("Next").performClick()
        compose.onNodeWithText("1. Let NotiRing read notifications").assertIsDisplayed()
        compose.onNodeWithText("Skip").performClick()
        assertTrue(done)
    }

    @Test fun ruleDialogSaveNeedsAName() {
        var saved: Rule? = null
        compose.setContent { NotiTheme { RuleDialog(Rule.blank(), {}, { saved = it }) } }
        compose.onNodeWithText("Save").assertIsNotEnabled()
        compose.onNodeWithText("Person / group name").performTextInput("Mom")
        compose.onNodeWithText("Save").assertIsEnabled().performClick()
        assertEquals("Mom", saved?.name)
    }

    @Test fun storeResetClearsRules() {
        val s = store()
        s.upsert(Rule.blank().copy(name = "Dad"))
        assertEquals(1, s.rules().size)
        s.resetAll()
        assertTrue(s.rules().isEmpty())
    }
}
