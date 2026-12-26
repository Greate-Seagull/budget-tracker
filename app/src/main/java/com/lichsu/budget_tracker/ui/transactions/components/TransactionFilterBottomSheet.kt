package com.lichsu.budget_tracker.ui.transactions.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lichsu.budget_tracker.R
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType
import com.lichsu.budget_tracker.domain.model.AmountStats
import com.lichsu.budget_tracker.domain.toggle
import com.lichsu.budget_tracker.ui.categories.CategoryArtwork
import com.lichsu.budget_tracker.ui.categories.CategoryUi
import com.lichsu.budget_tracker.ui.categories.shibaCategoryColors
import com.lichsu.budget_tracker.ui.components.ShibaPanelShape
import com.lichsu.budget_tracker.ui.components.ShibaPrimaryButton
import com.lichsu.budget_tracker.ui.components.dialogs.AppBottomSheet
import com.lichsu.budget_tracker.ui.components.dialogs.DateRangeFilter
import com.lichsu.budget_tracker.ui.components.inputs.ChoiceChip
import com.lichsu.budget_tracker.ui.components.inputs.PriceRangeFilter
import com.lichsu.budget_tracker.ui.transactions.ShibaDateFormat
import com.lichsu.budget_tracker.ui.transactions.TransactionFilter
import com.lichsu.budget_tracker.util.MoneyFormat

private enum class FilterGroup { TYPE, CATEGORY, DATE, AMOUNT }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TransactionFilterBottomSheet(
    categories: List<CategoryUi>,
    amounts: AmountStats,
    applied: TransactionFilter,
    onApply: (TransactionFilter) -> Unit,
    trigger: @Composable (open: () -> Unit) -> Unit,
) {
    var draft by remember(applied) { mutableStateOf(applied) }
    var expanded by remember { mutableStateOf<FilterGroup?>(null) }

    AppBottomSheet(
        title = stringResource(R.string.shiba_filter_title),
        trigger = { open ->
            trigger {
                draft = applied
                expanded = null
                open()
            }
        },
        titleAlignment = Alignment.CenterStart,
        openExpanded = true,
        containerColor = MaterialTheme.colorScheme.background,
        lazyItemSpacing = 12.dp,
        lazyContent = { _, _ ->
            item(key = "intro") {
                Text(stringResource(R.string.shiba_filter_subtitle), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item(key = "conditions") {
                FilterConditions(draft, categories) { draft = it }
            }
            item(key = "groups") {
                val colors = shibaCategoryColors()
                val bounds = amounts.min..amounts.max
                val typeNames = draft.types.map { filterTypeLabel(it) }
                val categoryNames = categories.filter { it.id in draft.categoryIds }.map { it.name }

                fun toggle(group: FilterGroup) { expanded = if (expanded == group) null else group }

                Surface(shape = ShibaPanelShape, color = colors.card) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
                        FilterRow(stringResource(R.string.shiba_filter_type), typeNames.joinToString().ifEmpty {
                            stringResource(R.string.shiba_filter_any_type)
                        }, expanded == FilterGroup.TYPE, { toggle(FilterGroup.TYPE) }) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TransactionType.entries.forEach { type ->
                                    ChoiceChip(type in draft.types, { draft = draft.copy(types = draft.types.toggle(type)) }) {
                                        Text(filterTypeLabel(type))
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color = colors.outline)
                        FilterRow(stringResource(R.string.filter_category), categoryNames.joinToString().ifEmpty {
                            stringResource(R.string.shiba_filter_any_category)
                        }, expanded == FilterGroup.CATEGORY, { toggle(FilterGroup.CATEGORY) }) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                categories.forEach { category ->
                                    ChoiceChip(category.id in draft.categoryIds, {
                                        draft = draft.copy(categoryIds = draft.categoryIds.toggle(category.id))
                                    }) {
                                        CategoryArtwork(
                                            category.iconKey, category.type, category.isDefault,
                                            modifier = Modifier.size(23.dp),
                                        )
                                        Text(category.name)
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color = colors.outline)
                        FilterRow(stringResource(R.string.filter_date), dateLabel(draft), expanded == FilterGroup.DATE, {
                            toggle(FilterGroup.DATE)
                        }) {
                            DateRangeFilter(draft.dateRange, { draft = draft.copy(dateRange = it) })
                        }
                        HorizontalDivider(color = colors.outline)
                        FilterRow(stringResource(R.string.shiba_filter_amount), amountLabel(draft), expanded == FilterGroup.AMOUNT, {
                            toggle(FilterGroup.AMOUNT)
                        }) {
                            PriceRangeFilter(
                                histogram = amounts.histogram,
                                valueRange = bounds,
                                value = draft.amountRange ?: bounds,
                                onValueChange = { draft = draft.copy(amountRange = it) },
                            )
                        }
                    }
                }
            }
            item(key = "count") {
                Text(
                    stringResource(R.string.shiba_filter_count, draft.conditionCount),
                    Modifier.padding(horizontal = 14.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        footer = { close ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ShibaPrimaryButton(stringResource(R.string.action_apply), {
                    onApply(draft)
                    close()
                })
                OutlinedButton(
                    onClick = { draft = TransactionFilter(); expanded = null },
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text(stringResource(R.string.shiba_filter_clear), color = shibaCategoryColors().accent)
                }
            }
        },
    )
}

@Composable
private fun FilterRow(label: String, value: String, expanded: Boolean, onToggle: () -> Unit, content: @Composable () -> Unit) {
    Column {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Icon(
                if (expanded) Icons.Default.KeyboardArrowDown else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null, tint = shibaCategoryColors().accent,
            )
        }
        if (expanded) Column(Modifier.padding(bottom = 12.dp)) { content() }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FilterConditions(
    filter: TransactionFilter,
    categories: List<CategoryUi>,
    singleLine: Boolean = false,
    onChange: (TransactionFilter) -> Unit,
) {
    if (filter.conditionCount == 0) return
    val pills: @Composable () -> Unit = {
        filter.types.forEach { type ->
            FilterPill(filterTypeLabel(type)) { onChange(filter.copy(types = filter.types - type)) }
        }
        categories.filter { it.id in filter.categoryIds }.forEach { category ->
            FilterPill(category.name) { onChange(filter.copy(categoryIds = filter.categoryIds - category.id)) }
        }
        if (filter.dateRange != null) FilterPill(dateLabel(filter)) { onChange(filter.copy(dateRange = null)) }
        if (filter.amountRange != null) FilterPill(amountLabel(filter)) { onChange(filter.copy(amountRange = null)) }
    }
    if (singleLine) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            pills()
        }
    } else {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            pills()
        }
    }
}

@Composable
private fun FilterPill(label: String, onRemove: () -> Unit) {
    val colors = shibaCategoryColors()
    Surface(onClick = onRemove, color = colors.tint, shape = RoundedCornerShape(24.dp)) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = colors.accent, fontWeight = FontWeight.Bold)
            Icon(
                Icons.Default.Close, stringResource(R.string.shiba_remove_filter, label),
                Modifier.padding(start = 6.dp).size(16.dp), tint = colors.accent,
            )
        }
    }
}

@Composable
private fun dateLabel(filter: TransactionFilter): String =
    filter.dateRange?.let { "${it.start.format(ShibaDateFormat)} – ${it.end.format(ShibaDateFormat)}" }
        ?: stringResource(R.string.date_preset_all)

@Composable
private fun amountLabel(filter: TransactionFilter): String =
    filter.amountRange?.let { "${MoneyFormat.vnd(it.first)} – ${MoneyFormat.vnd(it.last)}" }
        ?: stringResource(R.string.price_all)

private val TransactionFilter.conditionCount: Int
    get() = types.size + categoryIds.size + (if (dateRange != null) 1 else 0) + (if (amountRange != null) 1 else 0)

@Composable
private fun filterTypeLabel(type: TransactionType): String =
    stringResource(if (type == TransactionType.EXPENSE) R.string.category_group_expense else R.string.category_group_income)
