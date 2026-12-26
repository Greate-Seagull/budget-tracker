package com.lichsu.budget_tracker.ui.navigation

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds

@Composable
internal fun MainTabPager(
    state: PagerState,
    modifier: Modifier = Modifier,
    pageContent: @Composable (Int) -> Unit,
) {
    HorizontalPager(
        state = state,
        modifier = modifier.fillMaxSize().clipToBounds(),
        beyondViewportPageCount = 1,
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
