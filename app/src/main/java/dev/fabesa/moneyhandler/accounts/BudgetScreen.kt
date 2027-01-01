package dev.fabesa.moneyhandler.accounts

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.fabesa.moneyhandler.R
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun monthLabel(month: YearMonth, locale: Locale): String =
    month.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale))

@Composable
private fun levelColor(level: BudgetLevel): Color {
    val dark = isSystemInDarkTheme()
    return when (level) {
        BudgetLevel.GREEN -> if (dark) Color(0xFF8AE1A3) else Color(0xFF196B35)
        BudgetLevel.ORANGE -> if (dark) Color(0xFFFFBD78) else Color(0xFFA34300)
        BudgetLevel.RED -> if (dark) Color(0xFFFFB4AB) else Color(0xFFB3261E)
    }
}

/** The bar is capped visually, but the true percentage and excess are still shown. */
@Composable
fun BudgetStatus(
    progress: BudgetProgress?,
    currency: AccountCurrency,
    locale: Locale,
    accountId: String
) {
    Column(Modifier.fillMaxWidth().testTag("budget_status_$accountId"),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (progress == null) {
            Text(stringResource(R.string.budget_none), style = MaterialTheme.typography.bodySmall)
            return@Column
        }
        val color = levelColor(progress.level)
        Text(stringResource(R.string.budget_month, monthLabel(progress.budget.month, locale)),
            style = MaterialTheme.typography.titleSmall)
        val status = stringResource(when (progress.level) {
            BudgetLevel.GREEN -> R.string.budget_green
            BudgetLevel.ORANGE -> R.string.budget_orange
            BudgetLevel.RED -> R.string.budget_red
        })
        Text(stringResource(R.string.budget_status, progress.formattedPercentage(locale), status),
            color = color, style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.testTag("budget_percent_$accountId"))
        LinearProgressIndicator(progress = { progress.progress }, color = color,
            modifier = Modifier.fillMaxWidth().testTag("budget_progress_$accountId"))
        Text(stringResource(R.string.budget_spent_target,
            AccountValidation.format(progress.spentMinor, currency, locale),
            AccountValidation.format(progress.budget.targetMinor, currency, locale)),
            style = MaterialTheme.typography.bodySmall)
        if (progress.excessMinor.signum() > 0) {
            Text(stringResource(R.string.budget_excess,
                AccountValidation.format(progress.excessMinor, currency, locale)),
                color = color, style = MaterialTheme.typography.bodySmall)
        } else {
            Text(stringResource(R.string.budget_remaining,
                AccountValidation.format(progress.remainingMinor, currency, locale)),
                style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun BudgetCard(model: AccountsViewModel, ledger: AccountLedger, locale: Locale) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            BudgetStatus(ledger.budgetProgress, ledger.account.currency, locale, ledger.account.id)
            OutlinedButton(
                onClick = model::startBudget,
                enabled = !model.movementSaving && !model.budgetSaving &&
                    model.movementKind == null && model.pendingDeletion == null && model.budgetMonth == null,
                modifier = Modifier.fillMaxWidth().testTag("edit_budget")
            ) {
                Text(stringResource(if (ledger.budgetProgress == null) R.string.budget_set else R.string.budget_edit))
            }
        }
    }
}

@Composable
fun BudgetDialog(model: AccountsViewModel, currency: AccountCurrency, locale: Locale) {
    val month = model.budgetMonth ?: return
    val inputError = model.budgetAttempted && MovementValidation.amount(model.budgetAmount) == null
    AlertDialog(
        onDismissRequest = model::cancelBudget,
        title = { Text(stringResource(R.string.budget_month, monthLabel(month, locale))) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.budget_scope))
                OutlinedTextField(
                    value = model.budgetAmount, onValueChange = model::changeBudgetAmount,
                    modifier = Modifier.fillMaxWidth().testTag("budget_amount"),
                    enabled = !model.budgetSaving && !model.budgetMonthChanged,
                    label = { Text(stringResource(R.string.budget_amount, currency.name)) },
                    singleLine = true, isError = inputError,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    supportingText = {
                        Text(stringResource(if (inputError) R.string.movement_amount_error else R.string.balance_hint))
                    }
                )
                if (model.ledger?.monthlyBudget != null) {
                    TextButton(onClick = model::removeBudget, enabled = !model.budgetSaving && !model.budgetMonthChanged,
                        modifier = Modifier.testTag("remove_budget")) {
                        Text(stringResource(R.string.budget_remove), color = MaterialTheme.colorScheme.error)
                    }
                }
                if (model.budgetMonthChanged) Text(stringResource(R.string.budget_month_changed), color = MaterialTheme.colorScheme.error)
                if (model.budgetError) Text(stringResource(R.string.budget_save_error), color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = model::saveBudget, enabled = !model.budgetSaving && !model.budgetMonthChanged,
                modifier = Modifier.testTag("save_budget")) {
                Text(stringResource(if (model.budgetSaving) R.string.saving else R.string.budget_save))
            }
        },
        dismissButton = {
            TextButton(onClick = model::cancelBudget, enabled = !model.budgetSaving,
                modifier = Modifier.testTag("cancel_budget")) { Text(stringResource(R.string.cancel)) }
        }
    )
}
