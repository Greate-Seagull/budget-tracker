package com.lichsu.budget_tracker.data.backup

import android.content.Context
import android.database.sqlite.SQLiteException
import android.net.Uri
import androidx.room.withTransaction
import com.lichsu.budget_tracker.data.local.AppDatabase
import dagger.hilt.android.qualifiers.ApplicationContext
import jakarta.inject.Inject
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber

sealed interface BackupReadResult {
    data class Valid(val file: BackupFile) : BackupReadResult
    data object Invalid : BackupReadResult // đọc được nhưng không phải tệp sao lưu đúng
    data object Unreadable : BackupReadResult // không mở được tệp
}

/** F08: nối Room với tệp JSON người dùng chọn. Định dạng và luật kiểm nằm ở [BackupManager]. */
class BackupRepository @Inject constructor(
    private val db: AppDatabase,
    @param:ApplicationContext private val context: Context,
) {
    private val dao = db.backupDao()

    /** Ghi toàn bộ dữ liệu vào [uri]. Trả về nội dung đã ghi (để báo số lượng), null nếu ghi lỗi. */
    suspend fun backup(uri: Uri): BackupFile? = withContext(Dispatchers.IO) {
        val file = snapshot()
        // Tạo xong JSON rồi mới mở tệp: lỗi ở bước này thì tệp cũ người dùng chọn ghi đè chưa bị đụng tới.
        val bytes = BackupManager.encode(file).toByteArray(Charsets.UTF_8)
        if (context.writeDocument(uri) { it.write(bytes) }) file else null
    }

    /** Đọc và kiểm toàn bộ tệp. Chưa đụng tới dữ liệu trong app. */
    suspend fun read(uri: Uri): BackupReadResult = withContext(Dispatchers.IO) {
        try {
            val stream = context.contentResolver.openInputStream(uri) ?: throw IOException("Không mở được $uri")
            when (val decoded = stream.use { BackupManager.decode(it) }) {
                is BackupDecodeResult.Valid -> BackupReadResult.Valid(decoded.file)
                is BackupDecodeResult.Invalid -> {
                    Timber.w("Tệp sao lưu không hợp lệ: %s", decoded.reason)
                    BackupReadResult.Invalid
                }
            }
        } catch (e: IOException) {
            unreadable(e)
        } catch (e: SecurityException) {
            unreadable(e)
        }
    }

    /**
     * Thay toàn bộ dữ liệu bằng [file] (đã qua [read]). Tất cả nằm trong một transaction: lỗi ở bất kỳ câu nào
     * thì SQLite hoàn tác hết, dữ liệu cũ còn nguyên, và trả về false.
     */
    suspend fun restore(file: BackupFile): Boolean = try {
        db.withTransaction {
            // Xóa bảng con trước, danh mục sau cùng; chèn lại theo thứ tự ngược. Giao dịch và quy tắc lặp có
            // khóa ngoại tới categories nên danh mục phải có mặt trước. Giữ nguyên id để các liên kết còn đúng.
            dao.deleteTransactions()
            dao.deleteRecurringRules()
            dao.deleteBudgets()
            dao.deleteCategories()
            dao.insertCategories(file.categories.map { it.toEntity() })
            dao.insertBudgets(file.budgets.map { it.toEntity() })
            dao.insertRecurringRules(file.recurringRules.map { it.toEntity() })
            dao.insertTransactions(file.transactions.map { it.toEntity() })
        }
        true
    } catch (e: SQLiteException) {
        Timber.e(e, "Khôi phục thất bại, dữ liệu cũ được giữ nguyên")
        false
    }

    // Đọc bốn bảng trong một transaction để chúng khớp nhau: RecurringProcessor chạy ở onStart, đúng lúc
    // người dùng vừa quay lại từ hộp chọn tệp, có thể chèn giao dịch vào giữa hai lần đọc.
    private suspend fun snapshot(): BackupFile = db.withTransaction {
        BackupFile(
            version = BackupManager.VERSION,
            categories = BackupManager.withDefaultCategories(dao.allCategories().map { it.toBackup() }),
            transactions = dao.allTransactions().map { it.toBackup() },
            budgets = dao.allBudgets().map { it.toBackup() },
            recurringRules = dao.allRecurringRules().map { it.toBackup() },
        )
    }

    private fun unreadable(e: Exception): BackupReadResult {
        Timber.e(e, "Không đọc được tệp sao lưu")
        return BackupReadResult.Unreadable
    }
}
