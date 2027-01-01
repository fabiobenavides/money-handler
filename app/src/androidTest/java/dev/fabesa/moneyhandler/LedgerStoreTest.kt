package dev.fabesa.moneyhandler

import android.database.sqlite.SQLiteDatabase
import androidx.test.platform.app.InstrumentationRegistry
import dev.fabesa.moneyhandler.accounts.*
import java.math.BigInteger
import java.time.LocalDate
import java.util.UUID
import org.junit.Assert.*
import org.junit.Test

class LedgerStoreTest {
    @Test fun migratesVersionOneAndPersistsMovementsWithoutChangingOpeningBalance() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val dbName = "ledger-test-${UUID.randomUUID()}.db"
        val path = context.getDatabasePath(dbName)
        path.parentFile?.mkdirs()
        try {
            SQLiteDatabase.openOrCreateDatabase(path, null).use { db ->
                db.execSQL("""CREATE TABLE accounts (
                    id TEXT PRIMARY KEY NOT NULL,
                    name TEXT NOT NULL CHECK(length(trim(name)) BETWEEN 1 AND 80),
                    bank TEXT NOT NULL CHECK(bank = 'BANCO_POPULAR'),
                    currency TEXT NOT NULL CHECK(currency IN ('CRC','USD')),
                    opening_balance_minor INTEGER NOT NULL CHECK(typeof(opening_balance_minor) = 'integer')
                )""")
                db.execSQL("INSERT INTO accounts VALUES (?,?,?,?,?)", arrayOf("a", "Old record", "BANCO_POPULAR", "CRC", 10000))
                db.version = 1
            }
            val store = AccountStore(context, dbName)
            val account = store.list().single()
            assertEquals("Old record", account.name)
            assertEquals(10000L, account.openingBalanceMinor)
            val other = BankAccount("b", "USD", Bank.BANCO_POPULAR, AccountCurrency.USD, 2000)
            store.create(other)
            val today = LocalDate.now()
            store.recordMovement("a", MovementKind.CREDIT, 2500, today.minusDays(1), "  Test  ")
            store.recordMovement("a", MovementKind.DEBIT, 1000, today, null)
            store.recordMovement("a", MovementKind.CREDIT, 505, today, null)
            store.recordMovement("b", MovementKind.DEBIT, 100, today, null)
            val reopened = AccountStore(context, dbName)
            val ledger = reopened.ledger("a")
            assertEquals(BigInteger("12005"), ledger.currentBalanceMinor)
            assertEquals(listOf(today, today.minusDays(1)), ledger.days.map { it.date })
            assertEquals(listOf(MovementKind.CREDIT, MovementKind.DEBIT), ledger.days[0].movements.map { it.kind })
            assertEquals("Test", ledger.days[1].movements.single().reason)
            assertNull(ledger.days[0].movements.first().reason)
            assertEquals(BigInteger("1900"), reopened.ledger("b").currentBalanceMinor)
            assertEquals(10000L, reopened.list().first { it.id == "a" }.openingBalanceMinor)
            assertThrows(IllegalArgumentException::class.java) {
                reopened.recordMovement("a", MovementKind.DEBIT, 0, today, null)
            }
            assertThrows(android.database.sqlite.SQLiteException::class.java) {
                reopened.recordMovement("missing", MovementKind.CREDIT, 10, today, "")
            }
            assertEquals(3, reopened.ledger("a").movements.size)
        } finally { context.deleteDatabase(dbName) }
    }

    @Test fun deletingMovementsRecalculatesBalancesAndCannotAffectAnotherAccount() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val dbName = "ledger-delete-${UUID.randomUUID()}.db"
        try {
            val store = AccountStore(context, dbName)
            val account = BankAccount("a", "CRC", Bank.BANCO_POPULAR, AccountCurrency.CRC, 10000)
            val other = account.copy(id = "b", name = "USD", currency = AccountCurrency.USD, openingBalanceMinor = 2000)
            store.createWithSummaries(account)
            val summaries = store.createWithSummaries(other)
            assertEquals(BigInteger("10000"), summaries.first { it.account.id == "a" }.currentBalanceMinor)
            val today = LocalDate.now()
            val credit = store.recordMovement("a", MovementKind.CREDIT, 2500, today, "Deposit").movements.single()
            val debit = store.recordMovement("a", MovementKind.DEBIT, 1000, today, null).movements.first()
            val otherCredit = store.recordMovement("b", MovementKind.CREDIT, 100, today, null).movements.single()
            fun balances() = AccountStore(context, dbName).listSummaries().associate { it.account.id to it.currentBalanceMinor }
            assertEquals(mapOf("a" to BigInteger("11500"), "b" to BigInteger("2100")), balances())
            assertThrows(android.database.sqlite.SQLiteException::class.java) {
                store.deleteMovement("a", otherCredit.id)
            }
            assertEquals(BigInteger("11500"), balances()["a"])
            val withoutDebit = store.deleteMovement("a", debit.id)
            assertEquals(BigInteger("12500"), withoutDebit.currentBalanceMinor)
            assertEquals(BigInteger("2500"), withoutDebit.days.single().netMinor)
            assertEquals(BigInteger("12500"), balances()["a"])
            val withoutCredit = store.deleteMovement("a", credit.id)
            assertEquals(BigInteger("10000"), withoutCredit.currentBalanceMinor)
            assertTrue(withoutCredit.days.isEmpty())
            assertEquals(mapOf("a" to BigInteger("10000"), "b" to BigInteger("2100")), balances())
            assertThrows(android.database.sqlite.SQLiteException::class.java) {
                store.deleteMovement("a", credit.id)
            }
            assertEquals(10000L, store.list().first { it.id == "a" }.openingBalanceMinor)
        } finally { context.deleteDatabase(dbName) }
    }

    @Test fun summariesDoNotOverflowLong() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val dbName = "ledger-large-${UUID.randomUUID()}.db"
        try {
            val store = AccountStore(context, dbName)
            store.create(BankAccount("a", "Large", Bank.BANCO_POPULAR, AccountCurrency.CRC, Long.MAX_VALUE))
            repeat(2) { store.recordMovement("a", MovementKind.CREDIT, Long.MAX_VALUE, LocalDate.now(), null) }
            assertEquals(BigInteger.valueOf(Long.MAX_VALUE).multiply(BigInteger.valueOf(3)),
                store.listSummaries().single().currentBalanceMinor)
        } finally { context.deleteDatabase(dbName) }
    }
}
