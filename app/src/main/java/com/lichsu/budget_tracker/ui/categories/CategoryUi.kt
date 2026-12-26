package com.lichsu.budget_tracker.ui.categories

import com.lichsu.budget_tracker.data.local.entity.categories.CategoryEntity
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType

data class CategoryUi(
    val id: Long,
    val name: String,
    val type: TransactionType = TransactionType.EXPENSE,
    val iconKey: String = CategoryIcons.FALLBACK_KEY,
    val colorHex: String = CategoryColors.FALLBACK,
    val isDefault: Boolean = false,
)

fun CategoryEntity.toUi() = CategoryUi(id, name, type, iconKey, colorHex, isDefault)
