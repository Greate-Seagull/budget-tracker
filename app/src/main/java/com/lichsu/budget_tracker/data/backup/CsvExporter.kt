package com.lichsu.budget_tracker.data.backup

import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType
import java.io.OutputStream
import java.io.Serializable
import java.time.LocalDate
import java.time.YearMonth

/**
 * Một dòng của tệp CSV (F07). Room đọc thẳng kết quả truy vấn của [BackupDao.exportRows] vào lớp này,
 * nên tên thuộc tính phải trùng tên cột trong câu SELECT.
 */
data class CsvRow(
    val date: LocalDate,
    val type: TransactionType,
    val categoryName: String?, // null khi giao dịch không còn danh mục (LEFT JOIN không khớp)
    val amount: Long,
    val note: String,
)

/** Khoảng cần xuất: một tháng, hoặc tất cả khi [month] = null. Serializable để rememberSaveable giữ được. */
data class ExportRange(val month: YearMonth?) : Serializable {
    val start: LocalDate? get() = month?.atDay(1)
    val end: LocalDate? get() = month?.atEndOfMonth()

    /** Tên gợi ý trong hộp chọn nơi lưu, ví dụ chi-tieu-2026-11.csv. */
    val fileName: String get() = if (month == null) "chi-tieu-tat-ca.csv" else "chi-tieu-$month.csv"
}

/**
 * Tạo nội dung CSV theo RFC 4180. Không import android.* để test bằng JUnit trên JVM.
 * Tiêu đề và chữ "Chi"/"Thu" là một phần định dạng tệp, không phải chữ giao diện, nên không để trong strings.xml.
 */
object CsvExporter {
    const val HEADER = "Ngày,Loại,Danh mục,Số tiền,Ghi chú"
    private const val LINE_END = "\r\n"

    // Excel chỉ đoán đúng UTF-8 khi tệp mở đầu bằng BOM; thiếu BOM thì "Ăn uống" hiện thành "Ä‚n uá»‘ng".
    private const val BOM = '\uFEFF'

    /** Bọc ô trong "…" nếu có dấu phẩy, ngoặc kép hoặc xuống dòng; ngoặc kép bên trong nhân đôi. */
    fun escape(field: String): String {
        val needsQuotes = field.any { it == ',' || it == '"' || it == '\r' || it == '\n' }
        return if (needsQuotes) "\"" + field.replace("\"", "\"\"") + "\"" else field
    }

    fun typeLabel(type: TransactionType): String = when (type) {
        TransactionType.EXPENSE -> "Chi"
        TransactionType.INCOME -> "Thu"
    }

    /** Nội dung tệp, chưa có BOM. Mỗi dòng kết thúc bằng \r\n, kể cả dòng cuối. */
    fun buildCsv(rows: List<CsvRow>): String = buildString {
        append(HEADER).append(LINE_END)
        rows.forEach { row ->
            // Ngày dạng ISO 2026-11-05: Excel nhận ra là ngày ở mọi cài đặt vùng, không nhầm ngày với tháng.
            // Số tiền là số nguyên trơn (không dấu chấm nghìn) để Excel cộng trừ được.
            val cells = listOf(
                row.date.toString(),
                typeLabel(row.type),
                row.categoryName.orEmpty(),
                row.amount.toString(),
                row.note,
            )
            cells.joinTo(this, separator = ",", transform = ::escape)
            append(LINE_END)
        }
    }

    /** Ghi BOM rồi nội dung UTF-8. Không đóng [out]: nơi mở luồng tự đóng (dùng `use { }`). */
    fun write(rows: List<CsvRow>, out: OutputStream) {
        val writer = out.bufferedWriter(Charsets.UTF_8)
        writer.write(BOM.code)
        writer.write(buildCsv(rows))
        writer.flush()
    }
}
