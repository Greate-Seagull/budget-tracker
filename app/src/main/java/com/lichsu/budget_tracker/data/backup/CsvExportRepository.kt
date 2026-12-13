package com.lichsu.budget_tracker.data.backup

import android.content.Context
import android.net.Uri
import com.lichsu.budget_tracker.data.local.AppDatabase
import dagger.hilt.android.qualifiers.ApplicationContext
import jakarta.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
        val rows = dao.exportRows(range.start, range.end)
        val written = context.writeDocument(uri) { CsvExporter.write(rows, it) }
        if (written) CsvExportResult.Success(rows.size) else CsvExportResult.Failed
    }
}
