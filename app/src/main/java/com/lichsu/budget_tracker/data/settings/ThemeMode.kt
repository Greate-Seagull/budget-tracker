package com.lichsu.budget_tracker.data.settings

/** F10: ba lựa chọn giao diện. Tên hằng được ghi vào tệp cài đặt nên không đổi tên. */
enum class ThemeMode {
    SYSTEM, LIGHT, DARK;

    /** [systemDark]: điện thoại đang bật giao diện tối hay không, chỉ có ý nghĩa với [SYSTEM]. */
    fun isDark(systemDark: Boolean): Boolean = when (this) {
        SYSTEM -> systemDark
        LIGHT -> false
        DARK -> true
    }

    companion object {
        /** Chưa chọn lần nào (null) hoặc giá trị lạ thì theo hệ thống, không làm app crash như valueOf(). */
        fun fromStored(value: String?): ThemeMode = entries.firstOrNull { it.name == value } ?: SYSTEM
    }
}
