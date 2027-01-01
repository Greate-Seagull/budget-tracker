package com.lichsu.budget_tracker

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Button
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.platform.app.InstrumentationRegistry
import com.lichsu.budget_tracker.data.local.dao.CategoryTotal
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType
import com.lichsu.budget_tracker.ui.navigation.Destination
import com.lichsu.budget_tracker.ui.navigation.FloatingBottomBar
import com.lichsu.budget_tracker.ui.navigation.MainTabPager
import com.lichsu.budget_tracker.ui.navigation.animateToTab
import com.lichsu.budget_tracker.ui.stats.CategoryPieChart
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class TabSwipeTest {
    @get:Rule val compose = createComposeRule()

    @Test fun switchesOnlyOnDeliberateHorizontalSwipes() {
        val tabs = listOf("Transactions", "Stats", "Budget", "Settings")
        compose.setContent {
            var clickedPage by remember { mutableIntStateOf(-1) }
            val pager = rememberPagerState { tabs.size }
            MainTabPager(pager, Modifier.testTag("tab-content")) { page ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Button(onClick = { clickedPage = page }) { Text(tabs[page]) }
                    if (clickedPage == page) Text("Button clicked", Modifier.align(Alignment.TopCenter))
                }
            }
        }
        val content = compose.onNodeWithTag("tab-content")
        content.performTouchInput { swipeUp() }
        content.performTouchInput { swipeRight() }
        content.performTouchInput { swipe(center, center - Offset(15f, 0f)) }
        compose.onNodeWithText("Transactions").assertIsDisplayed()

        tabs.drop(1).forEach { tab ->
            content.performTouchInput { swipeLeft() }
            compose.onNodeWithText(tab).assertIsDisplayed()
        }
        content.performTouchInput { swipeLeft() }
        compose.onNodeWithText("Settings").assertIsDisplayed()
        tabs.dropLast(1).asReversed().forEach { tab ->
            content.performTouchInput { swipeRight() }
            compose.onNodeWithText(tab).assertIsDisplayed()
        }
        content.performTouchInput { click(center) }
        compose.onNodeWithText("Button clicked").assertIsDisplayed()
    }

    @Test fun rightSwipeCanStartOnTheStatisticsChart() {
        val category = CategoryTotal(1L, "Example", null, 10_000L, null, TransactionType.EXPENSE, false)
        compose.setContent {
            val pager = rememberPagerState(initialPage = 1) { 2 }
            MainTabPager(pager, Modifier.testTag("chart-page")) { page ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (page == 0) {
                        Text("Transactions")
                    } else {
                        CategoryPieChart(listOf(category), listOf(Color.Blue), category.total)
                    }
                }
            }
        }
        compose.onNodeWithTag("chart-page").performTouchInput {
            swipe(Offset(width * 0.25f, centerY), Offset(width * 0.75f, centerY))
        }
        compose.onNodeWithText("Transactions").assertIsDisplayed()
    }

    @Test fun neighboringTabIsVisibleBeforeFingerLiftsInBothDirections() {
        lateinit var pager: PagerState
        compose.setContent {
            pager = rememberPagerState { 2 }
            MainTabPager(pager, Modifier.testTag("live-drag")) { page ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(if (page == 0) "Transactions" else "Stats")
                }
            }
        }
        val content = compose.onNodeWithTag("live-drag")
        content.performTouchInput {
            down(Offset(width * 0.84f, centerY))
            moveTo(Offset(width * 0.68f, centerY), delayMillis = 320)
            up()
        }
        compose.runOnIdle { assertEquals(0, pager.settledPage) }

        content.performTouchInput {
            down(Offset(width * 0.84f, centerY))
            moveTo(Offset(width * 0.16f, centerY), delayMillis = 140)
        }
        compose.onNodeWithText("Stats").assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, pager.settledPage) }
        content.performTouchInput { up() }
        compose.runOnIdle { assertEquals(1, pager.settledPage) }

        content.performTouchInput {
            down(Offset(width * 0.16f, centerY))
            moveTo(Offset(width * 0.84f, centerY), delayMillis = 140)
        }
        compose.onNodeWithText("Transactions").assertIsDisplayed()
        compose.runOnIdle { assertEquals(1, pager.settledPage) }
        content.performTouchInput { up() }
        compose.runOnIdle { assertEquals(0, pager.settledPage) }
    }

    @Test fun bottomIndicatorFollowsDragSnapBackAndTabClick() {
        val tabs = Destination.entries
        lateinit var pager: PagerState
        compose.setContent {
            pager = rememberPagerState { tabs.size }
            val scope = rememberCoroutineScope()
            Scaffold(bottomBar = {
                FloatingBottomBar(
                    destinations = tabs,
                    active = tabs[pager.settledPage],
                    onSelect = { scope.launch { pager.animateToTab(it.ordinal) } },
                    tabPosition = { pager.currentPage + pager.currentPageOffsetFraction },
                )
            }) { padding ->
                MainTabPager(pager, Modifier.padding(padding).testTag("pager-with-bottom-bar")) { page ->
                    Text("Page $page", Modifier.fillMaxSize())
                }
            }
        }
        val content = compose.onNodeWithTag("pager-with-bottom-bar")
        val indicator = compose.onNodeWithTag("bottom-tab-indicator")
        val initialBounds = indicator.fetchSemanticsNode().boundsInRoot

        fun assertIndicatorFollowsPager() {
            val position = compose.runOnIdle { pager.currentPage + pager.currentPageOffsetFraction }
            val expectedLeft = initialBounds.left + initialBounds.width * position
            assertEquals(expectedLeft, indicator.fetchSemanticsNode().boundsInRoot.left, 2f)
        }

        content.performTouchInput {
            down(Offset(width * 0.75f, centerY))
            moveTo(Offset(width * 0.53f, centerY), delayMillis = 320)
        }
        compose.runOnIdle { assertEquals(0, pager.settledPage) }
        assertTrue(indicator.fetchSemanticsNode().boundsInRoot.left > initialBounds.left + initialBounds.width * 0.1f)
        assertIndicatorFollowsPager()
        content.performTouchInput { up() }
        compose.runOnIdle { assertEquals(0, pager.settledPage) }
        assertIndicatorFollowsPager()

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.mainClock.autoAdvance = false
        try {
            compose.onNodeWithText(context.getString(Destination.SETTINGS.title)).performClick()
            compose.mainClock.advanceTimeBy(96)
            val position = compose.runOnIdle { pager.currentPage + pager.currentPageOffsetFraction }
            assertTrue("Expected an intermediate page position, got $position", position > 0f && position < 3f)
            assertIndicatorFollowsPager()
            compose.mainClock.advanceTimeBy(360)
            compose.runOnIdle { assertEquals(3, pager.settledPage) }
            assertIndicatorFollowsPager()
        } finally {
            compose.mainClock.autoAdvance = true
        }

        content.performTouchInput {
            down(Offset(width * 0.16f, centerY))
            moveTo(Offset(width * 0.84f, centerY), delayMillis = 140)
        }
        compose.runOnIdle { assertEquals(3, pager.settledPage) }
        assertTrue(indicator.fetchSemanticsNode().boundsInRoot.left < initialBounds.left + initialBounds.width * 2.5f)
        assertIndicatorFollowsPager()
        content.performTouchInput { up() }
        compose.runOnIdle { assertEquals(2, pager.settledPage) }
        assertIndicatorFollowsPager()
    }

    // Tab bị bỏ đi rồi dựng lại giữa lúc trượt làm khựng khung hình, nên đi xa rồi quay về vẫn chỉ dựng mỗi tab một lần.
    @Test fun everyTabIsBuiltOnlyOnceWhenJumpingBetweenFarTabs() {
        val builds = IntArray(Destination.entries.size)
        lateinit var pager: PagerState
        lateinit var scope: CoroutineScope
        compose.setContent {
            pager = rememberPagerState { builds.size }
            scope = rememberCoroutineScope()
            MainTabPager(pager) { page ->
                LaunchedEffect(Unit) { builds[page]++ }
                Text("Page $page", Modifier.fillMaxSize())
            }
        }
        listOf(builds.lastIndex, 0).forEach { target ->
            compose.runOnIdle { scope.launch { pager.animateToTab(target) } }
            compose.runOnIdle { assertEquals(target, pager.settledPage) }
        }
        compose.runOnIdle { assertEquals(builds.map { 1 }, builds.toList()) }
    }

    // Navigation giữ màn ở STARTED tới khi hiệu ứng quay lại chạy xong; dựng cả 4 tab trước lúc đó sẽ làm khựng hiệu ứng.
    @Test fun otherTabsAreBuiltOnlyAfterTheScreenTransitionEnds() {
        val screen = object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry(this)
        }
        val builds = IntArray(Destination.entries.size)
        compose.runOnUiThread { screen.lifecycle.currentState = Lifecycle.State.STARTED }
        compose.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides screen) {
                MainTabPager(rememberPagerState { builds.size }) { page ->
                    LaunchedEffect(Unit) { builds[page]++ }
                    Text("Page $page", Modifier.fillMaxSize())
                }
            }
        }
        compose.runOnIdle {
            assertEquals(listOf(1, 0, 0, 0), builds.toList())
            screen.lifecycle.currentState = Lifecycle.State.RESUMED
        }
        compose.runOnIdle { assertEquals(listOf(1, 1, 1, 1), builds.toList()) }
    }
}
