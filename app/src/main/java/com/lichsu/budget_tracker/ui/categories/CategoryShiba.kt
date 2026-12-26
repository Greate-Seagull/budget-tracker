package com.lichsu.budget_tracker.ui.categories

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lichsu.budget_tracker.R
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType

// Các hình trong tài liệu Shiba dùng lại khóa biểu tượng của Room, kể cả khi người dùng đổi tên.
@DrawableRes
internal fun shibaCategoryRes(iconKey: String, type: TransactionType, isDefault: Boolean): Int =
    when {
        iconKey == CategoryIcons.FALLBACK_KEY && isDefault -> when {
            type == TransactionType.INCOME -> R.drawable.shiba_category_income_other
            else -> R.drawable.shiba_category_expense_other
        }
        else -> CategoryIcons.of(iconKey).artwork
    }

@Composable
internal fun CategoryArtwork(
    iconKey: String,
    type: TransactionType,
    isDefault: Boolean,
    modifier: Modifier = Modifier,
) {
    Image(
        painter = painterResource(shibaCategoryRes(iconKey, type, isDefault)),
        contentDescription = null,
        modifier = modifier,
    )
}

@Composable
internal fun CategoryBadge(category: CategoryUi, size: Dp = 40.dp) {
    val tint = Color(CategoryColors.argbOrFallback(category.colorHex))
    val background = tint.copy(alpha = 0.18f).compositeOver(MaterialTheme.colorScheme.surface)
    Box(
        modifier = Modifier.size(size).background(background, ShibaCategoryCardShape),
        contentAlignment = Alignment.Center,
    ) {
        CategoryArtwork(
            category.iconKey,
            category.type,
            category.isDefault,
            modifier = Modifier.size(size * 0.86f),
        )
    }
}
