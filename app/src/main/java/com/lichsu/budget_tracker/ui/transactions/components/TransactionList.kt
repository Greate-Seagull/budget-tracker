package com.lichsu.budget_tracker.ui.transactions.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import com.lichsu.budget_tracker.ui.components.layout.rememberNumberFormat
import com.lichsu.budget_tracker.ui.transactions.TransactionListItem
import com.lichsu.budget_tracker.ui.transactions.indexOfMonthLabel
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt

/** Khoảng trống ở đáy danh sách cho nút + nổi (nút 56.dp, lề 16.dp, thêm 16.dp cho thoáng). */
private val AddButtonClearance = 88.dp

@Composable
fun TransactionList(
    items: List<TransactionListItem>,
    selectedMonth: YearMonth,
    today: LocalDate,
    modifier: Modifier = Modifier,
    onMonthChanged: (YearMonth) -> Unit,
    onRowClicked: (Long) -> Unit,
) {
    val locale = LocalLocale.current.platformLocale
    val numberFormat = rememberNumberFormat()
    val monthIndex = remember(items, selectedMonth) { items.indexOfMonthLabel(selectedMonth) }

    val screenHeightPx = LocalWindowInfo.current.containerSize.height
    var listTopInWindow by remember { mutableIntStateOf(0) }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val monthLabelHeight = with(density) { MonthLabelDefaults.Height.roundToPx() }
        // reverseLayout: offset của item tính từ đáy lên, gốc nằm ngay trên khoảng trống dành cho nút +.
        val contentHeight = constraints.maxHeight - with(density) { AddButtonClearance.roundToPx() }
        // Nhãn tháng nằm ở đầu danh sách, các ngày của tháng hiện bên dưới.
        val monthOffset = -(contentHeight - monthLabelHeight).coerceAtLeast(0)
        // Tâm màn hình, quy về cùng hệ toạ độ với offset của item.
        val screenCenterInList = contentHeight - (screenHeightPx / 2 - listTopInWindow)
        val listState = rememberLazyListState(
            initialFirstVisibleItemIndex = monthIndex.coerceAtLeast(0),
            initialFirstVisibleItemScrollOffset = if (monthIndex >= 0) monthOffset else 0,
        )
        SyncMonthWithScroll(
            listState = listState,
            items = items,
            selectedMonth = selectedMonth,
            monthIndex = monthIndex,
            monthOffset = monthOffset,
            centerPx = screenCenterInList,
            onMonthChanged = onMonthChanged,
        )

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize()
                .onGloballyPositioned { listTopInWindow = it.positionInWindow().y.roundToInt() },
            contentPadding = PaddingValues(bottom = AddButtonClearance),
            reverseLayout = true,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            items(items, key = { it.key }, contentType = {
                when (it) { is TransactionListItem.DayItem -> "day"; is TransactionListItem.MonthItem -> "month" }
            }) { item ->
                when (item) {
                    is TransactionListItem.DayItem ->
                        DayCard(item.day, today, locale, numberFormat, onRowClicked)
                    is TransactionListItem.MonthItem -> MonthLabel(item.month)
                }
            }
        }
    }
}
