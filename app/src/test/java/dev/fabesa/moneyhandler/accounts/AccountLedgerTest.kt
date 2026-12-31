package dev.fabesa.moneyhandler.accounts

import java.math.BigInteger
import java.time.LocalDate
import java.util.Locale
import org.junit.Assert.*
import org.junit.Test

class AccountLedgerTest {
    private val account = BankAccount("a", "A", Bank.BANCO_POPULAR, AccountCurrency.CRC, 10000)
    private val today = LocalDate.of(2026, 12, 31)
    private val yesterday = today.minusDays(1)
    private fun movement(id: Long, kind: MovementKind, amount: Long, day: LocalDate) =
        AccountMovement(id, account.id, kind, amount, day, null)

    @Test fun groupsDescendingAndComputesExactBalances() {
        val ledger = AccountLedger(account, listOf(
            movement(1, MovementKind.CREDIT, 2500, yesterday),
            movement(2, MovementKind.DEBIT, 1000, today),
            movement(3, MovementKind.CREDIT, 505, today),
            movement(4, MovementKind.DEBIT, 200, yesterday)
        ))
        assertEquals(BigInteger("11805"), ledger.currentBalanceMinor)
        assertEquals(listOf(today, yesterday), ledger.days.map { it.date })
        assertEquals(listOf(3L, 2L), ledger.days[0].movements.map { it.id })
        assertEquals(BigInteger("505"), ledger.days[0].creditMinor)
        assertEquals(BigInteger("1000"), ledger.days[0].debitMinor)
        assertEquals(BigInteger("-495"), ledger.days[0].netMinor)
        assertEquals(BigInteger("2300"), ledger.days[1].netMinor)
        assertEquals("CRC 118.05", AccountValidation.format(ledger.currentBalanceMinor, account.currency, Locale.US))
    }

    @Test fun emptyHistoryStartsAtOpeningBalanceAndDebitsMayOverdraw() {
        assertEquals(BigInteger("10000"), AccountLedger(account, emptyList()).currentBalanceMinor)
        assertTrue(AccountLedger(account, emptyList()).days.isEmpty())
        val ledger = AccountLedger(account, listOf(movement(1, MovementKind.DEBIT, 12000, today)))
        assertEquals(BigInteger("-2000"), ledger.currentBalanceMinor)
    }

    @Test fun largeTotalsDoNotOverflowLong() {
        val ledger = AccountLedger(account.copy(openingBalanceMinor = Long.MAX_VALUE), listOf(
            movement(1, MovementKind.CREDIT, Long.MAX_VALUE, today),
            movement(2, MovementKind.CREDIT, Long.MAX_VALUE, today)
        ))
        assertEquals(BigInteger.valueOf(Long.MAX_VALUE).multiply(BigInteger.valueOf(3)), ledger.currentBalanceMinor)
        assertEquals(BigInteger.valueOf(Long.MAX_VALUE).multiply(BigInteger.TWO), ledger.days.single().creditMinor)
    }

    @Test fun cannotMixDifferentAccounts() {
        assertThrows(IllegalArgumentException::class.java) {
            AccountLedger(account, listOf(movement(1, MovementKind.CREDIT, 100, today).copy(accountId = "b")))
        }
    }

    @Test fun validatesAmountsReasonsAndDate() {
        assertEquals(125L, MovementValidation.amount("1,25"))
        listOf("0", "-1", "1.234", "", "9e9").forEach { assertNull(MovementValidation.amount(it)) }
        assertTrue(MovementValidation.validReason(" "))
        assertNull(MovementValidation.reason(" "))
        assertEquals("Lunch", MovementValidation.reason(" Lunch "))
        assertFalse(MovementValidation.validReason("a".repeat(161)))
        assertFalse(MovementValidation.validReason("a\nb"))
        assertTrue(MovementValidation.validDate(yesterday, today))
        assertFalse(MovementValidation.validDate(today.plusDays(1), today))
    }
}
