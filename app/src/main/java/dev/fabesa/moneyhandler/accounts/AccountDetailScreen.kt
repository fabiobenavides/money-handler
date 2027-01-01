package dev.fabesa.moneyhandler.accounts

import android.app.DatePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.fabesa.moneyhandler.R
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

private fun formatDate(date: LocalDate, locale: Locale): String =
    date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))

@Composable
fun AccountDetailScreen(model: AccountsViewModel, insets: PaddingValues) {
    val account = model.selectedAccount ?: return
    val locale = LocalConfiguration.current.locales[0]
    val ledger = model.ledger
    Column(
        modifier = Modifier.fillMaxSize().padding(insets).imePadding()
    ) {
        // The account and current balance stay visible while its movement history scrolls.
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            OutlinedButton(onClick = model::closeAccount, enabled = !model.movementSaving && !model.budgetSaving) {
                Text(stringResource(R.string.back_accounts))
            }
            Text(account.name, style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.current_balance), style = MaterialTheme.typography.bodyMedium)
            Text(
                ledger?.let { AccountValidation.format(it.currentBalanceMinor, account.currency, locale) }
                    ?: stringResource(R.string.balance_unavailable),
                modifier = Modifier.testTag("current_balance"),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.headlineLarge
            )
            Text(stringResource(R.string.opening_balance_with_value,
                AccountValidation.format(account.openingBalanceMinor, account.currency, locale)),
                style = MaterialTheme.typography.bodySmall)
        }
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth().testTag("movement_history"),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (model.detailLoading) item { Text(stringResource(R.string.loading_movements)) }
            if (model.detailError) item {
                Text(stringResource(R.string.movements_load_error), color = MaterialTheme.colorScheme.error)
                Button(onClick = model::loadDetail) { Text(stringResource(R.string.retry)) }
            }
            if (!model.detailLoading && !model.detailError && ledger != null) {
                item {
                    if (model.movementKind == null) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { model.startMovement(MovementKind.CREDIT) },
                                modifier = Modifier.weight(1f).testTag("add_credit")) {
                                Text(stringResource(R.string.add_credit))
                            }
                            OutlinedButton(onClick = { model.startMovement(MovementKind.DEBIT) },
                                modifier = Modifier.weight(1f).testTag("add_debit")) {
                                Text(stringResource(R.string.add_debit))
                            }
                        }
                    } else {
                        MovementForm(model, locale)
                    }
                }
                if (model.movementKind == null) item { BudgetCard(model, ledger, locale) }
                item { Text(stringResource(R.string.history), style = MaterialTheme.typography.titleLarge) }
                if (ledger.days.isEmpty()) item { Text(stringResource(R.string.no_movements)) }
                ledger.days.forEach { day ->
                    item(key = "day_${day.date}") {
                        Text(formatDate(day.date, locale), style = MaterialTheme.typography.titleMedium)
                    }
                    items(day.movements, key = { "movement_${it.id}" }) { movement ->
                        Card(Modifier.fillMaxWidth().testTag("movement_card")) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(stringResource(if (movement.kind == MovementKind.CREDIT)
                                    R.string.credit else R.string.debit), style = MaterialTheme.typography.titleSmall)
                                Text(AccountValidation.format(movement.signedMinor, account.currency, locale),
                                    style = MaterialTheme.typography.titleMedium)
                                movement.reason?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                                TextButton(
                                    onClick = { model.requestDeletion(movement) },
                                    enabled = !model.movementSaving && !model.budgetSaving && model.budgetMonth == null && model.movementKind == null && model.pendingDeletion == null,
                                    modifier = Modifier.testTag("delete_movement_${movement.id}")
                                ) { Text(stringResource(R.string.delete_movement), color = MaterialTheme.colorScheme.error) }
                            }
                        }
                    }
                    item(key = "total_${day.date}") {
                        Card(Modifier.fillMaxWidth().testTag("day_summary")) {
                            Text(stringResource(R.string.daily_net,
                                AccountValidation.format(day.netMinor, account.currency, locale)),
                                modifier = Modifier.padding(14.dp),
                                style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
        }
    }
    BudgetDialog(model, account.currency, locale)
    model.pendingDeletion?.let { movement ->
        AlertDialog(
            onDismissRequest = model::cancelDeletion,
            title = { Text(stringResource(R.string.delete_movement_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.delete_movement_message,
                        AccountValidation.format(movement.signedMinor, account.currency, locale),
                        formatDate(movement.date, locale)))
                    movement.reason?.let { Text(it) }
                    if (model.deletionError) Text(stringResource(R.string.delete_movement_error),
                        color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                TextButton(onClick = model::confirmDeletion, enabled = !model.movementSaving,
                    modifier = Modifier.testTag("confirm_delete_movement")) {
                    Text(stringResource(if (model.movementSaving) R.string.saving else R.string.delete_movement),
                        color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = model::cancelDeletion, enabled = !model.movementSaving,
                    modifier = Modifier.testTag("cancel_delete_movement")) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun MovementForm(model: AccountsViewModel, locale: Locale) {
    val context = LocalContext.current
    val kind = model.movementKind ?: return
    val amountError = model.movementAttempted && MovementValidation.amount(model.movementAmount) == null
    val reasonError = model.movementAttempted && !MovementValidation.validReason(model.movementReason)
    val dateError = model.movementAttempted && !MovementValidation.validDate(model.movementDate, LocalDate.now())
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(if (kind == MovementKind.CREDIT) R.string.add_credit else R.string.add_debit),
                style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = model.movementAmount, onValueChange = model::changeMovementAmount,
                enabled = !model.movementSaving, singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("movement_amount"),
                label = { Text(stringResource(R.string.movement_amount)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                isError = amountError,
                supportingText = { Text(stringResource(if (amountError) R.string.movement_amount_error else R.string.balance_hint)) }
            )
            OutlinedTextField(
                value = model.movementReason, onValueChange = model::changeMovementReason,
                enabled = !model.movementSaving, singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("movement_reason"),
                label = { Text(stringResource(R.string.movement_reason)) }, isError = reasonError,
                supportingText = { if (reasonError) Text(stringResource(R.string.movement_reason_error)) }
            )
            Text(stringResource(R.string.movement_date))
            OutlinedButton(
                onClick = {
                    val date = model.movementDate
                    DatePickerDialog(context, { _, year, month, day ->
                        model.changeMovementDate(LocalDate.of(year, month + 1, day))
                    }, date.year, date.monthValue - 1, date.dayOfMonth).apply {
                        datePicker.maxDate = System.currentTimeMillis()
                        show()
                    }
                },
                enabled = !model.movementSaving,
                modifier = Modifier.fillMaxWidth().testTag("movement_date")
            ) { Text(formatDate(model.movementDate, locale)) }
            if (dateError) Text(stringResource(R.string.movement_date_error), color = MaterialTheme.colorScheme.error)
            if (model.movementError) Text(stringResource(R.string.movement_save_error), color = MaterialTheme.colorScheme.error)
            Button(onClick = model::saveMovement, enabled = !model.movementSaving,
                modifier = Modifier.fillMaxWidth().testTag("save_movement")) {
                Text(stringResource(if (model.movementSaving) R.string.saving else R.string.save_movement))
            }
            OutlinedButton(onClick = model::cancelMovement, enabled = !model.movementSaving,
                modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.cancel)) }
        }
    }
}
