package com.lichsu.budget_tracker.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed

/**
 * false khi màn còn đang trượt vào, true từ lúc hiệu ứng chạy xong. Dùng để hoãn phần dựng nặng, tránh khựng giữa lúc trượt.
 * Navigation giữ màn ở STARTED trong lúc chuyển cảnh, xong mới đưa lên RESUMED. Giá trị chỉ bật một chiều: mở hộp chọn tệp
 * cũng đưa màn về STARTED, nhưng lúc đó không được bỏ nội dung đang hiện.
 */
@Composable
internal fun rememberScreenEntered(): Boolean {
    var entered by remember { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) { lifecycle.withResumed { entered = true } }
    return entered
}
