package com.lichsu.budget_tracker.data.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.lichsu.budget_tracker.data.local.AppDatabase
import dagger.hilt.android.qualifiers.ApplicationContext
import jakarta.inject.Inject
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber

sealed interface CsvExportResult {
    data class Success(val count: Int) : CsvExportResult
    data object Failed : CsvExportResult
}

/** F07: đọc giao dịch từ Room rồi ghi tệp CSV vào chỗ người dùng chọn qua Storage Access Framework. */
class CsvExportRepository @Inject constructor(
    db: AppDatabase,
    // Context của Application, không phải Activity: lớp này sống lâu hơn màn hình, giữ Activity sẽ rò bộ nhớ.
    @param:ApplicationContext private val context: Context,
) {
    private val dao = db.backupDao()

    suspend fun count(range: ExportRange): Int = dao.countTransactions(range.start, range.end)

    /** [uri] là tệp rỗng mà CreateDocument vừa tạo. Ghi trên Dispatchers.IO để không chặn luồng giao diện. */
    suspend fun export(uri: Uri, range: ExportRange): CsvExportResult = withContext(Dispatchers.IO) {
        try {
            val rows = dao.exportRows(range.start, range.end)
            // "wt" = ghi và cắt bỏ nội dung cũ; chỉ "w" thì một số trình cung cấp tệp để lại phần đuôi cũ.
            val stream = context.contentResolver.openOutputStream(uri, "wt")
                ?: throw IOException("Không mở được $uri")
            stream.use { CsvExporter.write(rows, it) }
            CsvExportResult.Success(rows.size)
        } catch (e: IOException) {
            failed(uri, e)
        } catch (e: SecurityException) {
            failed(uri, e) // mất quyền ghi vào uri (ví dụ thẻ nhớ bị rút)
        }
    }

    private fun failed(uri: Uri, e: Exception): CsvExportResult {
        Timber.e(e, "Xuất CSV thất bại")
        // Xóa tệp rỗng hoặc ghi dở để người dùng không tưởng là đã xuất xong; xóa không được thì thôi.
        runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }
        return CsvExportResult.Failed
    }
}
