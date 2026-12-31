package com.lichsu.budget_tracker.ui.transactionform.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lichsu.budget_tracker.R
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType
import com.lichsu.budget_tracker.ui.categories.CategoryArtwork
import com.lichsu.budget_tracker.ui.categories.CategoryColors
import com.lichsu.budget_tracker.ui.categories.CategoryUi
import com.lichsu.budget_tracker.ui.categories.ShibaCategoryCardShape
import com.lichsu.budget_tracker.ui.categories.ShibaCategoryTabs
import com.lichsu.budget_tracker.ui.categories.shibaCategoryColors
import com.lichsu.budget_tracker.ui.components.dialogs.AppBottomSheet
import com.lichsu.budget_tracker.ui.components.inputs.SearchBar

/** Chỉ hiện ô tìm kiếm khi có nhiều hơn số này danh mục. */
private const val SEARCH_THRESHOLD = 8

/**
 * Bấm tab Chi / Thu trong sheet chỉ đổi danh sách đang xem. [onTypeChanged] và [onSelected] chỉ được gọi, theo đúng
 * thứ tự đó, khi người dùng chọn một danh mục; đóng sheet thì bên ngoài giữ nguyên loại và danh mục cũ.
 */
@Composable
fun CategoryPickerSheet(
    categoriesByType: Map<TransactionType, List<CategoryUi>>,
    type: TransactionType,
    selectedId: Long?,
    onTypeChanged: (TransactionType) -> Unit,
    onSelected: (Long) -> Unit,
    trigger: @Composable (open: () -> Unit) -> Unit,
) {
    var viewedType by rememberSaveable { mutableStateOf(type) }
    var query by rememberSaveable(viewedType) { mutableStateOf("") }
    val categories = categoriesByType[viewedType].orEmpty()
    val screenWidth = LocalConfiguration.current.screenWidthDp
    val columns = if (screenWidth >= 340 && LocalDensity.current.fontScale < 1.4f) 2 else 1
    val rows = remember(categories, query, columns) { categories.filterByName(query).chunked(columns) }
    val colors = shibaCategoryColors()
    val selectedCategory = categoriesByType[type].orEmpty().firstOrNull { it.id == selectedId }

    AppBottomSheet(
        title = stringResource(R.string.category_picker_title),
        trigger = { open ->
            trigger {
                viewedType = type
                query = ""
                open()
            }
        },
        lazyItemSpacing = 8.dp,
        openExpanded = true,
        titleAlignment = Alignment.CenterStart,
        containerColor = MaterialTheme.colorScheme.background,
        footer = { close ->
            OutlinedButton(
                onClick = close,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = ShibaCategoryCardShape,
                border = BorderStroke(1.dp, colors.accent),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = colors.card,
                    contentColor = colors.accent,
                ),
            ) {
                Text(stringResource(R.string.category_picker_close), fontWeight = FontWeight.Bold)
            }
        },
        lazyContent = { close, expand ->
            item(key = "category-type") {
                ShibaCategoryTabs(viewedType, onTypeChanged = { viewedType = it })
            }
            if (categories.size > SEARCH_THRESHOLD) {
                item(key = "category-search") {
                    SearchBar(query = query, onQueryChange = { query = it }, onFocused = expand)
                }
            }
            if (rows.isEmpty()) {
                item(key = "category-empty") { Text(stringResource(R.string.category_not_found)) }
            }
            items(rows, key = { it.first().id }, contentType = { "category-row" }) { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { category ->
                        CategoryTile(
                            category = category,
                            selected = category.id == selectedId,
                            onClick = {
                                close {
                                    if (category.type != type) onTypeChanged(category.type)
                                    onSelected(category.id)
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (row.size < columns) Spacer(Modifier.weight(1f))
                }
            }
            if (selectedCategory != null) {
                item(key = "category-selected-preview") { SelectedCategoryPreview(selectedCategory) }
            }
        },
    )
}

private fun List<CategoryUi>.filterByName(query: String): List<CategoryUi> =
    if (query.isBlank()) this
    else filter { it.name.contains(query.trim(), ignoreCase = true) }

@Composable
private fun CategoryTile(category: CategoryUi, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val colors = shibaCategoryColors()
    val tint = Color(CategoryColors.argbOrFallback(category.colorHex))
    Surface(
        modifier = modifier,
        shape = ShibaCategoryCardShape,
        color = if (selected) tint.copy(alpha = 0.16f).compositeOver(colors.card) else colors.card,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, if (selected) colors.accent else colors.outline),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CategoryArtwork(category.iconKey, category.type, category.isDefault, Modifier.size(32.dp))
            Text(
                category.name,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (selected) Icon(Icons.Default.Check, null, Modifier.size(16.dp), tint = colors.accent)
        }
    }
}

@Composable
private fun SelectedCategoryPreview(category: CategoryUi) {
    val colors = shibaCategoryColors()
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = ShibaCategoryCardShape,
        color = colors.tint,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CategoryArtwork(
                iconKey = category.iconKey,
                type = category.type,
                isDefault = category.isDefault,
                modifier = Modifier.size(40.dp),
            )
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.category_picker_selection),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.accent,
                    fontWeight = FontWeight.Bold,
                )
                Text(category.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }
    }
}
