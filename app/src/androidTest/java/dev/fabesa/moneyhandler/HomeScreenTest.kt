package dev.fabesa.moneyhandler

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import org.junit.Rule
import org.junit.Test

class HomeScreenTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun showsHomeScreen() {
        compose.onNodeWithTag("home_title").assertIsDisplayed()
    }
}
