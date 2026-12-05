package com.meraki.financas.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.meraki.financas.ui.analytics.AnalyticsScreen
import com.meraki.financas.ui.components.MerakiBackground
import com.meraki.financas.ui.dashboard.DashboardScreen
import com.meraki.financas.ui.onboarding.OnboardingScreen
import com.meraki.financas.ui.pending.PendingScreen
import com.meraki.financas.ui.settings.ManageCategoriesScreen
import com.meraki.financas.ui.settings.SettingsScreen
import com.meraki.financas.ui.transactions.TransactionsScreen
import com.meraki.financas.ui.theme.MerakiAcidLime
import org.koin.androidx.compose.koinViewModel

@Composable
fun MerakiNavHost(
    isLocked: Boolean = false,
    navigateToPendingTrigger: Int = 0,
    openAddTransactionTrigger: Int = 0,
    onPendingNavigationConsumed: () -> Unit = {},
    onAddTransactionTriggerConsumed: () -> Unit = {},
    navController: NavHostController = rememberNavController(),
    rootViewModel: RootViewModel = koinViewModel()
) {
    val rootState by rootViewModel.uiState.collectAsStateWithLifecycle()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    LaunchedEffect(
        navigateToPendingTrigger,
        isLocked,
        rootState.isLoading,
        rootState.onboardingCompleted
    ) {
        if (navigateToPendingTrigger > 0 && !isLocked && !rootState.isLoading && rootState.onboardingCompleted) {
            navigateToTopLevelTab(navController, MerakiTopLevelTab.PENDING)
            onPendingNavigationConsumed()
        }
    }

    LaunchedEffect(
        openAddTransactionTrigger,
        isLocked,
        rootState.isLoading,
        rootState.onboardingCompleted
    ) {
        if (openAddTransactionTrigger > 0 && !isLocked && !rootState.isLoading && rootState.onboardingCompleted) {
            navigateToTopLevelTab(navController, MerakiTopLevelTab.HOME)
        }
    }

    if (rootState.isLoading) {
        MerakiBackground {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MerakiAcidLime)
            }
        }
        return
    }

    val startDestination: Any = if (rootState.onboardingCompleted) {
        DashboardRoute
    } else {
        OnboardingRoute
    }

    val showBottomBar = currentDestination?.hierarchy?.any { dest ->
        MerakiTopLevelTab.entries.any { tab -> dest.hasRoute(tab.routeClass) }
    } == true

    MerakiBackground {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (showBottomBar) {
                    MerakiBottomBar(
                        currentDestination = currentDestination,
                        pendingCount = rootState.pendingCount,
                        onTabSelected = { tab ->
                            navigateToTopLevelTab(navController, tab)
                        }
                    )
                }
            }
        ) { innerPadding ->
            val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            val screenPadding = PaddingValues(
                top = statusBarTop + 16.dp,
                bottom = innerPadding.calculateBottomPadding() + 16.dp,
                start = 20.dp,
                end = 20.dp
            )

            NavHost(
                navController = navController,
                startDestination = startDestination
            ) {
                composable<OnboardingRoute> {
                    OnboardingScreen(
                        onOnboardingFinished = {
                            navController.navigate(DashboardRoute) {
                                popUpTo<OnboardingRoute> { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    )
                }
                composable<DashboardRoute> {
                    DashboardScreen(
                        contentPadding = screenPadding,
                        openAddTransactionTrigger = if (isLocked) 0 else openAddTransactionTrigger,
                        onOpenAddTransactionConsumed = onAddTransactionTriggerConsumed,
                        onOpenPending = {
                            navigateToTopLevelTab(navController, MerakiTopLevelTab.PENDING)
                        },
                        onOpenAllTransactions = {
                            navController.navigate(TransactionsRoute) {
                                launchSingleTop = true
                            }
                        }
                    )
                }
                composable<PendingRoute> {
                    PendingScreen(contentPadding = screenPadding)
                }
                composable<AnalyticsRoute> {
                    AnalyticsScreen(contentPadding = screenPadding)
                }
                composable<SettingsRoute> {
                    SettingsScreen(
                        contentPadding = screenPadding,
                        onOpenManageCategories = {
                            navController.navigate(ManageCategoriesRoute) {
                                launchSingleTop = true
                            }
                        }
                    )
                }
                composable<ManageCategoriesRoute> {
                    ManageCategoriesScreen(
                        onBack = { navController.popBackStack() }
                    )
                }
                composable<TransactionsRoute> {
                    TransactionsScreen(
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }
    }
}

private fun navigateToTopLevelTab(
    navController: NavHostController,
    tab: MerakiTopLevelTab
) {
    navController.navigate(tab.route) {
        popUpTo(navController.graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}
