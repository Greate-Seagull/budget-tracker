package com.lichsu.budget_tracker.ui.categories

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lichsu.budget_tracker.R
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType

internal val ShibaCategoryCardShape = RoundedCornerShape(12.dp)
private val ActiveTab = Color(0xFF006B68)

internal data class ShibaCategoryColors(
    val card: Color,
    val outline: Color,
    val tint: Color,
    val accent: Color,
    val idleTab: Color,
)

@Composable
internal fun shibaCategoryColors(): ShibaCategoryColors {
    val scheme = MaterialTheme.colorScheme
    return if (scheme.background.luminance() > 0.5f) {
        ShibaCategoryColors(
            card = Color.White,
            outline = Color(0xFFDFE8E9),
            tint = Color(0xFFDDF1EB),
            accent = ActiveTab,
            idleTab = Color(0xFFEEECFF),
        )
    } else {
        ShibaCategoryColors(
            card = scheme.surfaceContainer,
            outline = scheme.outlineVariant,
            tint = Color(0xFF233F3A),
            accent = Color(0xFF9BE1D5),
            idleTab = scheme.surfaceContainerHigh,
        )
    }
}

@Composable
internal fun ShibaCategoryTabs(
    type: TransactionType,
    onTypeChanged: (TransactionType) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = shibaCategoryColors()
    val shape = RoundedCornerShape(20.dp)
    Row(modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TransactionType.entries.forEach { option ->
            val selected = option == type
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 72.dp, minHeight = 48.dp)
                    .clip(shape)
                    .background(if (selected) ActiveTab else colors.idleTab)
                    .selectable(selected, onClick = { onTypeChanged(option) }, role = Role.Tab)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(
                        if (option == TransactionType.EXPENSE) R.string.category_group_expense
                        else R.string.category_group_income,
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
