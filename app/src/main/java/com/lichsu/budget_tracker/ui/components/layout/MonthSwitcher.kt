package com.lichsu.budget_tracker.ui.components.layout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.unit.dp
import com.lichsu.budget_tracker.ui.components.text.NormalText
import kotlinx.coroutines.flow.first
import java.time.YearMonth
import java.time.format.TextStyle

private sealed interface PickerItem {
    data class Year(val year: Int) : PickerItem
    data class Month(val value: YearMonth) : PickerItem
}

/** ... Dec, [2026], Jan, Feb ... (nhãn năm chèn trước tháng 1). */
private fun buildPickerItems(yearRange: IntRange): List<PickerItem> = buildList {
    for (y in yearRange) {
        for (m in 1..12) {
            if (m == 1) add(PickerItem.Year(y))
            add(PickerItem.Month(YearMonth.of(y, m)))
        }
    }
}

@Composable
fun MonthSwitcher(
    selected: YearMonth,
    onSelected: (YearMonth) -> Unit = {},
    modifier: Modifier = Modifier,
    yearRange: IntRange = (selected.year - 10)..(selected.year + 10),
) {
    val pickerItems = remember(yearRange) { buildPickerItems(yearRange) }
    val selectedIndex = remember(pickerItems, selected) { pickerItems.indexOf(PickerItem.Month(selected)) }
    val startIndex = (selectedIndex - 2).coerceAtLeast(0)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = startIndex)

    LaunchedEffect(selected, selectedIndex) {
        if (selectedIndex < 0) return@LaunchedEffect
        val layout = snapshotFlow { listState.layoutInfo }.first { it.totalItemsCount > 0 }
        val selectedKey = selected.toString()
        val isFullyVisible = layout.visibleItemsInfo.any { item ->
            item.key == selectedKey && item.offset >= layout.viewportStartOffset &&
                item.offset + item.size <= layout.viewportEndOffset
        }
        if (!isFullyVisible) listState.scrollToItem(selectedIndex)
    }

    LazyRow(
        state = listState,
        modifier = modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(pickerItems, key = { item ->
            when (item) {
                is PickerItem.Year -> item.year
                is PickerItem.Month -> item.value.toString()
            }
        }) { item ->
            when (item) {
                is PickerItem.Year -> YearLabel(item.year)
                is PickerItem.Month -> MonthChip(
                    month = item.value,
                    selected = item.value == selected,
                    onClick = { onSelected(item.value) },
                )
            }
        }
    }
}

@Composable
private fun YearLabel(year: Int) {
    NormalText(
        label = year.toString(),
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(horizontal = 14.dp),
    )
}

@Composable
private fun MonthChip(month: YearMonth, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (selected) scheme.primary else scheme.secondary,
        modifier = Modifier.selectable(selected = selected, onClick = onClick),
    ) {
        NormalText(
            label = month.month.getDisplayName(TextStyle.SHORT, LocalLocale.current.platformLocale),
            color = if (selected) scheme.onPrimary else scheme.onSecondary,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
        )
    }
}
