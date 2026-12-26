package com.lichsu.budget_tracker.ui.categories

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.lichsu.budget_tracker.R

internal data class CategoryIcon(
    val key: String,
    @param:StringRes val label: Int,
    @param:DrawableRes val artwork: Int,
)

/** Giữ nguyên iconKey đã lưu trong Room và thứ tự của lưới chọn. */
internal object CategoryIcons {
    const val FALLBACK_KEY = "other"

    val all = listOf(
        CategoryIcon("food", R.string.category_icon_food, R.drawable.shiba_category_food),
        CategoryIcon("transport", R.string.category_icon_transport, R.drawable.shiba_category_transport),
        CategoryIcon("shopping", R.string.category_icon_shopping, R.drawable.shiba_category_shopping),
        CategoryIcon("home", R.string.category_icon_home, R.drawable.shiba_category_home),
        CategoryIcon("entertainment", R.string.category_icon_entertainment, R.drawable.shiba_category_entertainment),
        CategoryIcon("education", R.string.category_icon_education, R.drawable.shiba_category_education),
        CategoryIcon("health", R.string.category_icon_health, R.drawable.shiba_category_health),
        CategoryIcon("salary", R.string.category_icon_salary, R.drawable.shiba_category_salary),
        CategoryIcon("bonus", R.string.category_icon_bonus, R.drawable.shiba_category_bonus),
        CategoryIcon("allowance", R.string.category_icon_allowance, R.drawable.shiba_category_allowance),
        CategoryIcon(FALLBACK_KEY, R.string.category_icon_other, R.drawable.shiba_category_neutral),
        CategoryIcon("coffee", R.string.category_icon_coffee, R.drawable.shiba_category_coffee),
        CategoryIcon("bills", R.string.category_icon_bills, R.drawable.shiba_category_bills),
        CategoryIcon("electricity", R.string.category_icon_electricity, R.drawable.shiba_category_electricity),
        CategoryIcon("phone", R.string.category_icon_phone, R.drawable.shiba_category_phone),
        CategoryIcon("travel", R.string.category_icon_travel, R.drawable.shiba_category_travel),
        CategoryIcon("sport", R.string.category_icon_sport, R.drawable.shiba_category_sport),
        CategoryIcon("beauty", R.string.category_icon_beauty, R.drawable.shiba_category_beauty),
        CategoryIcon("pets", R.string.category_icon_pets, R.drawable.shiba_category_pets),
        CategoryIcon("child", R.string.category_icon_child, R.drawable.shiba_category_child),
        CategoryIcon("gift", R.string.category_icon_gift, R.drawable.shiba_category_gift),
        CategoryIcon("savings", R.string.category_icon_savings, R.drawable.shiba_category_savings),
        CategoryIcon("bank", R.string.category_icon_bank, R.drawable.shiba_category_bank),
        CategoryIcon("work", R.string.category_icon_work, R.drawable.shiba_category_work),
    )

    private val byKey = all.associateBy(CategoryIcon::key)

    fun of(key: String): CategoryIcon = byKey[key] ?: byKey.getValue(FALLBACK_KEY)

}
