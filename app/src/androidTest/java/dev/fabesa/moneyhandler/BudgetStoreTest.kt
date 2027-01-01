package dev.fabesa.moneyhandler

import android.database.sqlite.SQLiteDatabase
import androidx.test.platform.app.InstrumentationRegistry
import dev.fabesa.moneyhandler.accounts.*
import java.math.BigInteger
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID
import org.junit.Assert.*
import org.junit.Test

class BudgetStoreTest {
    @Test fun accountScopedBudgetsPersistAndRecalculateAfterEditsDeletesAndMonthRollover() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "budget-test-${UUID.randomUUID()}.db"
        var date = LocalDate.of(2027, 1, 31)
        val month = YearMonth.from(date)
        try {
            val store = AccountStore(context, name) { date }
            store.create(BankAccount("a", "Colones", Bank.BANCO_POPULAR, AccountCurrency.CRC, 1_000_000))
            store.create(BankAccount("b", "Dollars", Bank.BANCO_POPULAR, AccountCurrency.USD, 1000))
            assertNull(store.ledger("a").budgetProgress)
            store.recordMovement("a", MovementKind.DEBIT, 1_500_000, date, null)
            store.recordMovement("a", MovementKind.DEBIT, 9_000_000, date.minusMonths(1), null)
            store.recordMovement("a", MovementKind.CREDIT, 9_000_000, date, null)
            store.recordMovement("b", MovementKind.DEBIT, 90, date, null)
            assertEquals(BudgetLevel.ORANGE, store.setMonthlyBudget("a", month, 5_000_000).budgetProgress?.level)
            assertEquals(BudgetLevel.RED, store.setMonthlyBudget("b", month, 100).budgetProgress?.level)
            val debit = store.recordMovement("a", MovementKind.DEBIT, 2_500_000, date, null)
                .movements.first { it.amountMinor == 2_500_000L }
            val reopened = AccountStore(context, name) { date }
            val summary = reopened.listSummaries().associateBy { it.account.id }
            assertEquals(BigInteger.valueOf(4_000_000), summary["a"]?.budgetProgress?.spentMinor)
            assertEquals(BudgetLevel.RED, summary["a"]?.budgetProgress?.level)
            assertEquals(BigInteger.valueOf(90), summary["b"]?.budgetProgress?.spentMinor)
            assertEquals(BudgetLevel.ORANGE, reopened.deleteMovement("a", debit.id).budgetProgress?.level)
            assertEquals(BudgetLevel.GREEN, reopened.setMonthlyBudget("a", month, 6_000_000).budgetProgress?.level)
            assertThrows(IllegalArgumentException::class.java) { reopened.setMonthlyBudget("a", month, 0) }
            assertEquals(6_000_000L, reopened.ledger("a").monthlyBudget?.targetMinor)
            date = date.plusDays(1)
            val febProgress = reopened.ledger("a").budgetProgress!!
            assertEquals(YearMonth.from(date), febProgress.budget.month)
            assertEquals(6_000_000L, febProgress.budget.targetMinor)
            assertEquals(BigInteger.ZERO, febProgress.spentMinor)
            assertEquals(BudgetLevel.GREEN, febProgress.level)
            val bFeb = reopened.listSummaries().first { it.account.id == "b" }.budgetProgress!!
            assertEquals(100L, bFeb.budget.targetMinor)
            assertEquals(BigInteger.ZERO, bFeb.spentMinor)
            assertThrows(IllegalArgumentException::class.java) { reopened.setMonthlyBudget("a", month, 10) }
            val feb = YearMonth.from(date)
            assertEquals(BigInteger.ZERO, reopened.setMonthlyBudget("a", feb, 100).budgetProgress?.spentMinor)
            assertEquals(3, reopened.ledger("a").movements.size)
            date = date.plusMonths(1)
            assertEquals(100L, reopened.ledger("a").monthlyBudget?.targetMinor)
            assertNull(reopened.setMonthlyBudget("a", YearMonth.from(date), null).budgetProgress)
            assertEquals(3, reopened.ledger("a").movements.size)
            // Even after skipping unopened months, removal must not revive an older target.
            date = LocalDate.of(2027, 4, 1)
            assertNull(reopened.ledger("a").budgetProgress)
            assertNull(reopened.listSummaries().first { it.account.id == "a" }.budgetProgress)
            assertEquals(100L, reopened.ledger("b").monthlyBudget?.targetMinor)
            val april = YearMonth.from(date)
            reopened.setMonthlyBudget("a", april, 200)
            reopened.recordMovement("a", MovementKind.DEBIT, 80, date, null)
            assertEquals(BigInteger.valueOf(80), reopened.ledger("a").budgetProgress?.spentMinor)
            date = LocalDate.of(2028, 1, 1)
            val renewed = AccountStore(context, name) { date }.listSummaries().associateBy { it.account.id }
            assertEquals(200L, renewed["a"]?.budgetProgress?.budget?.targetMinor)
            assertEquals(BigInteger.ZERO, renewed["a"]?.budgetProgress?.spentMinor)
            assertEquals(100L, renewed["b"]?.budgetProgress?.budget?.targetMinor)
            date = LocalDate.of(2027, 1, 31)
            assertEquals(6_000_000L, reopened.ledger("a").monthlyBudget?.targetMinor)
            assertEquals(100L, reopened.ledger("b").monthlyBudget?.targetMinor)
        } finally { context.deleteDatabase(name) }
    }

    @Test fun migratesExistingVersionTwoDatabaseWithoutChangingAccountsOrMovements() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "budget-migrate-${UUID.randomUUID()}.db"
        val path = context.getDatabasePath(name)
        path.parentFile?.mkdirs()
        val date = LocalDate.of(2027, 1, 15)
        try {
            SQLiteDatabase.openOrCreateDatabase(path, null).use { db ->
                db.execSQL("CREATE TABLE accounts (id TEXT PRIMARY KEY NOT NULL, name TEXT NOT NULL, bank TEXT NOT NULL, currency TEXT NOT NULL, opening_balance_minor INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE movements (id INTEGER PRIMARY KEY AUTOINCREMENT, account_id TEXT NOT NULL REFERENCES accounts(id), kind TEXT NOT NULL, amount_minor INTEGER NOT NULL, movement_date TEXT NOT NULL, reason TEXT)")
                db.execSQL("CREATE INDEX movements_account_date ON movements(account_id, movement_date DESC, id DESC)")
                db.execSQL("INSERT INTO accounts VALUES ('a','Existing','BANCO_POPULAR','CRC',10000)")
                db.execSQL("INSERT INTO movements (account_id,kind,amount_minor,movement_date,reason) VALUES ('a','DEBIT',1000,?,'Existing debit')", arrayOf(date.toString()))
                db.version = 2
            }
            val store = AccountStore(context, name) { date }
            val before = store.ledger("a")
            assertEquals(10000L, before.account.openingBalanceMinor)
            assertEquals(BigInteger("9000"), before.currentBalanceMinor)
            assertEquals("Existing debit", before.movements.single().reason)
            assertNull(before.monthlyBudget)
            val after = store.setMonthlyBudget("a", YearMonth.from(date), 10000)
            assertEquals(before.movements, after.movements)
            assertEquals(before.currentBalanceMinor, after.currentBalanceMinor)
            assertEquals(BigInteger("1000"), after.budgetProgress?.spentMinor)
        } finally { context.deleteDatabase(name) }
    }
}
