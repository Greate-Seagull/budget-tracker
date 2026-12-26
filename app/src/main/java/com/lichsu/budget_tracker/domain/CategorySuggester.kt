package com.lichsu.budget_tracker.domain

import com.lichsu.budget_tracker.data.local.entity.categories.CategoryEntity
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType

/** Ghi chú của một giao dịch cũ và danh mục người dùng đã chọn cho nó. Room đọc thẳng kết quả truy vấn vào đây. */
data class NotedCategory(val note: String, val categoryId: Long)

/**
 * F13: đoán danh mục từ ghi chú bằng cách cho điểm từng danh mục. Hàm thuần, không dùng mạng hay thư viện AI.
 *
 * - Tên danh mục có trong câu: [NAME_SCORE] điểm.
 * - Mỗi từ trong câu bỏ phiếu cho danh mục nó từng xuất hiện: số lần ở danh mục đó / (tổng số lần + 1).
 *   Từ chung như "mua" nằm rải nhiều danh mục nên phiếu tự loãng; +1 để từ mới gặp một lần chưa đủ quyết định.
 * - Có từ khóa quen thuộc ("phở", "xăng"): [KEYWORD_SCORE] điểm, dùng khi app chưa có giao dịch nào.
 *
 * Điểm cao nhất phải trên [MIN_SCORE] và không hòa, nếu không thì trả null để người dùng tự chọn.
 */
object CategorySuggester {
    private const val NAME_SCORE = 2.0
    private const val KEYWORD_SCORE = 0.6
    private const val MIN_SCORE = 0.5

    fun suggest(
        note: String,
        type: TransactionType?,
        categories: List<CategoryEntity>,
        history: List<NotedCategory>,
    ): CategoryEntity? {
        // Gõ không dấu thì bỏ dấu cả hai bên rồi so; gõ có dấu thì so đúng dấu ("số lượng" không phải "lương").
        val unaccented = note == note.removeDiacritics()
        fun wordsOf(text: String) = text.lowercase()
            .let { if (unaccented) it.removeDiacritics() else it }
            .split(NOT_LETTER_OR_DIGIT).filter { word -> word.any(Char::isLetter) }

        val noteWords = wordsOf(note)
        if (noteWords.isEmpty()) return null
        val sentence = noteWords.joinToString(" ", prefix = " ", postfix = " ")
        fun mentions(phrase: String) = wordsOf(phrase).let {
            it.isNotEmpty() && it.joinToString(" ", prefix = " ", postfix = " ") in sentence
        }

        val scores = mutableMapOf<Long, Double>()
        fun vote(categoryId: Long, points: Double) = scores.merge(categoryId, points, Double::plus)

        val past = history.map { wordsOf(it.note).toSet() to it.categoryId }
        noteWords.toSet().forEach { word ->
            val seenIn = past.filter { (words, _) -> word in words }.groupingBy { (_, id) -> id }.eachCount()
            val total = seenIn.values.sum()
            seenIn.forEach { (id, count) -> vote(id, count / (total + 1.0)) }
        }
        KEYWORDS.forEach { (iconKey, phrases) ->
            // Theo iconKey chứ không theo tên: đổi tên "Ăn uống" thành "Đồ ăn" thì từ khóa vẫn đúng.
            val category = categories.filter { it.iconKey == iconKey }.minByOrNull { it.id }
            if (category != null && phrases.any(::mentions)) vote(category.id, KEYWORD_SCORE)
        }
        val candidates = categories.filter { type == null || it.type == type }
        candidates.filter { !it.isDefault && mentions(it.name) }.forEach { vote(it.id, NAME_SCORE) }

        val ranked = candidates.map { it to (scores[it.id] ?: 0.0) }.sortedByDescending { (_, score) -> score }
        val (best, bestScore) = ranked.firstOrNull() ?: return null
        val runnerUp = ranked.getOrNull(1)?.second ?: 0.0
        return best.takeIf { bestScore > MIN_SCORE && bestScore > runnerUp }
    }

    private val NOT_LETTER_OR_DIGIT = Regex("[^\\p{L}\\p{N}]+")

    // Khóa là iconKey của danh mục có sẵn (SEEDED_CATEGORY_ICONS trong CategoryMigration.kt).
    private val KEYWORDS = mapOf(
        "food" to listOf(
            "phở", "bún", "cơm", "mì", "bánh", "xôi", "cháo", "lẩu", "nướng", "nhậu", "bia", "trà sữa", "cà phê", "cafe",
            "trà đá", "ăn sáng", "ăn trưa", "ăn tối", "ăn vặt", "đi ăn", "đi chợ", "nước mía",
        ),
        "transport" to listOf("xăng", "grab", "taxi", "xe buýt", "xe ôm", "gửi xe", "sửa xe", "rửa xe", "thay nhớt", "vé xe", "vé tàu", "vé máy bay"),
        "shopping" to listOf("áo", "quần", "giày", "dép", "túi xách", "ba lô", "mỹ phẩm", "shopee", "lazada", "tiki"),
        "home" to listOf("tiền nhà", "tiền điện", "tiền nước", "tiền phòng", "tiền trọ", "internet", "wifi", "gas"),
        "entertainment" to listOf("phim", "game", "karaoke", "du lịch", "hòa nhạc", "netflix", "spotify"),
        "education" to listOf("sách", "giáo trình", "học phí", "khóa học", "photo", "in bài", "in báo cáo", "bút"),
        "health" to listOf("thuốc", "khám", "bệnh viện", "nha khoa", "vitamin", "gym"),
        "salary" to listOf("lương"),
        "bonus" to listOf("thưởng"),
        "allowance" to listOf("bố mẹ gửi", "bố mẹ cho", "học bổng"),
    )
}
