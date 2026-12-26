package com.lichsu.budget_tracker.domain

import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType.EXPENSE
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType.INCOME
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuickEntryParserTest {
    private val today = LocalDate.of(2026, 12, 26) // thứ Bảy

    private fun parse(text: String) = QuickEntryParser.parse(text, today)
    private fun amount(text: String) = parse(text).amount
    private fun date(text: String) = parse(text).date

    @Test fun typicalSentenceIsSplitIntoAmountDateAndNote() {
        assertEquals(
            QuickEntry(amount = 45_000, type = null, date = LocalDate.of(2026, 12, 25), note = "Phở"),
            parse("phở 45k hôm qua"),
        )
    }

    @Test fun emptyOrPlainTextHasNoAmountAndNoDate() {
        assertEquals(QuickEntry(null, null, null, ""), parse("   "))
        assertEquals(QuickEntry(null, null, null, "Ăn trưa với Lan"), parse("ăn trưa với Lan"))
    }

    // ---- Số tiền ----

    @Test fun thousandUnits() = listOf("45k", "45K", "45 k", "45 nghìn", "45 ngàn", "45 nghin", "45 nghìn đồng")
        .forEach { assertEquals(it, 45_000L, amount("phở $it")) }

    @Test fun plainAndGroupedNumbers() {
        listOf("45000", "45.000", "45,000", "45.000đ", "45000 đ", "45.000 VNĐ", "45000 đồng")
            .forEach { assertEquals(it, 45_000L, amount("phở $it")) }
        assertEquals(1_250_000L, amount("1.250.000 tiền áo"))
    }

    @Test fun millionUnitsWithFractionOrTail() {
        mapOf(
            "2tr" to 2_000_000L,
            "1tr2" to 1_200_000L,
            "1tr25" to 1_250_000L,
            "1tr250" to 1_250_000L,
            "1,5 triệu" to 1_500_000L,
            "1.5tr" to 1_500_000L,
            "1 triệu rưỡi" to 1_500_000L,
            "1 triệu 2" to 1_200_000L,
            "1 triệu 50" to 1_050_000L,
            "1 triệu 200" to 1_200_000L,
            "1 triệu 200 nghìn" to 1_200_000L,
            "1tr 200k" to 1_200_000L,
            "2 tỷ" to 2_000_000_000L,
            "1 tỉ 2" to 1_200_000_000L,
            "45k5" to 45_500L,
        ).forEach { (text, expected) -> assertEquals(text, expected, amount("mua đồ $text")) }
    }

    @Test fun quantityAndModelNumbersAreNotTheAmount() {
        assertEquals(300_000L, amount("mua 2 áo 300k"))
        assertEquals(22_000_000L, amount("iphone 16 22 triệu"))
        assertEquals(500_000L, amount("lì xì tết 2026 500k"))
        assertEquals(8_500_000L, amount("lương tháng 12 8tr5"))
        assertEquals(2_000_000L, amount("2 triệu 3 cái áo"))
        assertEquals("2 triệu 3 cái áo", "3 cái áo", parse("2 triệu 3 cái áo").note)
        listOf("phở 45", "tết 2026", "sim 4g", "họp 2h").forEach { assertNull(it, amount(it)) }
    }

    // Bỏ dấu thì "ngăn" thành "ngan", "ti vi" thành "tỉ": phải so đúng chữ người dùng gõ.
    @Test fun wordsThatOnlyLookLikeUnitsWithoutAccentsAreIgnored() {
        assertEquals(QuickEntry(500_000, null, null, "Mua tủ 2 ngăn"), parse("mua tủ 2 ngăn 500k"))
        assertEquals(QuickEntry(8_000_000, null, null, "Mua 1 ti vi"), parse("mua 1 ti vi 8 triệu"))
    }

    @Test fun firstAmountWinsAndTheRestStaysVisibleInTheNote() {
        assertEquals(QuickEntry(1_200_000, null, null, "Áo quần 300k"), parse("áo 1tr2 quần 300k"))
    }

    @Test fun amountOutsideTheAllowedRangeIsNotFilled() {
        listOf("0k", "999 tỷ", "99999999999999999999999k").forEach { assertNull(it, amount("nhà $it")) }
        assertEquals(100_000_000_000L, amount("nhà 100 tỷ"))
    }

    // Bộ nhận giọng nói có thể trả số bằng chữ.
    @Test fun numbersSpokenAsWords() {
        mapOf(
            "năm nghìn" to 5_000L,
            "mười lăm nghìn" to 15_000L,
            "bốn mươi lăm nghìn" to 45_000L,
            "hai mươi mốt nghìn đồng" to 21_000L,
            "ba trăm nghìn" to 300_000L,
            "một trăm linh năm nghìn" to 105_000L,
            "hai trăm năm mươi nghìn" to 250_000L,
            "hai triệu" to 2_000_000L,
            "một triệu hai" to 1_200_000L,
            "một triệu rưỡi" to 1_500_000L,
            "một triệu hai trăm" to 1_200_000L,
            "một triệu hai trăm nghìn" to 1_200_000L,
        ).forEach { (text, expected) -> assertEquals(text, QuickEntry(expected, null, null, "Mua đồ"), parse("mua đồ $text")) }
        assertEquals(today.minusDays(3), date("phở 45k ba ngày trước"))
    }

    // "ba", "năm", "tư" còn nghĩa khác: chỉ là số tiền khi đứng ngay trước nghìn, triệu, tỷ.
    @Test fun numberWordsWithoutAMoneyUnitStayInTheNote() {
        assertEquals(QuickEntry(2_000_000, null, null, "Cho ba"), parse("cho ba 2 triệu"))
        assertEquals(QuickEntry(200_000, null, null, "Mua hai ba lô"), parse("mua hai ba lô hai trăm nghìn"))
        assertEquals(QuickEntry(2_000_000, null, null, "Ba cái áo"), parse("hai triệu ba cái áo"))
        assertEquals(QuickEntry(null, null, null, "Học phí năm hai"), parse("học phí năm hai"))
    }

    // ---- Ngày ----

    @Test fun relativeDays() {
        mapOf(
            "hôm nay" to 0L, "sáng nay" to 0L, "hôm qua" to 1L, "hom qua" to 1L, "Tối qua" to 1L,
            "hôm kia" to 2L, "3 ngày trước" to 3L, "10 ngay truoc" to 10L,
        ).forEach { (text, ago) -> assertEquals(text, today.minusDays(ago), date("phở 45k $text")) }
    }

    // Bàn phím tiếng Anh tự đổi "hom" thành "home" sau khi gõ xong từ kế tiếp (thấy trên Gboard).
    @Test fun homeFromEnglishAutocorrectIsReadAsHom() {
        assertEquals(QuickEntry(45_000, null, today.minusDays(1), "Pho bo"), parse("pho bo 45k home qua"))
        assertEquals(today.minusDays(2), date("pho 45k home kia"))
    }

    @Test fun weekdayIsTheMostRecentOneAndTodayCounts() {
        assertEquals(LocalDate.of(2026, 12, 21), date("phở 45k thứ 2"))
        assertEquals(LocalDate.of(2026, 12, 24), date("phở 45k thứ năm"))
        assertEquals(LocalDate.of(2026, 12, 25), date("phở 45k t6"))
        assertEquals(today, date("phở 45k thứ Bảy"))
        assertEquals(LocalDate.of(2026, 12, 20), date("phở 45k chủ nhật"))
    }

    @Test fun weekdayOfLastWeekUsesTheWeekStartingOnMonday() {
        assertEquals(LocalDate.of(2026, 12, 14), date("phở 45k thứ 2 tuần trước"))
        assertEquals(LocalDate.of(2026, 12, 20), date("phở 45k chủ nhật tuần trước"))
        assertEquals("Phở", parse("phở 45k thứ 2 tuần trước").note)
    }

    @Test fun calendarDatesWithoutYearAreNeverInTheFuture() {
        assertEquals(LocalDate.of(2026, 11, 12), date("phở 45k 12/11"))
        assertEquals(LocalDate.of(2025, 12, 31), date("phở 45k 31/12"))
        assertEquals(LocalDate.of(2026, 12, 5), date("phở 45k ngày 5"))
        assertEquals(LocalDate.of(2026, 11, 30), date("phở 45k ngày 30"))
        assertEquals(LocalDate.of(2026, 11, 12), date("phở 45k ngày 12 tháng 11"))
        assertEquals(LocalDate.of(2024, 2, 29), date("phở 45k 29/2")) // lùi tới năm nhuận gần nhất
    }

    @Test fun calendarDateWithYearIsKeptAsWritten() {
        assertEquals(LocalDate.of(2024, 3, 8), date("quà 200k ngày 8/3/2024"))
        assertEquals(LocalDate.of(2024, 3, 8), date("quà 200k 08/03/24"))
        assertEquals("Quà", parse("quà 200k ngày 8/3/2024").note)
    }

    @Test fun impossibleDatesAreLeftInTheNote() {
        assertEquals(QuickEntry(45_000, null, null, "Phở 31/2"), parse("phở 45k 31/2"))
        assertNull(date("phở 45k 0 ngày trướcc"))
        assertNull(date("phở 45k 15/13"))
    }

    @Test fun dayCountIsNotReadAsPartOfTheAmount() {
        val entry = parse("lương 8 triệu 5 ngày trước")
        assertEquals(8_000_000L, entry.amount)
        assertEquals(today.minusDays(5), entry.date)
    }

    // ---- Loại ----

    @Test fun leadingThuOrChiBeforeTheAmountSetsTheType() {
        assertEquals(QuickEntry(5_000_000, INCOME, null, "Tiền hàng"), parse("thu 5 triệu tiền hàng"))
        assertEquals(QuickEntry(45_000, EXPENSE, null, "Phở"), parse("Chi 45k phở"))
        assertEquals("Chi Lan mượn", parse("Chi Lan mượn 200k").note)
        assertNull(parse("Chi Lan mượn 200k").type)
    }

    @Test fun sellingOrRefundIsIncome() {
        assertEquals(INCOME, parse("bán sách cũ 300k").type)
        assertEquals(INCOME, parse("shopee hoàn tiền 120k").type)
        assertNull(parse("mừng cưới bạn 200k").type)
    }

    // ---- Ghi chú ----

    @Test fun noteDropsLeftoverPunctuationAndLinkingWords() {
        assertEquals("Cơm gà, trà đá", parse("cơm gà, trà đá, 65k").note)
        assertEquals("Đổ xăng", parse("đổ xăng hết 80k vào hôm qua").note)
        assertEquals("", parse("45k hôm qua").note)
    }

    @Test fun decomposedUnicodeFromSomeKeyboardsIsUnderstood() {
        val decomposed = java.text.Normalizer.normalize("phở 45 nghìn hôm kia", java.text.Normalizer.Form.NFD)
        assertEquals(QuickEntry(45_000, null, today.minusDays(2), "Phở"), parse(decomposed))
    }

    // Người dùng gõ gì cũng được: không câu nào được làm app dừng.
    @Test fun strangeInputNeverCrashes() {
        listOf("k", "tr", "/", "1/", "//", "thứ", "ngày", "ngày tháng", "1tr2tr3", "...", "45k45k", "😀 45k", "-", "0/0", "ngày 99", "9999999999 ngày trước", "a".repeat(5_000))
            .forEach { parse(it) }
        assertEquals(45_000L, amount("😀 45k"))
    }
}
