package dev.fabesa.moneyhandler

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.assertTextEquals
import dev.fabesa.moneyhandler.accounts.AccountCurrency
import dev.fabesa.moneyhandler.accounts.AccountValidation
import dev.fabesa.moneyhandler.accounts.AccountStore
import dev.fabesa.moneyhandler.accounts.MovementKind
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTextReplacement
import org.junit.Rule
import org.junit.Test
import java.util.UUID

class HomeScreenTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun showsHomeScreen() {
        compose.onNodeWithTag("home_title").assertIsDisplayed()
    }

    @Test fun languageDefaultsToSpanishAndPersistsEnglishOrSpanish() {
        val prefs = compose.activity.getSharedPreferences(LANGUAGE_PREFERENCES, Context.MODE_PRIVATE)
        val original = prefs.getString(LANGUAGE_KEY, null)
        try {
            prefs.edit().remove(LANGUAGE_KEY).commit()
            compose.activityRule.scenario.recreate()
            compose.onNodeWithTag("language_ES").assertIsSelected()
            compose.onNodeWithText("Cuentas bancarias").assertIsDisplayed()
            compose.onNodeWithTag("language_EN").performClick()
            compose.waitUntil(timeoutMillis = 5000) {
                compose.onAllNodesWithText("Bank accounts").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("language_EN").assertIsSelected()
            compose.activityRule.scenario.recreate()
            compose.onNodeWithText("Bank accounts").assertIsDisplayed()
            compose.onNodeWithTag("language_ES").performClick()
            compose.waitUntil(timeoutMillis = 5000) {
                compose.onAllNodesWithText("Cuentas bancarias").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("language_ES").assertIsSelected()
        } finally {
            prefs.edit().apply { if (original == null) remove(LANGUAGE_KEY) else putString(LANGUAGE_KEY, original) }.commit()
            compose.activityRule.scenario.recreate()
        }
    }

    @Test fun createsAnAccountAndRecordsCreditsAndDebits() {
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
        compose.onNodeWithText(name).performScrollTo().assertIsDisplayed().performClick()
        val locale = compose.activity.resources.configuration.locales[0]
        fun formatted(minor: Long) = AccountValidation.format(minor, AccountCurrency.USD, locale)
        fun waitForBalance(minor: Long) {
            compose.waitUntil(timeoutMillis = 5000) {
                compose.onAllNodesWithText(formatted(minor)).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("current_balance").assertTextEquals(formatted(minor))
        }
        waitForBalance(12345L)
        compose.onNodeWithTag("movement_history").performScrollToNode(hasTestTag("edit_budget"))
        compose.onNodeWithTag("edit_budget").performClick()
        compose.onNodeWithTag("budget_amount").performTextReplacement("10")
        compose.onNodeWithTag("save_budget").performClick()
        compose.waitUntil(timeoutMillis = 5000) {
            AccountStore(compose.activity).listSummaries().any { it.account.name == name && it.budgetProgress?.budget?.targetMinor == 1000L }
        }
        compose.waitUntil(timeoutMillis = 5000) {
            compose.onAllNodesWithTag("save_budget").fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithTag("movement_history").performScrollToNode(hasTestTag("add_credit"))
        compose.onNodeWithTag("add_credit").performScrollTo().performClick()
        compose.onNodeWithTag("movement_amount").performScrollTo().performTextReplacement("10")
        compose.onNodeWithTag("movement_reason").performScrollTo().performTextReplacement("Test deposit")
        compose.onNodeWithTag("save_movement").performScrollTo().performClick()
        waitForBalance(13345L)
        compose.onNodeWithTag("add_debit").performScrollTo().performClick()
        compose.onNodeWithTag("movement_amount").performScrollTo().performTextReplacement("3.25")
        compose.onNodeWithTag("save_movement").performScrollTo().performClick()
        waitForBalance(13020L)
        val budgetAccountId = AccountStore(compose.activity).list().first { it.name == name }.id
        val budgetPercentTag = "budget_percent_$budgetAccountId"
        compose.onNodeWithTag("movement_history").performScrollToNode(hasTestTag(budgetPercentTag))
        compose.onNodeWithTag(budgetPercentTag).assertTextEquals(compose.activity.getString(R.string.budget_status, "32%", compose.activity.getString(R.string.budget_orange)))
        compose.onNodeWithTag("movement_history").performScrollToNode(hasTestTag("day_summary"))
        compose.onNodeWithText(compose.activity.getString(R.string.daily_net, formatted(675))).assertIsDisplayed()
        compose.onNodeWithTag("current_balance").assertIsDisplayed()
        // Recreate the Activity, preserving the navigation and reading the saved balance.
        compose.activityRule.scenario.recreate()
        waitForBalance(13020L)
        val store = AccountStore(compose.activity)
        val accountId = store.list().first { it.name == name }.id
        val debitId = store.ledger(accountId).movements.single { it.kind == MovementKind.DEBIT }.id
        val deleteTag = "delete_movement_$debitId"
        compose.onNodeWithTag("movement_history").performScrollToNode(hasTestTag(deleteTag))
        compose.onNodeWithTag(deleteTag).performClick()
        compose.onNodeWithTag("cancel_delete_movement").performClick()
        waitForBalance(13020L)
        compose.onNodeWithTag(deleteTag).performClick()
        compose.onNodeWithTag("confirm_delete_movement").performClick()
        waitForBalance(13345L)
        compose.onNodeWithTag("movement_history").performScrollToNode(hasTestTag("day_summary"))
        compose.onNodeWithText(compose.activity.getString(R.string.daily_net, formatted(1000))).assertIsDisplayed()
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.waitUntil(timeoutMillis = 5000) {
            compose.onAllNodesWithTag("accounts_list").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("accounts_list").performScrollToNode(hasText(name))
        compose.onNodeWithTag("account_balance_$accountId", useUnmergedTree = true).assertTextEquals(formatted(13345L))
        compose.onNodeWithTag(budgetPercentTag, useUnmergedTree = true).assertTextEquals(compose.activity.getString(R.string.budget_status, "0%", compose.activity.getString(R.string.budget_green)))
        compose.activityRule.scenario.recreate()
        compose.waitUntil(timeoutMillis = 5000) {
            compose.onAllNodesWithTag("add_account").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("accounts_list").performScrollToNode(hasText(name))
        compose.onNodeWithTag("account_balance_$accountId", useUnmergedTree = true).assertTextEquals(formatted(13345L))
    }
}
