package com.example

import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `main activity renders welcome screen on frame 0`() {
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Welcome to NEXCHAT").assertExists()
        composeTestRule.onNodeWithText("Continue").assertExists()
        composeTestRule.onNodeWithText("Login").assertDoesNotExist()
        composeTestRule.onNodeWithText("Create Account").assertDoesNotExist()
    }

    @Test
    fun `tapping continue opens login screen with skip`() {
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("welcome_get_started_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Sign in to NEXCHAT").assertExists()
        composeTestRule.onNodeWithText("Sign in with Google").assertExists()
        composeTestRule.onNodeWithTag("auth_skip_button").assertExists()
    }

    @Test
    fun `tapping skip on login opens guest preview home`() {
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("welcome_get_started_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("auth_skip_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("PREVIEW MODE").assertExists()
        composeTestRule.onNodeWithTag("guest_sign_in_button").assertExists()
    }
}

