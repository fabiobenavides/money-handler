package dev.fabesa.moneyhandler.accounts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.fabesa.moneyhandler.AppLanguage
import dev.fabesa.moneyhandler.R

@Composable
fun AccountsScreen(model: AccountsViewModel, insets: PaddingValues, language: AppLanguage, onLanguageChange: (AppLanguage) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(insets).imePadding(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(stringResource(R.string.home_title), Modifier.testTag("home_title"),
                style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppLanguage.entries.forEach { option ->
                    FilterChip(
                        selected = language == option,
                        onClick = { onLanguageChange(option) },
                        enabled = !model.saving,
                        label = { Text(stringResource(if (option == AppLanguage.ES)
                            R.string.language_spanish else R.string.language_english)) },
                        modifier = Modifier.testTag("language_${option.name}")
                    )
                }
            }
            Text(stringResource(R.string.accounts_title), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.accounts_privacy), style = MaterialTheme.typography.bodySmall)
        }
        if (model.loading) item { Text(stringResource(R.string.loading_accounts)) }
        if (model.failedLoad) {
            item {
                Text(stringResource(R.string.load_error), color = MaterialTheme.colorScheme.error)
                Button(onClick = model::refresh) { Text(stringResource(R.string.retry)) }
            }
        }
        if (!model.loading && !model.failedLoad) {
            item {
                if (!model.creating) {
                    Button(onClick = model::start, modifier = Modifier.fillMaxWidth().testTag("add_account")) {
                        Text(stringResource(R.string.create_account))
                    }
                } else {
                    AccountForm(model)
                }
            }
            if (model.accounts.isEmpty()) item { Text(stringResource(R.string.empty_accounts)) }
            items(model.accounts, key = { it.id }) { account ->
                Card(onClick = { model.openAccount(account) }, enabled = !model.creating && !model.saving,
                    modifier = Modifier.fillMaxWidth().testTag("account_card")) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(account.name, style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.bank_popular))
                        Text(stringResource(R.string.opening_balance))
                        Text(AccountValidation.format(account.openingBalanceMinor, account.currency, locale),
                            style = MaterialTheme.typography.headlineSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountForm(model: AccountsViewModel) {
    var bankMenu by remember { mutableStateOf(false) }
    val nameError = model.attempted && AccountValidation.name(model.name) == null
    val balanceError = model.attempted && AccountValidation.openingBalance(model.balance) == null
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.create_account), style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = model.name, onValueChange = model::changeName,
                modifier = Modifier.fillMaxWidth().testTag("account_name"),
                enabled = !model.saving, label = { Text(stringResource(R.string.account_name)) },
                singleLine = true, isError = nameError,
                supportingText = { if (nameError) Text(stringResource(R.string.name_error)) }
            )
            Text(stringResource(R.string.bank_label))
            Box {
                OutlinedButton(
                    onClick = { bankMenu = true },
                    enabled = !model.saving, modifier = Modifier.fillMaxWidth().testTag("bank_selector")
                ) { Text(stringResource(R.string.bank_popular)) }
                DropdownMenu(expanded = bankMenu, onDismissRequest = { bankMenu = false }) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.bank_popular)) }, modifier = Modifier.testTag("bank_popular_option"), onClick = {
                        model.selectBank(Bank.BANCO_POPULAR); bankMenu = false
                    })
                }
            }
            Text(stringResource(R.string.currency_label))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AccountCurrency.entries.forEach { currency ->
                    FilterChip(selected = model.currency == currency,
                        onClick = { model.selectCurrency(currency) },
                        enabled = !model.saving,
                        label = { Text(stringResource(if (currency == AccountCurrency.CRC)
                            R.string.currency_crc else R.string.currency_usd)) },
                        modifier = Modifier.testTag("currency_${currency.name}"))
                }
            }
            OutlinedTextField(
                value = model.balance, onValueChange = model::changeBalance,
                modifier = Modifier.fillMaxWidth().testTag("opening_balance"),
                enabled = !model.saving, singleLine = true,
                label = { Text(stringResource(R.string.opening_balance)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                isError = balanceError,
                supportingText = { Text(stringResource(if (balanceError) R.string.balance_error else R.string.balance_hint)) }
            )
            if (model.failedSave) Text(stringResource(R.string.save_error), color = MaterialTheme.colorScheme.error)
            Button(onClick = model::save, enabled = !model.saving,
                modifier = Modifier.fillMaxWidth().testTag("save_account")) {
                Text(stringResource(if (model.saving) R.string.saving else R.string.save_account))
            }
            OutlinedButton(onClick = model::cancel, enabled = !model.saving,
                modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.cancel)) }
        }
    }
}
