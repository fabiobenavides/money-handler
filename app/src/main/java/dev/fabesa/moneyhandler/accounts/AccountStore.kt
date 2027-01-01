package dev.fabesa.moneyhandler.accounts

import android.content.ContentValues
import android.content.Context
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteOpenHelper
import java.time.LocalDate
import java.math.BigInteger

/** App-private, offline storage. The schema is versioned; no destructive migrations. */
class AccountStore(context: Context, private val databaseName: String = "money-handler.db") {
    private val appContext = context.applicationContext

    private class Db(context: Context, name: String) : SQLiteOpenHelper(
        context, name, null, 2,
        // Never silently delete/recreate financial data if corruption is detected.
        DatabaseErrorHandler { _ -> }
    ) {
        override fun onConfigure(db: SQLiteDatabase) {
            db.setForeignKeyConstraintsEnabled(true)
        }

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
            createMovements(db)
        }

        private fun createMovements(db: SQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE movements (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    account_id TEXT NOT NULL REFERENCES accounts(id) ON DELETE RESTRICT,
                    kind TEXT NOT NULL CHECK(kind IN ('CREDIT','DEBIT')),
                    amount_minor INTEGER NOT NULL CHECK(typeof(amount_minor) = 'integer' AND amount_minor > 0),
                    movement_date TEXT NOT NULL,
                    reason TEXT CHECK(reason IS NULL OR length(reason) <= 160)
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX movements_account_date ON movements(account_id, movement_date DESC, id DESC)")
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            if (oldVersion == 1 && newVersion == 2) createMovements(db)
            else throw SQLiteException("An explicit database migration is required")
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

    // Use exact BigInteger arithmetic rather than SQLite SUM (which can overflow).
    // Read all account balances in the same database snapshot, without loading history text.
    private fun readSummaries(db: SQLiteDatabase): List<AccountSummary> {
        val accounts = read(db)
        val totals = accounts.associate { it.id to BigInteger.valueOf(it.openingBalanceMinor) }.toMutableMap()
        db.query("movements", arrayOf("account_id", "kind", "amount_minor"),
            null, null, null, null, null).use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getString(0)
                val amount = signedAmount(MovementKind.valueOf(cursor.getString(1)), cursor.getLong(2))
                totals[id] = totals.getValue(id).add(amount)
            }
        }
        return accounts.map { AccountSummary(it, totals.getValue(it.id)) }
    }

    fun listSummaries(): List<AccountSummary> = Db(appContext, databaseName).use { helper ->
        val db = helper.writableDatabase
        db.beginTransactionNonExclusive()
        try {
            val result = readSummaries(db)
            db.setTransactionSuccessful()
            result
        } finally { db.endTransaction() }
    }

    // Keep the existing storage API for callers and tests; the UI receives a balance snapshot.
    fun create(account: BankAccount): List<BankAccount> = createAndRead(account, ::read)
    fun createWithSummaries(account: BankAccount): List<AccountSummary> =
        createAndRead(account, ::readSummaries)

    private fun <T> createAndRead(account: BankAccount, readResult: (SQLiteDatabase) -> T): T =
        Db(appContext, databaseName).use { helper ->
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
            val result = readResult(db)
            db.setTransactionSuccessful()
            result
        } finally {
            db.endTransaction()
        }
    }

    private fun readAccount(db: SQLiteDatabase, accountId: String): BankAccount =
        db.query("accounts", arrayOf("id", "name", "bank", "currency", "opening_balance_minor"),
            "id = ?", arrayOf(accountId), null, null, null).use { cursor ->
            if (!cursor.moveToFirst()) throw SQLiteException("Account not found")
            BankAccount(cursor.getString(0), cursor.getString(1), Bank.valueOf(cursor.getString(2)),
                AccountCurrency.valueOf(cursor.getString(3)), cursor.getLong(4))
        }

    private fun readLedger(db: SQLiteDatabase, accountId: String): AccountLedger {
        val account = readAccount(db, accountId)
        val movements = db.query("movements", arrayOf("id", "account_id", "kind", "amount_minor", "movement_date", "reason"),
            "account_id = ?", arrayOf(accountId), null, null, "movement_date DESC, id DESC").use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(AccountMovement(cursor.getLong(0), cursor.getString(1), MovementKind.valueOf(cursor.getString(2)),
                        cursor.getLong(3), LocalDate.parse(cursor.getString(4)),
                        if (cursor.isNull(5)) null else cursor.getString(5)))
                }
            }
        }
        return AccountLedger(account, movements)
    }

    fun ledger(accountId: String): AccountLedger = Db(appContext, databaseName).use {
        readLedger(it.readableDatabase, accountId)
    }

    // Insert and compute the refreshed ledger in one transaction. Opening balances remain immutable.
    fun recordMovement(
        accountId: String, kind: MovementKind, amountMinor: Long, date: LocalDate, reason: String?
    ): AccountLedger = Db(appContext, databaseName).use { helper ->
        require(amountMinor > 0)
        require(MovementValidation.validReason(reason.orEmpty()))
        require(MovementValidation.validDate(date, LocalDate.now()))
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            readAccount(db, accountId)
            val values = ContentValues().apply {
                put("account_id", accountId)
                put("kind", kind.name)
                put("amount_minor", amountMinor)
                put("movement_date", date.toString())
                val cleaned = MovementValidation.reason(reason.orEmpty())
                if (cleaned == null) putNull("reason") else put("reason", cleaned)
            }
            db.insertOrThrow("movements", null, values)
            val ledger = readLedger(db, accountId)
            db.setTransactionSuccessful()
            ledger
        } finally {
            db.endTransaction()
        }
    }

    // Scope the delete to the selected account, and use the same transaction for its new totals.
    fun deleteMovement(accountId: String, movementId: Long): AccountLedger =
        Db(appContext, databaseName).use { helper ->
            val db = helper.writableDatabase
            db.beginTransaction()
            try {
                readAccount(db, accountId)
                val removed = db.delete("movements", "account_id = ? AND id = ?",
                    arrayOf(accountId, movementId.toString()))
                if (removed != 1) throw SQLiteException("Movement not found")
                val updated = readLedger(db, accountId)
                db.setTransactionSuccessful()
                updated
            } finally { db.endTransaction() }
        }
}
