package com.lichsu.budget_tracker.data.repository

import com.lichsu.budget_tracker.data.local.AppDatabase
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType
import com.lichsu.budget_tracker.domain.CategorySuggester
import com.lichsu.budget_tracker.domain.QuickEntryParser
import jakarta.inject.Inject
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** Bản nháp để điền vào form giao dịch. null (hoặc ghi chú rỗng) = không đọc được, form giữ nguyên ô đó. */
data class QuickEntryDraft(
    val amount: Long?,
    val type: TransactionType?,
    val categoryId: Long?,
    val date: LocalDate?,
    val note: String,
)

/** F13: nối bộ tách câu và bộ đoán danh mục (hai hàm thuần trong domain/) với danh mục, ghi chú cũ trong Room. */
class QuickEntryRepository @Inject constructor(db: AppDatabase) {
    private val dao = db.categoryDao()

    // Dispatchers.Default: tính toán trên vài trăm ghi chú, không để chạy trên luồng giao diện.
    suspend fun interpret(text: String, today: LocalDate = LocalDate.now()): QuickEntryDraft =
        withContext(Dispatchers.Default) {
            val entry = QuickEntryParser.parse(text, today)
            val category = CategorySuggester.suggest(
                note = entry.note,
                type = entry.type,
                categories = dao.observeAll().first(),
                history = dao.recentNotes(HISTORY_SIZE),
            ) ?: entry.type?.let { dao.findDefault(it) } // biết loại thì dùng "Khác" của loại đó

            QuickEntryDraft(
                amount = entry.amount,
                type = entry.type ?: category?.type,
                categoryId = category?.id,
                date = entry.date,
                note = entry.note.take(MAX_NOTE_LENGTH),
            )
        }

    private companion object {
        // Đủ để học thói quen gần đây mà không phải đọc hết bảng giao dịch.
        const val HISTORY_SIZE = 500

        // Bằng maxLength của NoteInput trong form (TV2): dài hơn thì ô ghi chú không cho sửa nữa.
        const val MAX_NOTE_LENGTH = 60
    }
}
