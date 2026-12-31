package dev.fabesa.moneyhandler.accounts

import android.content.ContentValues
import android.content.Context
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteOpenHelper

/** App-private, offline storage. The schema is versioned; no destructive migrations. */
class AccountStore(context: Context, private val databaseName: String = "money-handler.db") {
    private val appContext = context.applicationContext

    private class Db(context: Context, name: String) : SQLiteOpenHelper(
        context, name, null, 1,
        // Never silently delete/recreate financial data if corruption is detected.
        DatabaseErrorHandler { _ -> }
    ) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE accounts (
                    id TEXT PRIMARY KEY NOT NULL,
                    name TEXT NOT NULL CHECK(length(trim(name)) BETWEEN 1 AND 80),
                    bank TEXT NOT NULL CHECK(bank = 'BANCO_POPULAR'),
                    currency TEXT NOT NULL CHECK(currency IN ('CRC','USD')),
                    opening_balance_minor INTEGER NOT NULL CHECK(typeof(opening_balance_minor) = 'integer')
                )
                """.trimIndent()
            )
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            throw SQLiteException("An explicit database migration is required")
        }

        override fun onDowngrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            throw SQLiteException("Cannot downgrade the account database")
        }
    }

    private fun read(db: SQLiteDatabase): List<BankAccount> =
        db.query("accounts", arrayOf("id", "name", "bank", "currency", "opening_balance_minor"),
            null, null, null, null, "name COLLATE NOCASE ASC, id ASC").use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(BankAccount(cursor.getString(0), cursor.getString(1),
                        Bank.valueOf(cursor.getString(2)), AccountCurrency.valueOf(cursor.getString(3)),
                        cursor.getLong(4)))
                }
            }
        }

    fun list(): List<BankAccount> = Db(appContext, databaseName).use { read(it.readableDatabase) }

    // Insert and read the resulting list in a single transaction; never overwrite an existing account.
    fun create(account: BankAccount): List<BankAccount> = Db(appContext, databaseName).use { helper ->
        require(AccountValidation.name(account.name) == account.name)
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            val values = ContentValues().apply {
                put("id", account.id)
                put("name", account.name)
                put("bank", account.bank.name)
                put("currency", account.currency.name)
                put("opening_balance_minor", account.openingBalanceMinor)
            }
            db.insertOrThrow("accounts", null, values)
            val accounts = read(db)
            db.setTransactionSuccessful()
            accounts
        } finally {
            db.endTransaction()
        }
    }
}
