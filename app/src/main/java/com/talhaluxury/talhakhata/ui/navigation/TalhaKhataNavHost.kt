package com.talhaluxury.talhakhata.ui.navigation

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.talhaluxury.talhakhata.di.AppContainer
import com.talhaluxury.talhakhata.domain.model.TradeType
import com.talhaluxury.talhakhata.ui.cash.CashScreen
import com.talhaluxury.talhakhata.ui.cash.CashViewModel
import com.talhaluxury.talhakhata.ui.categories.CategoriesScreen
import com.talhaluxury.talhakhata.ui.categories.CategoriesViewModel
import com.talhaluxury.talhakhata.ui.dashboard.DashboardScreen
import com.talhaluxury.talhakhata.ui.dashboard.DashboardViewModel
import com.talhaluxury.talhakhata.ui.more.MoreScreen
import com.talhaluxury.talhakhata.ui.settings.SettingsScreen
import com.talhaluxury.talhakhata.ui.settings.SettingsViewModel
import com.talhaluxury.talhakhata.ui.trade.TradeFormScreen
import com.talhaluxury.talhakhata.ui.trade.TradeFormViewModel
import com.talhaluxury.talhakhata.ui.trade.TradeListScreen
import com.talhaluxury.talhakhata.ui.trade.TradeListViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TalhaKhataNavHost(container: AppContainer) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    // The route pattern is the concrete string because one destination is registered per type.
    val showBottomBar = TopDestination.entries.any { it.route == currentRoute }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    TopDestination.entries.forEach { destination ->
                        NavigationBarItem(
                            selected = currentRoute == destination.route,
                            onClick = {
                                navController.navigate(destination.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(destination.icon, contentDescription = null) },
                            label = { Text(destination.label, maxLines = 1) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        // Each screen draws its own top bar, so only the bottom inset is applied here.
        val bottom = Modifier.padding(bottom = padding.calculateBottomPadding())
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = bottom.consumeWindowInsets(
                PaddingValues(bottom = padding.calculateBottomPadding()),
            ),
        ) {
            composable(Routes.HOME) {
                DashboardScreen(
                    viewModel(factory = viewModelFactory {
                        initializer { DashboardViewModel(container.dashboard, container.settings) }
                    }),
                )
            }
            TradeType.entries.forEach { type ->
                composable(Routes.list(type)) {
                    TradeListScreen(
                        viewModel = viewModel(factory = viewModelFactory {
                            initializer { TradeListViewModel(container.trade(type)) }
                        }),
                        onAdd = { navController.navigate(Routes.form(type)) { launchSingleTop = true } },
                    )
                }
                composable(Routes.form(type)) {
                    TradeFormScreen(
                        viewModel = viewModel(factory = viewModelFactory {
                            initializer { TradeFormViewModel(container.trade(type), container.categories) }
                        }),
                        // Pop only if the form is still on top, so a double tap cannot pop two screens.
                        onDone = { navController.popBackStack(Routes.form(type), inclusive = true) },
                    )
                }
            }
            composable(Routes.MORE) {
                MoreScreen(
                    onCash = { navController.navigate(Routes.CASH) { launchSingleTop = true } },
                    onCategories = { navController.navigate(Routes.CATEGORIES) { launchSingleTop = true } },
                    onSettings = { navController.navigate(Routes.SETTINGS) { launchSingleTop = true } },
                )
            }
            composable(Routes.CASH) {
                CashScreen(
                    viewModel = viewModel(factory = viewModelFactory {
                        initializer { CashViewModel(container.cash, container.categories) }
                    }),
                    onBack = { navController.popBackStack(Routes.CASH, inclusive = true) },
                )
            }
            composable(Routes.CATEGORIES) {
                CategoriesScreen(
                    viewModel = viewModel(factory = viewModelFactory {
                        initializer { CategoriesViewModel(container.categories) }
                    }),
                    onBack = { navController.popBackStack(Routes.CATEGORIES, inclusive = true) },
                )
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    viewModel = viewModel(factory = viewModelFactory {
                        initializer { SettingsViewModel(container.settings) }
                    }),
                    onBack = { navController.popBackStack(Routes.SETTINGS, inclusive = true) },
                )
            }
        }
    }
}
