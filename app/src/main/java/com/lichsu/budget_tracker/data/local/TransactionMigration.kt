package com.lichsu.budget_tracker.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** v5 adds the transaction/category foreign key. Keep all rows on existing installations. */
internal val MIGRATION_3_5 = object : Migration(3, 5) {
    override fun migrate(db: SupportSQLiteDatabase) = migrateTransactionCategories(db)
}

internal val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) = migrateTransactionCategories(db)
}

private fun migrateTransactionCategories(db: SupportSQLiteDatabase) {
    backfillCategoryDefaults(db)
    db.execSQL(
        """
        CREATE TABLE transactions_v5 (
            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            type TEXT NOT NULL,
            amount INTEGER NOT NULL,
            categoryId INTEGER NOT NULL,
            date INTEGER NOT NULL,
            note TEXT NOT NULL,
            createdAt INTEGER NOT NULL,
            FOREIGN KEY(categoryId) REFERENCES categories(id) ON UPDATE NO ACTION ON DELETE SET NULL
        )
        """.trimIndent(),
    )
    // Before v5, deleted/missing categories and NULL were valid. Move them to the
    // existing "Khác" category of the same type so the list and JSON backup can read them.
    db.execSQL(
        """
        INSERT INTO transactions_v5(id, type, amount, categoryId, date, note, createdAt)
        SELECT t.id, t.type, t.amount,
            COALESCE(c.id, (SELECT id FROM categories WHERE type = t.type AND isDefault = 1 ORDER BY id LIMIT 1)),
            t.date, t.note, t.createdAt
        FROM transactions t LEFT JOIN categories c ON c.id = t.categoryId
        """.trimIndent(),
    )
    db.execSQL("DROP TABLE transactions")
    db.execSQL("ALTER TABLE transactions_v5 RENAME TO transactions")
    db.execSQL("CREATE INDEX index_transactions_categoryId ON transactions(categoryId)")
}
