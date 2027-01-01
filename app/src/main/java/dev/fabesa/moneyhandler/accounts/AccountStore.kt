package dev.fabesa.moneyhandler.accounts

import android.content.ContentValues
import android.content.Context
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteOpenHelper
import java.time.LocalDate
import java.time.YearMonth
import java.math.BigInteger

/** App-private, offline storage. The schema is versioned; no destructive migrations. */
class AccountStore(
    context: Context,
    private val databaseName: String = "money-handler.db",
    private val today: () -> LocalDate = LocalDate::now
) {
    private val appContext = context.applicationContext

    private class Db(context: Context, name: String) : SQLiteOpenHelper(
        context, name, null, 3,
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
            createBudgets(db)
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

        private fun createBudgets(db: SQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE monthly_budgets (
                    account_id TEXT NOT NULL REFERENCES accounts(id) ON DELETE RESTRICT,
                    budget_month TEXT NOT NULL CHECK(length(budget_month) = 7),
                    target_minor INTEGER CHECK(target_minor IS NULL OR (typeof(target_minor) = 'integer' AND target_minor > 0)),
                    PRIMARY KEY(account_id, budget_month)
                )
                """.trimIndent()
            )
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            if (oldVersion !in 1..2 || newVersion != 3) {
                throw SQLiteException("An explicit database migration is required")
            }
            if (oldVersion == 1) createMovements(db)
            createBudgets(db)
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

    // Each row is a change effective from its month. The latest change at or
    // before the requested month applies, including a NULL (explicit removal).
    // Renewal is derived from the calendar, so no background job or backfill is needed.
    private fun readBudgets(db: SQLiteDatabase, month: YearMonth): Map<String, MonthlyBudget> =
        db.rawQuery(
            """
            SELECT b.account_id, b.target_minor
            FROM monthly_budgets b
            WHERE b.budget_month = (
                SELECT MAX(h.budget_month)
                FROM monthly_budgets h
                WHERE h.account_id = b.account_id AND h.budget_month <= ?
            ) AND b.target_minor IS NOT NULL
            """.trimIndent(), arrayOf(month.toString())
        ).use { cursor ->
            buildMap {
                while (cursor.moveToNext()) {
                    put(cursor.getString(0), MonthlyBudget(month, cursor.getLong(1)))
                }
            }
        }

    // Use exact BigInteger arithmetic rather than SQLite SUM (which can overflow).
    // Read all account balances in the same database snapshot, without loading history text.
    private fun readSummaries(db: SQLiteDatabase, date: LocalDate = today()): List<AccountSummary> {
        val accounts = read(db)
        val budgets = readBudgets(db, YearMonth.from(date))
        val totals = accounts.associate { it.id to BigInteger.valueOf(it.openingBalanceMinor) }.toMutableMap()
        val spending = budgets.keys.associateWith { BigInteger.ZERO }.toMutableMap()
        db.query("movements", arrayOf("account_id", "kind", "amount_minor", "movement_date"),
            null, null, null, null, null).use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getString(0)
                val kind = MovementKind.valueOf(cursor.getString(1))
                val minor = cursor.getLong(2)
                totals[id] = totals.getValue(id).add(signedAmount(kind, minor))
                if (kind == MovementKind.DEBIT && id in budgets &&
                    BudgetProgress.countsOn(LocalDate.parse(cursor.getString(3)), date)) {
                    spending[id] = spending.getValue(id).add(BigInteger.valueOf(minor))
                }
            }
        }
        return accounts.map { account ->
            AccountSummary(account, totals.getValue(account.id),
                budgets[account.id]?.let { BudgetProgress(it, spending.getValue(account.id)) })
        }
    }

    fun listSummaries(date: LocalDate = today()): List<AccountSummary> = Db(appContext, databaseName).use { helper ->
        val db = helper.writableDatabase
        db.beginTransactionNonExclusive()
        try {
            val result = readSummaries(db, date)
            db.setTransactionSuccessful()
            result
        } finally { db.endTransaction() }
    }

    // Keep the existing storage API for callers and tests; the UI receives a balance snapshot.
    fun create(account: BankAccount): List<BankAccount> = createAndRead(account, ::read)
    fun createWithSummaries(account: BankAccount): List<AccountSummary> =
        createAndRead(account) { readSummaries(it) }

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

    private fun readLedger(db: SQLiteDatabase, accountId: String, date: LocalDate = today()): AccountLedger {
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
        val month = YearMonth.from(date)
        val budget = readBudgets(db, month)[accountId]
        return AccountLedger(account, movements, budget, date)
    }

    fun ledger(accountId: String): AccountLedger = Db(appContext, databaseName).use { helper ->
        val db = helper.writableDatabase
        db.beginTransactionNonExclusive()
        try {
            val result = readLedger(db, accountId)
            db.setTransactionSuccessful()
            result
        } finally { db.endTransaction() }
    }

    /** Changes apply to the displayed current month and carry forward until edited or removed. */
    fun setMonthlyBudget(accountId: String, month: YearMonth, targetMinor: Long?): AccountLedger =
        Db(appContext, databaseName).use { helper ->
            require(targetMinor == null || targetMinor > 0)
            val db = helper.writableDatabase
            db.beginTransaction()
            try {
                val date = today()
                require(YearMonth.from(date) == month) { "Budget month is no longer current" }
                readAccount(db, accountId)
                val values = ContentValues().apply {
                    put("account_id", accountId)
                    put("budget_month", month.toString())
                    if (targetMinor == null) putNull("target_minor") else put("target_minor", targetMinor)
                }
                db.insertWithOnConflict("monthly_budgets", null, values, SQLiteDatabase.CONFLICT_REPLACE)
                    .also { if (it == -1L) throw SQLiteException("Budget not saved") }
                val updated = readLedger(db, accountId, date)
                db.setTransactionSuccessful()
                updated
            } finally { db.endTransaction() }
        }

    // Insert and compute the refreshed ledger in one transaction. Opening balances remain immutable.
    fun recordMovement(
        accountId: String, kind: MovementKind, amountMinor: Long, date: LocalDate, reason: String?
    ): AccountLedger = Db(appContext, databaseName).use { helper ->
        require(amountMinor > 0)
        require(MovementValidation.validReason(reason.orEmpty()))
        require(MovementValidation.validDate(date, today()))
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
