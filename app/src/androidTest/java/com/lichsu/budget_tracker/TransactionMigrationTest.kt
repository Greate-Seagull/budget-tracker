package com.lichsu.budget_tracker

import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.lichsu.budget_tracker.data.local.*
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TransactionMigrationTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun v3UpgradePreservesTransactionsBudgetsAndRecurringRules() = verifyUpgrade(3)
    @Test fun v4UpgradePreservesTransactionsBudgetsAndRecurringRules() = verifyUpgrade(4)

    private fun verifyUpgrade(version: Int): Unit = runBlocking {
        val file = "transactions-v$version-migration-test.db"
        context.deleteDatabase(file)
        try {
            val config = SupportSQLiteOpenHelper.Configuration.builder(context).name(file)
                .callback(object : SupportSQLiteOpenHelper.Callback(version) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE transactions (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, type TEXT NOT NULL, amount INTEGER NOT NULL, categoryId INTEGER, date INTEGER NOT NULL, note TEXT NOT NULL, createdAt INTEGER NOT NULL)")
                        MIGRATION_1_2.migrate(db)
                        MIGRATION_2_3.migrate(db)
                        db.execSQL("INSERT INTO categories(id, name, type, colorHex) VALUES (100, 'Custom', 'EXPENSE', '#008B8B')")
                        db.execSQL("UPDATE categories SET name = 'Chi khác' WHERE type = 'EXPENSE' AND isDefault = 1")
                        db.execSQL("UPDATE categories SET isDefault = 0 WHERE type = 'INCOME' AND isDefault = 1")
                        db.execSQL("INSERT INTO categories(id, name, type, colorHex, iconKey) VALUES (101, 'Ăn uống', 'EXPENSE', '#123456', 'shopping'), (102, 'Khác', 'EXPENSE', '#654321', 'bonus')")
                        db.execSQL("INSERT INTO transactions VALUES (1, 'EXPENSE', 123000, 100, 20000, 'Keep note', 456)")
                        db.execSQL("INSERT INTO transactions VALUES (2, 'INCOME', 234000, NULL, 20001, 'No category', 457)")
                        db.execSQL("INSERT INTO transactions VALUES (3, 'EXPENSE', 345000, 99999, 20002, 'Deleted category', 458)")
                        db.execSQL("INSERT INTO budgets VALUES (0, 5000000), (100, 1000000)")
                        db.execSQL("INSERT INTO recurring_rules VALUES (7, 'EXPENSE', 50000, 100, 'Monthly', 31, '2026-11')")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                }).build()
            FrameworkSQLiteOpenHelperFactory().create(config).use { it.writableDatabase }
            val db = Room.databaseBuilder(context, AppDatabase::class.java, file)
                .addMigrations(MIGRATION_3_5, MIGRATION_4_5, MIGRATION_5_6).build()
            try {
                val transactions = db.transactionDao().observeAll().first()
                assertEquals(3, transactions.size)
                val first = db.transactionDao().findById(1)!!
                assertEquals(123_000L, first.amount)
                assertEquals(100L, first.categoryId)
                assertEquals("Keep note", first.note)
                assertEquals(456L, first.createdAt)
                val categories = db.categoryDao().observeAll().first()
                val defaultIncome = categories.single { it.type == TransactionType.INCOME && it.isDefault }
                val defaultExpense = categories.single { it.type == TransactionType.EXPENSE && it.isDefault }
                assertEquals("Chi khác", defaultExpense.name)
                assertEquals("shopping", categories.single { it.id == 101L }.iconKey)
                val customOther = categories.single { it.id == 102L }
                assertEquals("bonus", customOther.iconKey)
                assertFalse(customOther.isDefault)
                assertEquals(defaultIncome.id, db.transactionDao().findById(2)?.categoryId)
                assertEquals(defaultExpense.id, db.transactionDao().findById(3)?.categoryId)
                db.openHelper.readableDatabase.query("SELECT SUM(limitAmount) FROM budgets").use { cursor ->
                    assertTrue(cursor.moveToFirst()); assertEquals(6_000_000L, cursor.getLong(0))
                }
                val rule = db.recurringDao().observeRules().first().single()
                assertEquals(7L, rule.id)
                assertEquals("2026-11", rule.lastGeneratedMonth)
                assertEquals(true, rule.enabled)
                assertEquals(31, rule.dayOfMonth)
                db.openHelper.readableDatabase.query("PRAGMA foreign_key_check").use { assertEquals(0, it.count) }
            } finally { db.close() }
        } finally { context.deleteDatabase(file) }
    }
}
