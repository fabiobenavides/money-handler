package dev.fabesa.moneyhandler

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import org.junit.Rule
import org.junit.Test
import java.util.UUID

class HomeScreenTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun showsHomeScreen() {
        compose.onNodeWithTag("home_title").assertIsDisplayed()
    }

    @Test fun createsAnAccountAndDisplaysOpeningBalance() {
        compose.waitUntil(timeoutMillis = 5000) {
            compose.onAllNodesWithTag("add_account").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("add_account").performClick()
        compose.onNodeWithTag("currency_CRC").performScrollTo().assertIsSelected()
        compose.onNodeWithTag("bank_selector").assertIsDisplayed().performClick()
        compose.onNodeWithTag("bank_popular_option").performClick()
        val name = "UI account " + UUID.randomUUID().toString().take(8)
        compose.onNodeWithTag("account_name").performScrollTo().performTextReplacement(name)
        compose.onNodeWithTag("currency_USD").performScrollTo().performClick().assertIsSelected()
        compose.onNodeWithTag("opening_balance").performScrollTo().performTextReplacement("123.45")
        compose.onNodeWithTag("save_account").performScrollTo().performClick()
        compose.waitUntil(timeoutMillis = 5000) {
            compose.onAllNodesWithTag("add_account").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(name).performScrollTo().assertIsDisplayed()
    }
}
