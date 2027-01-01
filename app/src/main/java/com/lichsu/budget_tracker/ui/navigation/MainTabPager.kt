package com.lichsu.budget_tracker.ui.navigation

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed

@Composable
internal fun MainTabPager(
    state: PagerState,
    modifier: Modifier = Modifier,
    pageContent: @Composable (Int) -> Unit,
) {
    // Giữ sẵn mọi tab để chuyển tab xa không phải dựng lại màn hình giữa lúc đang trượt.
    // Lúc vừa vào màn (mở app, quay lại từ màn con) chỉ dựng tab đang xem; Navigation chuyển sang RESUMED
    // khi hiệu ứng vào màn đã xong, lúc đó mới dựng các tab còn lại.
    var keepAllTabs by remember { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) { lifecycle.withResumed { keepAllTabs = true } }

    HorizontalPager(
        state = state,
        modifier = modifier.fillMaxSize().clipToBounds(),
        beyondViewportPageCount = if (keepAllTabs) state.pageCount - 1 else 0,
        flingBehavior = PagerDefaults.flingBehavior(state, snapPositionalThreshold = 0.32f),
    ) { page ->
        Box(Modifier.fillMaxSize()) { pageContent(page) }
    }
}

internal suspend fun PagerState.animateToTab(page: Int) {
    scroll {
        val pageStride = layoutInfo.pageSize + layoutInfo.pageSpacing
        val distance = getOffsetDistanceInPages(page) * pageStride
        updateTargetPage(page)
        var scrolled = 0f
        animate(0f, distance, animationSpec = tween(durationMillis = 300)) { value, _ ->
            scrolled += scrollBy(value - scrolled)
        }
    }
}
