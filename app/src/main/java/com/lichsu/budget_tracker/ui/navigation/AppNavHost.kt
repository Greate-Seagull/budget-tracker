package com.lichsu.budget_tracker.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.core.EaseIn
import androidx.compose.animation.core.EaseOutSine
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.lichsu.budget_tracker.R
import com.lichsu.budget_tracker.data.repository.BudgetAlertLevel
import com.lichsu.budget_tracker.data.repository.BudgetAlertSettings
import com.lichsu.budget_tracker.data.settings.ThemeMode
import com.lichsu.budget_tracker.domain.BudgetChecker
import com.lichsu.budget_tracker.ui.budget.BudgetScreen
import com.lichsu.budget_tracker.ui.budget.toWarningMessage
import com.lichsu.budget_tracker.ui.categories.CategoriesScreen
import com.lichsu.budget_tracker.ui.home.Tv3HomeRoute
import com.lichsu.budget_tracker.ui.recurring.RecurringScreen
import com.lichsu.budget_tracker.ui.settings.SettingsScreen
import com.lichsu.budget_tracker.ui.stats.StatsScreen
import com.lichsu.budget_tracker.ui.transactionform.TransactionFormRoute
import com.lichsu.budget_tracker.ui.transactions.TransactionsRoute
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

private const val PARALLAX = 4

enum class Destination(@param:StringRes val title: Int) {
    TRANSACTIONS(R.string.transactions_screen_title),
    STATS(R.string.tv3_stats),
    BUDGET(R.string.tv3_budget),
    SETTINGS(R.string.tv1_settings),
}

@Composable
fun AppNavHost(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    budgetAlerts: BudgetAlertSettings,
    onToggleBudgetAlert: suspend (BudgetAlertLevel) -> Unit,
    openReminderForm: Flow<Unit>,
    // The pager replaces the old four-route graph. Its saved back stack has its own key.
    navController: NavHostController = key("main-tab-pager-navigation") { rememberNavController() },
) {
    val tabs = Destination.entries
    val pager = rememberPagerState(pageCount = { tabs.size })
    val entry by navController.currentBackStackEntryAsState()
    val onMainTabs = entry?.destination?.hasRoute(MainTabs::class) == true
    val mainTabsVisible by rememberUpdatedState(onMainTabs)
    val currentThemeMode by rememberUpdatedState(themeMode)
    val currentBudgetAlerts by rememberUpdatedState(budgetAlerts)
    val currentToggleBudgetAlert by rememberUpdatedState(onToggleBudgetAlert)
    val selectedTab = when {
        onMainTabs -> tabs[pager.settledPage]
        entry?.destination?.hasRoute(Recurring::class) == true -> Destination.SETTINGS
        else -> null
    }
    val colors = MaterialTheme.colorScheme
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val back: () -> Unit = { navController.popBackStack() }

    LaunchedEffect(pager, focusManager) {
        snapshotFlow { pager.settledPage }.drop(1).collect { focusManager.clearFocus() }
    }

    LaunchedEffect(navController, openReminderForm) {
        openReminderForm.collect {
            if (navController.currentDestination?.hasRoute(TransactionForm::class) != true) {
                navController.navigate(TransactionForm())
            }
        }
    }

    fun selectTab(tab: Destination) {
        val page = tab.ordinal
        val onTabs = navController.currentDestination?.hasRoute(MainTabs::class) == true
        when {
            !onTabs -> {
                pager.requestScrollToPage(page)
                navController.popBackStack<MainTabs>(inclusive = false)
            }
            pager.settledPage != page || pager.isScrollInProgress -> scope.launch {
                pager.animateToTab(page)
            }
        }
    }

    Scaffold(
        containerColor = colors.background,
        contentColor = colors.onBackground,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            selectedTab?.let { tab ->
                FloatingBottomBar(
                    destinations = tabs,
                    active = tab,
                    onSelect = ::selectTab,
                    tabPosition = {
                        if (onMainTabs) pager.currentPage + pager.currentPageOffsetFraction else tab.ordinal.toFloat()
                    },
                )
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = MainTabs,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding).clipToBounds(),
            enterTransition = { slideInHorizontally(tween(260, easing = EaseOutSine)) { it } },
            exitTransition = { slideOutHorizontally(tween(260, easing = EaseOutSine)) { -it / PARALLAX } },
            popEnterTransition = { slideInHorizontally(tween(240, easing = EaseIn)) { -it / PARALLAX } },
            popExitTransition = { slideOutHorizontally(tween(240, easing = EaseIn)) { it } },
        ) {
            composable<MainTabs> {
                BackHandler(enabled = mainTabsVisible && pager.settledPage != Destination.TRANSACTIONS.ordinal) {
                    selectTab(Destination.TRANSACTIONS)
                }
                MainTabPager(pager) { page ->
                    val active = mainTabsVisible && pager.settledPage == page
                    when (tabs[page]) {
                        Destination.TRANSACTIONS -> TransactionsRoute(
                            tabActive = active,
                            onAddTransaction = { navController.navigate(TransactionForm()) },
                            onModifyTransaction = { navController.navigate(TransactionForm(it)) },
                        )
                        Destination.STATS -> TabPage(R.string.tv3_stats) { StatsScreen() }
                        Destination.BUDGET -> BudgetScreen(currentBudgetAlerts, currentToggleBudgetAlert, tabActive = active)
                        Destination.SETTINGS -> TabPage(R.string.tv1_settings) {
                            SettingsScreen(
                                themeMode = currentThemeMode,
                                onOpenCategories = { navController.navigate(Categories) },
                                onOpenRecurring = { navController.navigate(Recurring) },
                                onMessage = { message -> scope.launch { snackbar.showSnackbar(message) } },
                                tabActive = active,
                            )
                        }
                    }
                }
            }
            composable<Home> {
                Tv3HomeRoute(
                    onOpenBudget = { selectTab(Destination.BUDGET) },
                    onAddTransaction = { navController.navigate(TransactionForm()) },
                    onEditTransaction = { navController.navigate(TransactionForm(it)) },
                )
            }
            composable<Recurring> { RecurringScreen(onBack = back) }
            composable<Categories> { CategoriesScreen(onBack = back) }
            composable<TransactionForm> { formEntry ->
                val form = formEntry.toRoute<TransactionForm>()
                TransactionFormRoute(
                    onNavigateBack = back,
                    onNotFound = { message ->
                        navController.popBackStack()
                        scope.launch { snackbar.showSnackbar(message) }
                    },
                    onDuplicate = form.id?.takeUnless { form.duplicate }?.let { id ->
                        { navController.navigate(TransactionForm(id = id, duplicate = true)) }
                    },
                    onSaved = { warnings ->
                        navController.popBackStack()
                        if (form.duplicate && navController.currentDestination?.hasRoute(TransactionForm::class) == true) {
                            navController.popBackStack()
                        }
                        val visibleWarnings = warnings.filter {
                            currentBudgetAlerts.allows(BudgetChecker.check(it.spent, it.limitAmount))
                        }
                        if (visibleWarnings.isNotEmpty()) {
                            val message = visibleWarnings.joinToString("\n") { it.toWarningMessage(context) }
                            scope.launch { snackbar.showSnackbar(message) }
                        }
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TabPage(@StringRes title: Int, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        CenterAlignedTopAppBar(
            title = { Text(stringResource(title), style = MaterialTheme.typography.bodyLarge) },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = colors.background,
                titleContentColor = colors.onBackground,
            ),
        )
        content()
    }
}
