package dev.fabesa.moneyhandler.accounts

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class AccountsViewModel(application: Application) : AndroidViewModel(application) {
    private val store = AccountStore(application)

    var accounts by mutableStateOf<List<BankAccount>>(emptyList())
        private set
    var loading by mutableStateOf(true)
        private set
    var failedLoad by mutableStateOf(false)
        private set
    var saving by mutableStateOf(false)
        private set
    var failedSave by mutableStateOf(false)
        private set
    var creating by mutableStateOf(false)
        private set
    var name by mutableStateOf("")
        private set
    var balance by mutableStateOf("0")
        private set
    var bank by mutableStateOf(Bank.BANCO_POPULAR)
        private set
    var currency by mutableStateOf(AccountCurrency.CRC)
        private set
    var attempted by mutableStateOf(false)
        private set

    init { refresh() }

    fun refresh() {
        if (saving) return
        loading = true
        failedLoad = false
        viewModelScope.launch {
            try { accounts = withContext(Dispatchers.IO) { store.list() } }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { failedLoad = true }
            finally { loading = false }
        }
    }
    fun start() {
        if (loading || failedLoad || saving) return
        name = ""
        balance = "0"
        currency = AccountCurrency.CRC
        bank = Bank.BANCO_POPULAR
        attempted = false
        failedSave = false
        creating = true
    }
    fun cancel() {
        if (!saving) { creating = false; name = ""; balance = "0"; failedSave = false }
    }
    fun changeName(value: String) { if (!saving) name = value.take(120) }
    fun changeBalance(value: String) { if (!saving) balance = value.take(32) }
    fun selectBank(value: Bank) { if (!saving) bank = value }
    fun selectCurrency(value: AccountCurrency) { if (!saving) currency = value }

    fun save() {
        if (!creating || saving || loading || failedLoad) return
        attempted = true
        failedSave = false
        val validName = AccountValidation.name(name) ?: return
        val validBalance = AccountValidation.openingBalance(balance) ?: return
        val account = BankAccount(UUID.randomUUID().toString(), validName, bank, currency, validBalance)
        saving = true
        viewModelScope.launch {
            try {
                accounts = withContext(Dispatchers.IO) { store.create(account) }
                creating = false
                name = ""
                balance = "0"
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failedSave = true
            } finally { saving = false }
        }
    }
}
