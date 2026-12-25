package com.lichsu.budget_tracker.data.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeModeTest {

    @Test fun systemModeFollowsTheDevice() {
        assertTrue(ThemeMode.SYSTEM.isDark(systemDark = true))
        assertFalse(ThemeMode.SYSTEM.isDark(systemDark = false))
    }

    @Test fun lightAndDarkIgnoreTheDevice() {
        listOf(true, false).forEach { systemDark ->
            assertFalse(ThemeMode.LIGHT.isDark(systemDark))
            assertTrue(ThemeMode.DARK.isDark(systemDark))
        }
    }

    // Tên hằng được ghi vào tệp cài đặt: đổi tên là người dùng cũ mất lựa chọn, nên test ghi thẳng chuỗi.
    @Test fun readsTheNamesWrittenByEarlierVersions() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStored("SYSTEM"))
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromStored("LIGHT"))
        assertEquals(ThemeMode.DARK, ThemeMode.fromStored("DARK"))
    }

    @Test fun missingOrUnknownValueMeansSystem() {
        listOf(null, "", "dark", "BLUE").forEach {
            assertEquals("giá trị $it", ThemeMode.SYSTEM, ThemeMode.fromStored(it))
        }
    }
}
