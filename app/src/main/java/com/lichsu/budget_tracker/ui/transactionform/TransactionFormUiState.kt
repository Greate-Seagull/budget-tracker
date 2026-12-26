package com.lichsu.budget_tracker.ui.transactionform

import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType
import com.lichsu.budget_tracker.domain.AmountError
import com.lichsu.budget_tracker.ui.categories.CategoryUi
import java.time.LocalDate

data class TransactionFormUiState(
    // Domain data
    val type: TransactionType = TransactionType.EXPENSE,
    internal val categoriesByType: Map<TransactionType, List<CategoryUi>> = emptyMap(),
    /** Chỉ chứa chữ số ("1250000"); dấu chấm chỉ là phần hiển thị. */
    val amountText: String = "",
    val selectedCategoryId: Long? = null,
    val date: LocalDate = LocalDate.now(),
    val note: String = "",
    // UI data
    val isEditing: Boolean = false,
    val isDuplicate: Boolean = false,
    val isLoading: Boolean = false,
    val amountError: AmountError? = null,
    val categoryError: Boolean = false,
    val isSaving: Boolean = false,
) {
    val categories: List<CategoryUi>
        get() = categoriesByType[type].orEmpty()

    val selectedCategory: CategoryUi?
        get() = categories.find { it.id == selectedCategoryId }
}
