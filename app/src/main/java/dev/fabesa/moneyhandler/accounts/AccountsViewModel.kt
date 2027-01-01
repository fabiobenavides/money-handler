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
import java.time.LocalDate
import java.time.YearMonth
import java.math.BigDecimal

class AccountsViewModel(application: Application) : AndroidViewModel(application) {
    private val store = AccountStore(application)

    var accounts by mutableStateOf<List<AccountSummary>>(emptyList())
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

    var selectedAccount by mutableStateOf<BankAccount?>(null)
        private set
    var ledger by mutableStateOf<AccountLedger?>(null)
        private set
    var detailLoading by mutableStateOf(false)
        private set
    var detailError by mutableStateOf(false)
        private set
    var movementKind by mutableStateOf<MovementKind?>(null)
        private set
    var movementAmount by mutableStateOf("")
        private set
    var movementReason by mutableStateOf("")
        private set
    var movementDate by mutableStateOf(LocalDate.now())
        private set
    var movementAttempted by mutableStateOf(false)
        private set
    var movementSaving by mutableStateOf(false)
        private set
    var movementError by mutableStateOf(false)
        private set
    var pendingDeletion by mutableStateOf<AccountMovement?>(null)
        private set
    var deletionError by mutableStateOf(false)
        private set
    var budgetMonth by mutableStateOf<YearMonth?>(null)
        private set
    var budgetAmount by mutableStateOf("")
        private set
    var budgetAttempted by mutableStateOf(false)
        private set
    var budgetSaving by mutableStateOf(false)
        private set
    var budgetError by mutableStateOf(false)
        private set
    var budgetMonthChanged by mutableStateOf(false)
        private set

    private var lastSummaryDate: LocalDate? = null
    private var detailGeneration = 0

    private fun applyLedger(updated: AccountLedger) {
        ledger = updated
        accounts = accounts.map {
            if (it.account.id == updated.account.id) AccountSummary(updated.account, updated.currentBalanceMinor, updated.budgetProgress)
            else it
        }
    }

    init { refresh() }

    fun refresh() {
        if (saving || selectedAccount != null) return
        loading = true
        failedLoad = false
        viewModelScope.launch {
            try {
                val date = LocalDate.now()
                accounts = withContext(Dispatchers.IO) { store.listSummaries(date) }
                lastSummaryDate = date
            }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { failedLoad = true }
            finally { loading = false }
        }
    }
    fun start() {
        if (loading || failedLoad || saving || selectedAccount != null) return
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
                accounts = withContext(Dispatchers.IO) { store.createWithSummaries(account) }
                lastSummaryDate = LocalDate.now()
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

    fun openAccount(account: BankAccount) {
        if (creating || saving || loading || failedLoad || movementSaving) return
        selectedAccount = account
        ledger = null
        movementKind = null
        loadDetail()
    }

    fun closeAccount() {
        if (movementSaving || budgetSaving) return
        if (budgetMonth != null) {
            cancelBudget()
            return
        }
        if (pendingDeletion != null) {
            cancelDeletion()
            return
        }
        if (movementKind != null) {
            cancelMovement()
            return
        }
        detailGeneration++
        selectedAccount = null
        ledger = null
        detailLoading = false
        detailError = false
        refreshDate()
    }

    /** Refresh on resume and periodically in the foreground if the calendar date changed. */
    fun refreshDate() {
        val date = LocalDate.now()
        if (selectedAccount == null) {
            if (!loading && !saving && !creating && lastSummaryDate != date) refresh()
        } else if (!detailLoading && !movementSaving && !budgetSaving &&
            movementKind == null && pendingDeletion == null && budgetMonth == null && ledger?.asOf != date) {
            loadDetail()
        }
    }

    fun loadDetail() {
        val id = selectedAccount?.id ?: return
        if (movementSaving || budgetSaving || budgetMonth != null) return
        val generation = ++detailGeneration
        detailLoading = true
        detailError = false
        viewModelScope.launch {
            try {
                val loaded = withContext(Dispatchers.IO) { store.ledger(id) }
                if (generation == detailGeneration) applyLedger(loaded)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (generation == detailGeneration) detailError = true
            } finally {
                if (generation == detailGeneration) detailLoading = false
            }
        }
    }

    fun startMovement(kind: MovementKind) {
        if (selectedAccount == null || ledger == null || detailLoading || detailError || movementSaving || budgetSaving || budgetMonth != null || pendingDeletion != null) return
        movementKind = kind
        movementAmount = ""
        movementReason = ""
        movementDate = LocalDate.now()
        movementAttempted = false
        movementError = false
    }

    fun cancelMovement() {
        if (movementSaving) return
        movementKind = null
        movementAmount = ""
        movementReason = ""
        movementError = false
    }

    fun changeMovementAmount(value: String) { if (!movementSaving) movementAmount = value.take(32) }
    fun changeMovementReason(value: String) { if (!movementSaving) movementReason = value.take(240) }
    fun changeMovementDate(value: LocalDate) {
        if (!movementSaving && MovementValidation.validDate(value, LocalDate.now())) movementDate = value
    }

    fun saveMovement() {
        val account = selectedAccount ?: return
        val kind = movementKind ?: return
        if (movementSaving || budgetSaving || budgetMonth != null || detailLoading || detailError || ledger == null) return
        movementAttempted = true
        movementError = false
        val amount = MovementValidation.amount(movementAmount) ?: return
        if (!MovementValidation.validReason(movementReason) ||
            !MovementValidation.validDate(movementDate, LocalDate.now())) return
        val reason = MovementValidation.reason(movementReason)
        val date = movementDate
        movementSaving = true
        viewModelScope.launch {
            try {
                applyLedger(withContext(Dispatchers.IO) { store.recordMovement(account.id, kind, amount, date, reason) })
                movementKind = null
                movementAmount = ""
                movementReason = ""
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                movementError = true
            } finally {
                movementSaving = false
            }
        }
    }

    fun requestDeletion(movement: AccountMovement) {
        if (movementSaving || budgetSaving || budgetMonth != null || detailLoading || detailError || movementKind != null ||
            pendingDeletion != null || selectedAccount?.id != movement.accountId ||
            ledger?.movements?.any { it == movement } != true) return
        pendingDeletion = movement
        deletionError = false
    }

    fun cancelDeletion() {
        if (!movementSaving) {
            pendingDeletion = null
            deletionError = false
        }
    }

    fun confirmDeletion() {
        val movement = pendingDeletion ?: return
        val account = selectedAccount ?: return
        if (movementSaving || budgetSaving || budgetMonth != null || detailLoading || detailError || account.id != movement.accountId) return
        movementSaving = true
        deletionError = false
        viewModelScope.launch {
            try {
                val updated = withContext(Dispatchers.IO) { store.deleteMovement(account.id, movement.id) }
                applyLedger(updated)
                pendingDeletion = null
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                deletionError = true
            } finally {
                movementSaving = false
            }
        }
    }
    fun startBudget() {
        val loaded = ledger ?: return
        if (selectedAccount?.id != loaded.account.id || detailLoading || detailError ||
            movementSaving || movementKind != null || pendingDeletion != null || budgetSaving) return
        val month = YearMonth.now()
        if (YearMonth.from(loaded.asOf) != month) {
            loadDetail()
            return
        }
        budgetMonth = month
        budgetAmount = loaded.monthlyBudget?.takeIf { it.month == month }?.let {
            BigDecimal.valueOf(it.targetMinor, 2).stripTrailingZeros().toPlainString()
        }.orEmpty()
        budgetAttempted = false
        budgetError = false
        budgetMonthChanged = false
    }

    fun changeBudgetAmount(value: String) {
        if (!budgetSaving && budgetMonth != null) budgetAmount = value.take(32)
    }

    fun cancelBudget() {
        if (budgetSaving) return
        budgetMonth = null
        budgetAmount = ""
        budgetAttempted = false
        budgetError = false
        budgetMonthChanged = false
        refreshDate()
    }

    fun saveBudget() {
        budgetAttempted = true
        val amount = MovementValidation.amount(budgetAmount) ?: return
        changeBudget(amount)
    }

    fun removeBudget() {
        if (ledger?.monthlyBudget == null) return
        changeBudget(null)
    }

    private fun changeBudget(amount: Long?) {
        val account = selectedAccount ?: return
        val month = budgetMonth ?: return
        if (budgetSaving || movementSaving || movementKind != null || pendingDeletion != null ||
            detailLoading || detailError || ledger == null) return
        budgetError = false
        budgetMonthChanged = YearMonth.now() != month
        if (budgetMonthChanged) return
        budgetSaving = true
        viewModelScope.launch {
            try {
                applyLedger(withContext(Dispatchers.IO) { store.setMonthlyBudget(account.id, month, amount) })
                budgetMonth = null
                budgetAmount = ""
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                budgetMonthChanged = YearMonth.now() != month
                budgetError = !budgetMonthChanged
            } finally { budgetSaving = false }
        }
    }
}
