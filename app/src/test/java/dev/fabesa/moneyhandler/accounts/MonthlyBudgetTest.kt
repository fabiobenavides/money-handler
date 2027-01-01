package dev.fabesa.moneyhandler.accounts

import java.math.BigInteger
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import org.junit.Assert.*
import org.junit.Test

class MonthlyBudgetTest {
    private val date = LocalDate.of(2027, 1, 31)
    private val month = YearMonth.from(date)
    private val account = BankAccount("a", "Account", Bank.BANCO_POPULAR, AccountCurrency.CRC, 100000)
    private val target = MonthlyBudget(month, 5_000_000L) // CRC 50,000.00

    private fun progress(spent: Long) = BudgetProgress(target, BigInteger.valueOf(spent))

    @Test fun exactTrafficLightThresholds() {
        assertEquals(BudgetLevel.GREEN, progress(0).level)
        assertEquals(BudgetLevel.GREEN, progress(1_499_999).level)
        assertEquals(BudgetLevel.ORANGE, progress(1_500_000).level)
        assertEquals(BudgetLevel.ORANGE, progress(3_999_999).level)
        assertEquals(BudgetLevel.RED, progress(4_000_000).level)
        assertEquals(BudgetLevel.RED, progress(5_000_000).level)
        assertEquals(BigInteger.valueOf(29), progress(1_499_999).percentage)
        assertEquals("80%", progress(4_000_000).formattedPercentage(Locale.US))
        assertEquals(BigInteger.valueOf(1_000_000), progress(4_000_000).remainingMinor)
        assertEquals(BigInteger.ZERO, progress(6_000_000).remainingMinor)
        assertEquals(BigInteger.valueOf(1_000_000), progress(6_000_000).excessMinor)
        assertEquals(BigInteger.valueOf(120), progress(6_000_000).percentage)
        assertEquals(1f, progress(6_000_000).progress, 0f)
        assertEquals(.3f, progress(1_500_000).progress, .000001f)
    }

    @Test fun onlyDebitsInCurrentCalendarMonthCount() {
        val movements = listOf(
            AccountMovement(1, "a", MovementKind.DEBIT, 1_000_000, date.withDayOfMonth(1), null),
            AccountMovement(2, "a", MovementKind.DEBIT, 500_000, date, null),
            AccountMovement(3, "a", MovementKind.CREDIT, 20_000_000, date, null),
            AccountMovement(4, "a", MovementKind.DEBIT, 9_000_000, date.withDayOfMonth(1).minusDays(1), null),
            AccountMovement(5, "a", MovementKind.DEBIT, 12_000_000, date.plusDays(1), null)
        )
        val ledger = AccountLedger(account, movements, target, date)
        assertEquals(BigInteger.valueOf(1_500_000), ledger.budgetProgress?.spentMinor)
        assertEquals(BudgetLevel.ORANGE, ledger.budgetProgress?.level)
        assertEquals(BigInteger.valueOf(1_000_000), AccountLedger(account, movements, target, date.minusDays(1)).budgetProgress?.spentMinor)
        assertNull(AccountLedger(account, movements, target, date.plusDays(1)).budgetProgress)
        assertNull(AccountLedger(account, movements, null, date).budgetProgress)
        assertEquals(BigInteger.ZERO, AccountLedger(account, emptyList(), target, date).budgetProgress?.spentMinor)
    }

    @Test fun recalculatesWhenDebitIsDeletedOrTargetEditedWithoutChangingBalance() {
        val first = AccountMovement(1, "a", MovementKind.DEBIT, 1_500_000, date, null)
        val second = AccountMovement(2, "a", MovementKind.DEBIT, 2_500_000, date, null)
        val credit = AccountMovement(3, "a", MovementKind.CREDIT, 9_000_000, date, null)
        val full = AccountLedger(account, listOf(first, second, credit), target, date)
        assertEquals(BudgetLevel.RED, full.budgetProgress?.level)
        val deleted = full.copy(movements = full.movements.filter { it.id != second.id })
        assertEquals(BigInteger.valueOf(1_500_000), deleted.budgetProgress?.spentMinor)
        assertEquals(BudgetLevel.ORANGE, deleted.budgetProgress?.level)
        val edited = deleted.copy(monthlyBudget = target.copy(targetMinor = 6_000_000))
        assertEquals(BudgetLevel.GREEN, edited.budgetProgress?.level)
        assertEquals(deleted.currentBalanceMinor, edited.currentBalanceMinor)
        assertNull(edited.copy(monthlyBudget = null).budgetProgress)
        assertEquals(deleted.movements, edited.movements)
    }

    @Test fun exactAmountsAndArbitraryPrecision() {
        val huge = BigInteger.valueOf(Long.MAX_VALUE).multiply(BigInteger.valueOf(3))
        val p = BudgetProgress(MonthlyBudget(month, 1), huge)
        assertEquals(huge.multiply(BigInteger.valueOf(100)), p.percentage)
        assertEquals(BudgetLevel.RED, p.level)
        assertEquals(1f, p.progress, 0f)
        assertThrows(IllegalArgumentException::class.java) { MonthlyBudget(month, 0) }
        assertThrows(IllegalArgumentException::class.java) { BudgetProgress(target, BigInteger.valueOf(-1)) }
        assertEquals(125L, MovementValidation.amount("1,25"))
        assertNull(MovementValidation.amount("0"))
        assertNull(MovementValidation.amount("-1"))
        assertNull(MovementValidation.amount("1.001"))
    }
}
