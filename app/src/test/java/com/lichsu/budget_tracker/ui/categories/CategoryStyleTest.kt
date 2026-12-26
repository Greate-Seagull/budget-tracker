package com.lichsu.budget_tracker.ui.categories

import com.lichsu.budget_tracker.R
import com.lichsu.budget_tracker.data.local.DEFAULT_CATEGORY_NAME
import com.lichsu.budget_tracker.data.local.SEEDED_CATEGORY_ICONS
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryStyleTest {

    @Test fun parsesHexColorInAnyCaseAndWithSpaces() {
        assertEquals(0xFF008B8BL, CategoryColors.parse("#008B8B"))
        assertEquals(0xFFA95691L, CategoryColors.parse("#a95691"))
        assertEquals(0xFF67718AL, CategoryColors.parse("  #67718A "))
    }

    @Test fun rejectsMalformedHexColor() {
        listOf("", "#", "#12345", "#1234567", "#GGGGGG", "#+12345", "#-12345", "đỏ").forEach {
            assertNull("\"$it\" phải bị từ chối", CategoryColors.parse(it))
        }
    }

    @Test fun brokenColorFallsBackToGrey() {
        assertEquals(CategoryColors.parse(CategoryColors.FALLBACK), CategoryColors.argbOrFallback("#XYZ"))
    }

    @Test fun paletteIsValidAndHasNoDuplicates() {
        CategoryColors.palette.forEach { assertNotNull(it, CategoryColors.parse(it)) }
        assertEquals(CategoryColors.palette.size, CategoryColors.palette.map { it.uppercase() }.toSet().size)
    }

    @Test fun everySeededCategoryHasAnIcon() {
        val keys = CategoryIcons.all.map { it.key }.toSet()
        SEEDED_CATEGORY_ICONS.forEach { (_, name, key) ->
            assertTrue("thiếu biểu tượng cho $name ($key)", key in keys)
        }
        assertEquals(CategoryIcons.all.size, keys.size)
    }

    @Test fun unknownIconKeyUsesFallback() {
        assertSame(CategoryIcons.of(CategoryIcons.FALLBACK_KEY), CategoryIcons.of("khong-co"))
        assertEquals(
            R.drawable.shiba_category_neutral,
            shibaCategoryRes("khong-co", TransactionType.EXPENSE, isDefault = false),
        )
    }

    @Test fun allTwelveDefaultCategoriesHaveDistinctShibaDrawables() {
        val stickers = SEEDED_CATEGORY_ICONS.map { (type, name, key) ->
            shibaCategoryRes(key, TransactionType.valueOf(type), isDefault = name == DEFAULT_CATEGORY_NAME)
        }
        assertEquals(12, stickers.toSet().size)
        assertEquals(
            R.drawable.shiba_category_expense_other,
            shibaCategoryRes("other", TransactionType.EXPENSE, isDefault = true),
        )
        assertEquals(
            R.drawable.shiba_category_income_other,
            shibaCategoryRes("other", TransactionType.INCOME, isDefault = true),
        )
    }

    @Test fun customCategoriesKeepTheirIconChoiceAndCanUseTheNeutralShiba() {
        assertEquals(
            R.drawable.shiba_category_neutral,
            shibaCategoryRes("other", TransactionType.INCOME, isDefault = false),
        )
        assertEquals(
            R.drawable.shiba_category_coffee,
            shibaCategoryRes("coffee", TransactionType.EXPENSE, isDefault = false),
        )
    }

    @Test fun everyIconInTheExpensePickerHasItsOwnShiba() {
        val stickers = CategoryIcons.all.map { shibaCategoryRes(it.key, TransactionType.EXPENSE, isDefault = false) }
        assertEquals(24, stickers.size)
        assertEquals(stickers.size, stickers.toSet().size)
    }
}
