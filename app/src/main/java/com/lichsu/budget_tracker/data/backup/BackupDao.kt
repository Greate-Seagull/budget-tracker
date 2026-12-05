package com.lichsu.budget_tracker.data.backup

import androidx.room.Dao
import androidx.room.Query
import java.time.LocalDate

/**
 * Truy vấn đọc dữ liệu để xuất ra tệp (F07; F08 sẽ thêm vào đây). Ngày lưu dạng epochDay nhờ Converters,
 * nên so sánh `date >= :start` là so sánh số, đúng thứ tự thời gian.
 * `:start IS NULL OR …`: truyền null là bỏ điều kiện, một câu dùng được cho cả "một tháng" lẫn "tất cả".
 */
@Dao
interface BackupDao {
    // LEFT JOIN để giao dịch mất danh mục vẫn được xuất (ô Danh mục để trống) thay vì bị bỏ sót.
    @Query(
        """
        SELECT t.date AS date, t.type AS type, c.name AS categoryName, t.amount AS amount, t.note AS note
        FROM transactions AS t
        LEFT JOIN categories AS c ON c.id = t.categoryId
        WHERE (:start IS NULL OR t.date >= :start) AND (:end IS NULL OR t.date <= :end)
        ORDER BY t.date, t.id
        """,
    )
    suspend fun exportRows(start: LocalDate?, end: LocalDate?): List<CsvRow>

    @Query(
        """
        SELECT COUNT(*) FROM transactions
        WHERE (:start IS NULL OR date >= :start) AND (:end IS NULL OR date <= :end)
        """,
    )
    suspend fun countTransactions(start: LocalDate?, end: LocalDate?): Int
}
