package com.lichsu.budget_tracker

import android.net.Uri
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.lichsu.budget_tracker.data.backup.BackupReadResult
import com.lichsu.budget_tracker.data.backup.BackupRepository
import com.lichsu.budget_tracker.data.backup.SampleData
import com.lichsu.budget_tracker.data.local.AppDatabase
import com.lichsu.budget_tracker.data.local.DEFAULT_CATEGORIES
import com.lichsu.budget_tracker.data.local.entity.budgets.BudgetEntity
import com.lichsu.budget_tracker.data.local.entity.categories.CategoryEntity
import com.lichsu.budget_tracker.data.local.entity.recurring.RecurringRuleEntity
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionEntity
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType.EXPENSE
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType.INCOME
import com.lichsu.budget_tracker.domain.RecurringProcessor
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** F08 trên Room thật: ghi tệp, đọc lại, thay dữ liệu trong một transaction. */
@RunWith(AndroidJUnit4::class)
class Tv1BackupTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val file = File(context.cacheDir, "tv1-backup-test.json")
    private val uri = Uri.fromFile(file)

    @After fun deleteFile() {
        file.delete()
    }

    @Test fun backupRestoresEveryTableOnAnotherDevice() = runBlocking {
        val original = database().useDb { db ->
            db.fill()
            assertNotNull(BackupRepository(db, context).backup(uri))
            db.dump()
        }
        // DB thứ hai đóng vai máy mới, đang có dữ liệu khác: phải bị thay hết.
        database().useDb { db ->
            db.categoryDao().insert(CategoryEntity(name = "Chỉ có ở máy mới"))
            val food = db.categoryId("Ăn uống")
            db.transactionDao().insert(TransactionEntity(0, EXPENSE, 999, food, LocalDate.of(2020, 1, 1), "cũ", 0))
            db.budgetDao().upsert(BudgetEntity(food, 999))
            db.recurringDao().insert(RecurringRuleEntity(0, EXPENSE, 999, food, "cũ", 1))
            assertNotEquals(original, db.dump())

            val repository = BackupRepository(db, context)
            val read = repository.read(uri) as BackupReadResult.Valid
            assertTrue(repository.restore(read.file))

            assertEquals(original, db.dump())
        }
    }

    @Test fun newRowsAfterRestoreDoNotReuseRestoredIds() = runBlocking {
        database().useDb { db ->
            db.fill()
            val repository = BackupRepository(db, context)
            val backup = checkNotNull(repository.backup(uri))
            assertTrue(repository.restore(backup))
            val id = db.categoryDao().insert(CategoryEntity(name = "Thêm sau khi khôi phục"))
            assertTrue(id > backup.categories.maxOf { it.id })
        }
    }

    @Test fun failureHalfwayKeepsCurrentData() = runBlocking {
        database().useDb { db ->
            db.fill()
            val repository = BackupRepository(db, context)
            val before = db.dump()
            val good = checkNotNull(repository.backup(uri))
            // Bỏ qua bước kiểm để lỗi xảy ra lúc đang ghi: khóa ngoại từ chối giao dịch cuối,
            // khi dữ liệu cũ đã bị xóa và danh mục mới đã chèn xong.
            val broken = good.copy(transactions = good.transactions + good.transactions.first().copy(id = 500, categoryId = 999))

            assertFalse(repository.restore(broken))

            assertEquals(before, db.dump())
        }
    }

    @Test fun badFileIsReportedAndNothingIsRestored() = runBlocking {
        database().useDb { db ->
            db.fill()
            val repository = BackupRepository(db, context)
            checkNotNull(repository.backup(uri))
            file.writeText(file.readText().replace("\"amount\": 45000", "\"amount\": -45000"))
            assertEquals(BackupReadResult.Invalid, repository.read(uri))
            file.writeText("không phải JSON")
            assertEquals(BackupReadResult.Invalid, repository.read(uri))
        }
    }

    @Test fun missingFileOrProviderIsReportedInsteadOfCrashing() = runBlocking {
        database().useDb { db ->
            val repository = BackupRepository(db, context)
            val unknown = Uri.parse("content://com.lichsu.budget_tracker.khong-co/x.json")
            assertEquals(BackupReadResult.Unreadable, repository.read(unknown))
            assertEquals(BackupReadResult.Unreadable, repository.read(uri)) // tệp đã bị xóa
            assertNull(repository.backup(unknown))
        }
    }

    @Test fun clearingEverythingLooksLikeAFreshInstall() = runBlocking {
        val freshInstall = database().useDb { it.dump() }
        database().useDb { db ->
            db.fill()
            assertTrue(BackupRepository(db, context).restore(SampleData.empty()))
            assertEquals(freshInstall, db.dump())
        }
    }

    @Test fun sampleDataReplacesCurrentDataAndStaysTheSameOnNextLaunch() = runBlocking {
        database().useDb { db ->
            db.fill()
            val today = LocalDate.of(2026, 12, 25)
            val sample = SampleData.create(today)
            assertTrue(BackupRepository(db, context).restore(sample))
            val loaded = db.dump()
            assertEquals(sample.transactions.size, loaded.getValue("transactions").size)
            assertEquals(sample.categories.size, loaded.getValue("categories").size) // "Cà phê" tự tạo đã mất

            RecurringProcessor(db).process(YearMonth.from(today)) // MainActivity gọi mỗi lần mở app

            assertEquals(loaded, db.dump())
        }
    }

    // Máy nâng cấp qua fallbackToDestructiveMigration có bảng categories rỗng.
    @Test fun backupFromDatabaseWithoutDefaultCategoriesCanBeRestored() = runBlocking {
        Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build().useDb { db ->
            db.categoryDao().insert(CategoryEntity(name = "Tự tạo"))
            val repository = BackupRepository(db, context)
            assertNotNull(repository.backup(uri))
            val read = repository.read(uri) as BackupReadResult.Valid
            assertTrue(repository.restore(read.file))
            assertEquals(listOf("Tự tạo", "Khác", "Khác"), db.categoryDao().observeAll().first().map { it.name })
            assertNotNull(db.categoryDao().findDefault(EXPENSE))
            assertNotNull(db.categoryDao().findDefault(INCOME))
        }
    }

    private suspend fun AppDatabase.categoryId(name: String) =
        categoryDao().observeAll().first().first { it.name == name }.id

    private suspend fun AppDatabase.fill() {
        categoryDao().insert(CategoryEntity(name = "Cà phê", colorHex = "#B08A2E", iconKey = "coffee"))
        val food = categoryId("Ăn uống")
        val coffee = categoryId("Cà phê")
        val salary = categoryId("Lương")
        val day = LocalDate.of(2026, 11, 5)
        transactionDao().insert(TransactionEntity(0, EXPENSE, 45_000, food, day, "Phở \"bò\", trà\nđá", 111))
        transactionDao().insert(TransactionEntity(0, EXPENSE, 30_000, coffee, day.plusDays(1), "", 222))
        transactionDao().insert(TransactionEntity(0, INCOME, 15_000_000, salary, day.minusDays(4), "Lương", 333))
        budgetDao().upsert(BudgetEntity(BudgetEntity.TOTAL_CATEGORY_ID, 10_000_000))
        budgetDao().upsert(BudgetEntity(food, 2_000_000))
        recurringDao().insert(RecurringRuleEntity(0, EXPENSE, 3_000_000, categoryId("Nhà ở"), "Tiền nhà", 31, "2026-11"))
        recurringDao().insert(RecurringRuleEntity(0, INCOME, 15_000_000, salary, "", 1, null))
    }

    /** Toàn bộ nội dung bốn bảng, để so bằng assertEquals. Đọc bằng SQL thẳng, không dùng BackupDao đang được thử. */
    private fun AppDatabase.dump(): Map<String, List<String>> =
        listOf("categories", "transactions", "budgets", "recurring_rules").associateWith { table ->
            query("SELECT * FROM $table ORDER BY 1", null).use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        add((0 until cursor.columnCount).joinToString("|") { "${cursor.getColumnName(it)}=${cursor.getString(it)}" })
                    }
                }
            }
        }

    private inline fun <T> AppDatabase.useDb(block: (AppDatabase) -> T): T =
        try {
            block(this)
        } finally {
            close()
        }

    private fun database() =
        Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).addCallback(DEFAULT_CATEGORIES).build()
}
