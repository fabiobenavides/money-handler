package dev.fabesa.moneyhandler.accounts

import java.math.BigInteger
import java.time.LocalDate

enum class MovementKind { CREDIT, DEBIT }

internal fun signedAmount(kind: MovementKind, amountMinor: Long): BigInteger =
    BigInteger.valueOf(amountMinor).let { if (kind == MovementKind.DEBIT) it.negate() else it }

data class AccountSummary(
    val account: BankAccount,
    val currentBalanceMinor: BigInteger,
    val budgetProgress: BudgetProgress? = null
)

data class AccountMovement(
    val id: Long,
    val accountId: String,
    val kind: MovementKind,
    val amountMinor: Long,
    val date: LocalDate,
    val reason: String?
) {
    init { require(amountMinor > 0) }
    val signedMinor: BigInteger
        get() = signedAmount(kind, amountMinor)
}

data class DayMovements(
    val date: LocalDate,
    val movements: List<AccountMovement>,
    val creditMinor: BigInteger,
    val debitMinor: BigInteger
) {
    val netMinor: BigInteger get() = creditMinor.subtract(debitMinor)
}

data class AccountLedger(
    val account: BankAccount,
    val movements: List<AccountMovement>,
    val monthlyBudget: MonthlyBudget? = null,
    val asOf: LocalDate = LocalDate.now()
) {
    init { require(movements.all { it.accountId == account.id }) }

    // Aggregation uses arbitrary-precision integers, avoiding overflow across valid recorded movements.
    val currentBalanceMinor: BigInteger = movements.fold(BigInteger.valueOf(account.openingBalanceMinor)) {
        balance, movement -> balance.add(movement.signedMinor)
    }

    val budgetProgress: BudgetProgress? = BudgetProgress.forMovements(monthlyBudget, asOf, movements)

    val days: List<DayMovements> = movements
        .sortedWith(compareByDescending<AccountMovement> { it.date }.thenByDescending { it.id })
        .groupBy { it.date }
        .map { (date, values) ->
            val credits = values.filter { it.kind == MovementKind.CREDIT }
                .fold(BigInteger.ZERO) { total, movement -> total.add(BigInteger.valueOf(movement.amountMinor)) }
            val debits = values.filter { it.kind == MovementKind.DEBIT }
                .fold(BigInteger.ZERO) { total, movement -> total.add(BigInteger.valueOf(movement.amountMinor)) }
            DayMovements(date, values, credits, debits)
        }
}

object MovementValidation {
    fun amount(raw: String): Long? = AccountValidation.openingBalance(raw)?.takeIf { it > 0 }
    fun validReason(raw: String): Boolean = raw.trim().let { it.length <= 160 && it.none(Char::isISOControl) }
    fun reason(raw: String): String? = raw.trim().takeIf { it.isNotEmpty() }
    fun validDate(date: LocalDate, today: LocalDate): Boolean = !date.isAfter(today)
}
