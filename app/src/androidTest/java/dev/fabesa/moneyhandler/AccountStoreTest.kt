package dev.fabesa.moneyhandler

import androidx.test.platform.app.InstrumentationRegistry
import dev.fabesa.moneyhandler.accounts.AccountCurrency
import dev.fabesa.moneyhandler.accounts.AccountStore
import dev.fabesa.moneyhandler.accounts.Bank
import dev.fabesa.moneyhandler.accounts.BankAccount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.util.UUID

class AccountStoreTest {
    @Test fun createsAndPersistsIndependentAccounts() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = "test-accounts-${UUID.randomUUID()}.db"
        val first = BankAccount("a", "A", Bank.BANCO_POPULAR, AccountCurrency.CRC, 123456L)
        val second = BankAccount("b", "B", Bank.BANCO_POPULAR, AccountCurrency.USD, -25L)
        try {
            val store = AccountStore(context, db)
            assertEquals(emptyList<BankAccount>(), store.list())
            assertEquals(listOf(first), store.create(first))
            assertEquals(listOf(first, second), store.create(second))
            assertEquals(listOf(first, second), AccountStore(context, db).list())
            assertThrows(android.database.sqlite.SQLiteConstraintException::class.java) {
                store.create(first.copy(openingBalanceMinor = 0))
            }
            assertEquals(listOf(first, second), AccountStore(context, db).list())
        } finally { context.deleteDatabase(db) }
    }
}
