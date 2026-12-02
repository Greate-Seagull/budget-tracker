package com.lichsu.budget_tracker.data.backup

import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType.EXPENSE
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType.INCOME
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CsvExporterTest {
    private val day = LocalDate.of(2026, 11, 5)

    @Test fun plainFieldIsNotQuoted() {
        assertEquals("Ăn trưa", CsvExporter.escape("Ăn trưa"))
        assertEquals("", CsvExporter.escape(""))
    }

    @Test fun commaQuoteAndLineBreakAreQuoted() {
        assertEquals("\"Cơm, nước\"", CsvExporter.escape("Cơm, nước"))
        assertEquals("\"Quán \"\"Mẹ Nấu\"\"\"", CsvExporter.escape("Quán \"Mẹ Nấu\""))
        assertEquals("\"dòng 1\ndòng 2\"", CsvExporter.escape("dòng 1\ndòng 2"))
        assertEquals("\"a\r\nb\"", CsvExporter.escape("a\r\nb"))
    }

    @Test fun emptyListGivesHeaderOnly() {
        assertEquals("Ngày,Loại,Danh mục,Số tiền,Ghi chú\r\n", CsvExporter.buildCsv(emptyList()))
    }

    @Test fun rowsUseIsoDateTypeLabelAndPlainAmount() {
        val csv = CsvExporter.buildCsv(
            listOf(
                CsvRow(day, EXPENSE, "Ăn uống", 1_250_000, "Cơm, nước"),
                CsvRow(day.plusDays(1), INCOME, "Lương", 15_000_000, ""),
            ),
        )
        val expected = "Ngày,Loại,Danh mục,Số tiền,Ghi chú\r\n" +
            "2026-11-05,Chi,Ăn uống,1250000,\"Cơm, nước\"\r\n" +
            "2026-11-06,Thu,Lương,15000000,\r\n"
        assertEquals(expected, csv)
    }

    @Test fun missingCategoryBecomesEmptyCell() {
        val csv = CsvExporter.buildCsv(listOf(CsvRow(day, EXPENSE, null, 5_000, "gửi xe")))
        assertEquals("2026-11-05,Chi,,5000,gửi xe", csv.lines()[1])
    }

    @Test fun noteWithLineBreakStaysInOneRecord() {
        val csv = CsvExporter.buildCsv(listOf(CsvRow(day, EXPENSE, "Khác", 1, "a\nb")))
        // Tiêu đề + 1 bản ghi: chỉ có 2 dấu \r\n, dấu \n trong ghi chú nằm trong ngoặc kép.
        assertEquals(2, Regex("\r\n").findAll(csv).count())
        assertEquals(true, csv.contains(",\"a\nb\"\r\n"))
    }

    @Test fun writeStartsWithUtf8BomAndKeepsVietnamese() {
        val out = ByteArrayOutputStream()
        CsvExporter.write(listOf(CsvRow(day, EXPENSE, "Ăn uống", 30_000, "Phở")), out)
        val bytes = out.toByteArray()

        assertArrayEquals(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()), bytes.copyOfRange(0, 3))
        val text = String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        assertEquals(CsvExporter.buildCsv(listOf(CsvRow(day, EXPENSE, "Ăn uống", 30_000, "Phở"))), text)
    }

    @Test fun monthRangeCoversWholeMonthAndNamesFile() {
        val range = ExportRange(YearMonth.of(2026, 2))
        assertEquals(LocalDate.of(2026, 2, 1), range.start)
        assertEquals(LocalDate.of(2026, 2, 28), range.end)
        assertEquals("chi-tieu-2026-02.csv", range.fileName)
    }

    @Test fun allRangeHasNoBounds() {
        val range = ExportRange(null)
        assertNull(range.start)
        assertNull(range.end)
        assertEquals("chi-tieu-tat-ca.csv", range.fileName)
    }
}
