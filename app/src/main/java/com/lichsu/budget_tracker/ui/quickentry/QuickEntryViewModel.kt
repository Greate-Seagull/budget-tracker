package com.lichsu.budget_tracker.ui.quickentry

import androidx.lifecycle.ViewModel
import com.lichsu.budget_tracker.data.repository.QuickEntryDraft
import com.lichsu.budget_tracker.data.repository.QuickEntryRepository
import com.lichsu.budget_tracker.ui.transactionform.TransactionFormViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import jakarta.inject.Inject

/** F13: ViewModel riêng để TransactionFormViewModel (TV2) không phải biết gì về nhập nhanh. */
@HiltViewModel
class QuickEntryViewModel @Inject constructor(private val repository: QuickEntryRepository) : ViewModel() {
    suspend fun interpret(text: String): QuickEntryDraft = repository.interpret(text)
}

/**
 * Điền bản nháp vào form bằng đúng các hàm mà form gọi khi người dùng tự nhập, nên việc kiểm số tiền
 * và báo lỗi vẫn chạy như thường. Phần nào câu không nói tới thì giữ nguyên.
 */
fun TransactionFormViewModel.fillFrom(draft: QuickEntryDraft) {
    draft.type?.let(::onTypeChanged)
    draft.amount?.let { onAmountChanged(it.toString()) }
    draft.categoryId?.let(::onCategoryChanged)
    draft.date?.let(::onDateChanged)
    if (draft.note.isNotEmpty()) onNoteChanged(draft.note)
}
