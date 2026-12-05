package com.lichsu.budget_tracker

import android.net.Uri
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.lichsu.budget_tracker.data.backup.CsvExportRepository
import com.lichsu.budget_tracker.data.backup.CsvExportResult
import com.lichsu.budget_tracker.data.backup.ExportRange
import com.lichsu.budget_tracker.data.local.AppDatabase
import com.lichsu.budget_tracker.data.local.DEFAULT_CATEGORIES
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionEntity
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType.EXPENSE
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType.INCOME
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** F07 trên Room thật: câu truy vấn của BackupDao và việc ghi tệp qua ContentResolver. */
@RunWith(AndroidJUnit4::class)
class Tv1CsvExportTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val november = ExportRange(YearMonth.of(2026, 11))

    @Test fun monthRangeKeepsOnlyThatMonthSortedByDateWithCategoryName() = runBlocking {
        inMemoryDatabase().useDb { db ->
            db.seedTransactions()

            val rows = db.backupDao().exportRows(november.start, november.end)

            assertEquals(listOf(1L, 30L), rows.map { it.date.dayOfMonth.toLong() })
            assertEquals(listOf("Lương", "Ăn uống"), rows.map { it.categoryName })
            assertEquals(listOf(INCOME, EXPENSE), rows.map { it.type })
            assertEquals(2, db.backupDao().countTransactions(november.start, november.end))
        }
    }

    @Test fun allRangeReturnsEveryTransaction() = runBlocking {
        inMemoryDatabase().useDb { db ->
            db.seedTransactions()
            assertEquals(4, db.backupDao().exportRows(null, null).size)
            assertEquals(4, db.backupDao().countTransactions(null, null))
            assertEquals(0, db.backupDao().countTransactions(LocalDate.of(2025, 1, 1), LocalDate.of(2025, 1, 31)))
        }
    }

    @Test fun exportWritesBomHeaderAndEscapedNote() = runBlocking {
        inMemoryDatabase().useDb { db ->
            db.seedTransactions()
            val file = File(context.cacheDir, "tv1-export-test.csv").apply { delete() }

            val result = CsvExportRepository(db, context).export(Uri.fromFile(file), november)

            assertEquals(CsvExportResult.Success(2), result)
            val bytes = file.readBytes()
            assertEquals(listOf(0xEF, 0xBB, 0xBF), bytes.take(3).map { it.toInt() and 0xFF })
            val lines = String(bytes, 3, bytes.size - 3, Charsets.UTF_8).split("\r\n")
            assertEquals("Ngày,Loại,Danh mục,Số tiền,Ghi chú", lines[0])
            assertEquals("2026-11-01,Thu,Lương,15000000,", lines[1])
            assertEquals("2026-11-30,Chi,Ăn uống,45000,\"Phở, \"\"bò\"\"\"", lines[2])
            file.delete()
        }
    }

    @Test fun unknownUriReportsFailureInsteadOfCrashing() = runBlocking {
        inMemoryDatabase().useDb { db ->
            db.seedTransactions()
            val uri = Uri.parse("content://com.lichsu.budget_tracker.khong-co/x.csv")
            assertEquals(CsvExportResult.Failed, CsvExportRepository(db, context).export(uri, november))
        }
    }

    /** 4 giao dịch: 2 trong tháng 11/2026 (thêm lệch thứ tự ngày), 1 tháng 10, 1 tháng 12. */
    private suspend fun AppDatabase.seedTransactions() {
        val all = categoryDao().observeAll().first()
        val food = all.single { it.name == "Ăn uống" }.id
        val salary = all.single { it.name == "Lương" }.id
        val dao = transactionDao()
        dao.insert(tx(EXPENSE, 45_000, food, LocalDate.of(2026, 11, 30), "Phở, \"bò\""))
        dao.insert(tx(INCOME, 15_000_000, salary, LocalDate.of(2026, 11, 1), ""))
        dao.insert(tx(EXPENSE, 20_000, food, LocalDate.of(2026, 10, 31), ""))
        dao.insert(tx(EXPENSE, 10_000, food, LocalDate.of(2026, 12, 1), ""))
    }

    private fun tx(type: TransactionType, amount: Long, categoryId: Long, date: LocalDate, note: String) =
        TransactionEntity(type = type, amount = amount, categoryId = categoryId, date = date, note = note, createdAt = 0)

    // Trả về Unit để hàm @Test (= runBlocking { … }) luôn là void, JUnit 4 mới chạy.
    private inline fun AppDatabase.useDb(block: (AppDatabase) -> Unit) {
        try {
            block(this)
        } finally {
            close()
        }
    }

    private fun inMemoryDatabase() =
        Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).addCallback(DEFAULT_CATEGORIES).build()
}
