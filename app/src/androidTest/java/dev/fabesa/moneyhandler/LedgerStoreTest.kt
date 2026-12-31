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
}
