package com.lichsu.budget_tracker.domain

import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.Normalizer
import java.time.DateTimeException
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

/** Những gì đọc được từ một câu nhập nhanh. null = câu không nói tới, form giữ nguyên ô đó. */
data class QuickEntry(
    val amount: Long?,
    val type: TransactionType?,
    val date: LocalDate?,
    val note: String,
)

/**
 * F13: tách "phở 45k hôm qua" thành số tiền, ngày và ghi chú. Hàm thuần, test bằng JUnit trên JVM.
 *
 * Cách làm: cắt câu thành từng từ, tìm cụm chỉ ngày rồi cụm chỉ số tiền, đánh dấu các từ đã dùng;
 * phần còn lại là ghi chú. Ngày tìm trước để "5 ngày trước" không bị đọc thành phần lẻ của "8 triệu".
 *
 * Các từ so đúng chữ có dấu (kèm dạng gõ không dấu): bỏ dấu hết thì "2 ngăn" thành "2 ngàn", "1 ti vi" thành "1 tỉ".
 */
object QuickEntryParser {
    /** [raw]: chữ người dùng gõ, để ghép lại ghi chú. [key]: chữ thường, bỏ dấu câu ở hai đầu, để so khớp. */
    private class Word(val raw: String) {
        val key = raw.lowercase().trim { !it.isLetterOrDigit() }
        var used = false
    }

    private class Found<T>(val value: T, val words: IntRange)

    fun parse(text: String, today: LocalDate): QuickEntry {
        // NFC: vài bàn phím gửi "ở" thành ba ký tự rời, so chữ sẽ không khớp.
        val words = Normalizer.normalize(text, Normalizer.Form.NFC).split(WHITESPACE).filter { it.isNotEmpty() }.map(::Word)

        val date = words.findFirst { dateAt(it, today) }
        val amount = words.findFirst { amountAt(it) } ?: words.findFirst { bareAmountAt(it) }
        val type = words.leadingType(amount)
            ?: TransactionType.INCOME.takeIf { INCOME_PHRASES.any { phrase -> words.indices.any { words.matches(it, phrase) } } }

        return QuickEntry(amount?.value, type, date?.value, words.remainingNote())
    }

    /** Thử lần lượt từng vị trí; thấy thì đánh dấu các từ đã dùng. */
    private fun <T> List<Word>.findFirst(at: List<Word>.(Int) -> Found<T>?): Found<T>? =
        indices.firstNotNullOfOrNull { at(it) }?.also { found -> found.words.forEach { this[it].used = true } }

    private fun List<Word>.key(index: Int): String? = getOrNull(index)?.takeUnless { it.used }?.key

    private fun List<Word>.matches(index: Int, phrase: List<String>): Boolean =
        phrase.indices.all { key(index + it) == phrase[it] }

    // ---- Số tiền ----

    /** Số có đơn vị ("45k", "1tr2", "1,5 triệu", "45000 đ") hoặc có dấu ngăn cách nghìn ("45.000"). */
    private fun List<Word>.amountAt(index: Int): Found<Long>? {
        val spoken = spokenNumberAt(index)
        val match = NUMBER.matchEntire(spoken?.value?.toString() ?: key(index) ?: return null) ?: return null
        val (digits, attachedUnit, tail) = match.destructured
        val grouped = GROUPED.matches(digits)
        val number = if (grouped) digits.filter(Char::isDigit) else digits.replace(',', '.')

        var last = spoken?.words?.last ?: index
        val unit = when {
            attachedUnit.isNotEmpty() -> UNITS[attachedUnit] ?: return null // "4g", "2h" không phải tiền
            else -> UNITS[key(last + 1)]?.also { last++ }
        }
        if (unit == null && !grouped) return null

        var value = BigDecimal(number) * BigDecimal(unit ?: 1)
        if (unit != null && unit > 1) {
            if (tail.isNotEmpty()) {
                value += fraction(tail, unit) // 1tr2 = 1,2 triệu; 1tr25 = 1,25 triệu
            } else {
                separateTail(last + 1, unit)?.let {
                    value += it.value
                    last = it.words.last
                }
            }
        }
        if (unit != 1L && UNITS[key(last + 1)] == 1L) last++ // "45 nghìn đồng"
        return value.toAmount()?.let { Found(it, index..last) }
    }

    /** Phần lẻ viết rời sau đơn vị: "rưỡi", "200 nghìn", "2" (1 triệu 2), "50" (1 triệu 50 = 1.050.000). */
    private fun List<Word>.separateTail(index: Int, unit: Long): Found<BigDecimal>? {
        val next = key(index) ?: return null
        if (next in HALF) return Found(BigDecimal(unit / 2), index..index)
        if (unit < MILLION) return null

        amountAt(index)?.takeIf { it.value < unit }?.let { return Found(BigDecimal(it.value), it.words) }

        val number = shortNumberAt(index) ?: return null
        if (key(number.words.last + 1) in COUNTERS) return null // "2 triệu 3 cái áo": số 3 là số lượng
        val value = if (number.value < 10) fraction("${number.value}", unit) else BigDecimal(number.value * (unit / 1000))
        return Found(value, number.words)
    }

    private fun List<Word>.shortNumberAt(index: Int): Found<Long>? =
        key(index)?.takeIf { it.matches(SHORT_NUMBER) }?.let { Found(it.toLong(), index..index) } ?: spokenNumberAt(index)

    /** Số từ 1 đến 999 viết bằng chữ: bộ nhận giọng nói có thể trả "bốn mươi lăm nghìn" thay cho "45 nghìn". */
    private fun List<Word>.spokenNumberAt(index: Int): Found<Long>? {
        var next = index
        var value = 0L
        fun digit(at: Int) = DIGIT_WORDS[key(at)]

        digit(next)?.takeIf { key(next + 1) == "trăm" }?.let { hundreds ->
            value = hundreds * 100
            next += 2
            if (key(next) in ZERO_TENS && digit(next + 1) != null) next++ // "một trăm linh năm"
        }
        val tens = digit(next)?.takeIf { key(next + 1) in TENS }
        if (tens != null) {
            value += tens * 10
            next += 2
        } else if (key(next) == "mười") {
            value += 10
            next++
        }
        digit(next)?.let { units ->
            value += units
            next++
        }
        return if (next == index) null else Found(value, index until next)
    }

    private fun fraction(digits: String, unit: Long): BigDecimal =
        BigDecimal(digits).movePointLeft(digits.length) * BigDecimal(unit)

    /** Số trần, chỉ xét khi cả câu không có số tiền rõ ràng. Bội của 500 để "tết 2026" không thành tiền. */
    private fun List<Word>.bareAmountAt(index: Int): Found<Long>? =
        key(index)?.takeIf { it.matches(BARE_NUMBER) }?.let { BigDecimal(it).toAmount() }
            ?.takeIf { it % 500 == 0L }
            ?.let { Found(it, index..index) }

    private fun BigDecimal.toAmount(): Long? =
        setScale(0, RoundingMode.DOWN)
            .takeIf { it.signum() > 0 && it <= BigDecimal(AmountValidator.MAX_AMOUNT) }
            ?.toLong()

    // ---- Ngày ----

    private fun List<Word>.dateAt(index: Int, today: LocalDate): Found<LocalDate>? =
        relativeDayAt(index, today) ?: weekdayAt(index, today) ?: calendarDateAt(index, today)

    private fun List<Word>.relativeDayAt(index: Int, today: LocalDate): Found<LocalDate>? {
        RELATIVE_DAYS.forEach { (phrase, daysAgo) ->
            if (matches(index, phrase)) return Found(today.minusDays(daysAgo), index until index + phrase.size)
        }
        val days = shortNumberAt(index) ?: return null
        val end = days.words.last
        if (key(end + 1) !in DAY || key(end + 2) !in BEFORE) return null
        return Found(today.minusDays(days.value), index..end + 2)
    }

    /** "thứ 2" là thứ Hai gần nhất đã qua (kể cả hôm nay); thêm "tuần trước" là của tuần trước, tuần bắt đầu thứ Hai. */
    private fun List<Word>.weekdayAt(index: Int, today: LocalDate): Found<LocalDate>? {
        val (phrase, day) = WEEKDAYS.firstOrNull { (phrase, _) -> matches(index, phrase) } ?: return null
        val end = index + phrase.size
        if (LAST_WEEK.any { matches(end, it) }) {
            val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(1)
            return Found(monday.with(TemporalAdjusters.nextOrSame(day)), index..end + 1)
        }
        return Found(today.with(TemporalAdjusters.previousOrSame(day)), index until end)
    }

    /** "12/11", "ngày 12/11/2026", "ngày 12", "ngày 12 tháng 11". Không ghi năm thì lấy lần gần nhất đã qua. */
    private fun List<Word>.calendarDateAt(index: Int, today: LocalDate): Found<LocalDate>? {
        val hasPrefix = key(index) in DAY
        val at = if (hasPrefix) index + 1 else index
        val text = key(at) ?: return null

        SLASH_DATE.matchEntire(text)?.let { match ->
            val (day, month, year) = match.destructured
            val date = if (year.isEmpty()) latestDate(day.toInt(), month.toInt(), today)
            else dateOrNull(if (year.length == 2) 2000 + year.toInt() else year.toInt(), month.toInt(), day.toInt())
            return date?.let { Found(it, index..at) }
        }

        if (!hasPrefix || !text.matches(DAY_NUMBER)) return null
        val month = key(at + 2)?.takeIf { key(at + 1) in MONTH && it.matches(DAY_NUMBER) }
        return if (month != null) latestDate(text.toInt(), month.toInt(), today)?.let { Found(it, index..at + 2) }
        else latestDayOfMonth(text.toInt(), today)?.let { Found(it, index..at) }
    }

    // 8 năm: khoảng cách xa nhất giữa hai năm nhuận liền nhau (1896–1904), đủ cho 29/2.
    private fun latestDate(day: Int, month: Int, today: LocalDate): LocalDate? =
        (0..8).firstNotNullOfOrNull { ago -> dateOrNull(today.year - ago, month, day)?.takeIf { it <= today } }

    private fun latestDayOfMonth(day: Int, today: LocalDate): LocalDate? =
        (0L..2L).firstNotNullOfOrNull { ago ->
            val month = YearMonth.from(today).minusMonths(ago)
            dateOrNull(month.year, month.monthValue, day)?.takeIf { it <= today }
        }

    private fun dateOrNull(year: Int, month: Int, day: Int): LocalDate? =
        try {
            LocalDate.of(year, month, day)
        } catch (_: DateTimeException) {
            null // 31/2, 15/13: không phải ngày, để nguyên trong ghi chú
        }

    // ---- Loại và ghi chú ----

    /** "thu 5 triệu…", "chi 45k…": chỉ tính khi số tiền đứng ngay sau, vì "Chi" còn là tên người. */
    private fun List<Word>.leadingType(amount: Found<Long>?): TransactionType? {
        if (amount?.words?.first != 1) return null
        val type = when (first().key) {
            "thu" -> TransactionType.INCOME
            "chi" -> TransactionType.EXPENSE
            else -> return null
        }
        first().used = true
        return type
    }

    private fun List<Word>.remainingNote(): String {
        val rest = filterNot { it.used }.dropLastWhile { it.key in LINKING_WORDS }
        return rest.joinToString(" ") { it.raw }
            .trim { it.isWhitespace() || it in ",.;:-" }
            .replaceFirstChar(Char::uppercaseChar)
    }

    // ---- Từ vựng ----

    private const val MILLION = 1_000_000L

    private val WHITESPACE = Regex("\\s+")

    // Số, rồi đơn vị viết liền (nếu có), rồi phần lẻ viết liền (nếu có): "1tr2" → 1, tr, 2.
    private val NUMBER = Regex("(\\d{1,3}(?:[.,]\\d{3})+|\\d+(?:[.,]\\d+)?)(?:(\\p{L}+)(\\d{1,3})?)?")
    private val GROUPED = Regex("\\d{1,3}(?:[.,]\\d{3})+")
    private val SHORT_NUMBER = Regex("\\d{1,3}")
    private val BARE_NUMBER = Regex("\\d{4,12}")
    private val DAY_NUMBER = Regex("\\d{1,2}")
    private val SLASH_DATE = Regex("(\\d{1,2})/(\\d{1,2})(?:/(\\d{4}|\\d{2}))?")

    // Không có "ti" (tỉ gõ không dấu): "mua 1 ti vi 8 triệu" sẽ thành 1 tỉ.
    private val UNITS: Map<String?, Long> = mapOf(
        "đ" to 1L, "d" to 1L, "đồng" to 1L, "dong" to 1L, "vnđ" to 1L, "vnd" to 1L,
        "k" to 1_000L, "nghìn" to 1_000L, "nghin" to 1_000L, "ngàn" to 1_000L, "ngan" to 1_000L,
        "tr" to MILLION, "triệu" to MILLION, "trieu" to MILLION,
        "tỷ" to 1_000_000_000L, "tỉ" to 1_000_000_000L, "ty" to 1_000_000_000L,
    )
    private val HALF = setOf("rưỡi", "ruoi")
    private val DIGIT_WORDS: Map<String?, Long> = mapOf(
        "một" to 1L, "mốt" to 1L, "hai" to 2L, "ba" to 3L, "bốn" to 4L, "tư" to 4L, "năm" to 5L, "lăm" to 5L,
        "sáu" to 6L, "bảy" to 7L, "bẩy" to 7L, "tám" to 8L, "chín" to 9L,
    )
    private val TENS = setOf("mươi", "chục")
    private val ZERO_TENS = setOf("linh", "lẻ")
    private val COUNTERS = setOf(
        "cái", "chiếc", "con", "ly", "cốc", "tô", "bát", "phần", "suất", "hộp", "chai", "lon", "gói", "túi",
        "cuốn", "quyển", "đôi", "bộ", "vé", "người", "ngày", "tuần", "tháng", "lần", "kg", "lít", "món",
    )

    private val DAY = setOf("ngày", "ngay")
    private val BEFORE = setOf("trước", "truoc")
    private val MONTH = setOf("tháng", "thang")

    private val RELATIVE_DAYS: List<Pair<List<String>, Long>> = buildList {
        listOf("hôm", "home").forEach { // "home": bàn phím tiếng Anh tự sửa "hom qua" thành "home qua"
            add(listOf(it, "nay") to 0L)
            add(listOf(it, "qua") to 1L)
            add(listOf(it, "kia") to 2L)
        }
        listOf("sáng", "trưa", "chiều", "tối", "đêm").forEach {
            add(listOf(it, "nay") to 0L)
            add(listOf(it, "qua") to 1L)
        }
    }.withUnaccented()

    // "thứ" phải có dấu: "thu 5 triệu" là khoản thu, không phải thứ Năm.
    private val WEEKDAYS: List<Pair<List<String>, DayOfWeek>> = buildList {
        listOf("hai", "ba", "tư", "năm", "sáu", "bảy").forEachIndexed { index, name ->
            val day = DayOfWeek.of(index + 1)
            val number = "${index + 2}"
            add(listOf("thứ", number) to day)
            add(listOf("thứ", name) to day)
            add(listOf("t$number") to day)
        }
        add(listOf("chủ", "nhật") to DayOfWeek.SUNDAY)
        add(listOf("chu", "nhat") to DayOfWeek.SUNDAY)
        add(listOf("cn") to DayOfWeek.SUNDAY)
    }
    private val LAST_WEEK = listOf(listOf("tuần", "trước"), listOf("tuan", "truoc"))

    private val INCOME_PHRASES = listOf(
        listOf("bán"), listOf("hoàn", "tiền"), listOf("được", "cho"), listOf("được", "tặng"),
    )

    // Từ nối còn sót ở cuối ghi chú sau khi lấy số tiền và ngày ra: "đổ xăng hết 80k vào hôm qua".
    private val LINKING_WORDS = setOf("", "hết", "mất", "giá", "vào", "lúc", "là")

    private fun <T> List<Pair<List<String>, T>>.withUnaccented() =
        this + map { (phrase, value) -> phrase.map(String::removeDiacritics) to value }
}
