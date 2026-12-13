package com.talhaluxury.talhakhata.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.talhaluxury.talhakhata.khata.ui.KhataViewModel
import com.talhaluxury.talhakhata.khata.ui.khataGraph
import com.talhaluxury.talhakhata.ui.cash.CashScreen
import com.talhaluxury.talhakhata.ui.cash.CashViewModel
import com.talhaluxury.talhakhata.ui.categories.CategoriesScreen
import com.talhaluxury.talhakhata.ui.categories.CategoriesViewModel
import com.talhaluxury.talhakhata.ui.dashboard.DashboardScreen
import com.talhaluxury.talhakhata.ui.dashboard.DashboardViewModel
import com.talhaluxury.talhakhata.ui.details.DetailsScreen
import com.talhaluxury.talhakhata.ui.details.DetailsViewModel
import com.talhaluxury.talhakhata.ui.history.HistoryScreen
import com.talhaluxury.talhakhata.ui.history.HistoryViewModel
import com.talhaluxury.talhakhata.ui.reports.ReportsScreen
import com.talhaluxury.talhakhata.ui.reports.ReportsViewModel
import com.talhaluxury.talhakhata.ui.trade.BillCameraScreen
import com.talhaluxury.talhakhata.ui.trade.BillScanViewModel
import com.talhaluxury.talhakhata.ui.trade.BillScanButtons
import com.talhaluxury.talhakhata.ui.trade.ScanReviewScreen
import com.talhaluxury.talhakhata.ui.trade.ScanReviewViewModel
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

    fun openTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    fun open(route: String) {
        navController.navigate(route) { launchSingleTop = true }
    }
    fun close(route: String) {
        navController.popBackStack(route, inclusive = true)
    }
    /** The simple sales, market bills and expenses lists open on top of the current screen. */
    fun openList(type: TradeType) {
        open(Routes.list(type))
    }
    val khataViewModel: KhataViewModel = viewModel(factory = viewModelFactory {
        initializer { KhataViewModel(container.khata, container.exports, container.images) }
    })

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    TopDestination.entries.forEach { destination ->
                        NavigationBarItem(
                            selected = currentRoute == destination.route,
                            onClick = { openTab(destination.route) },
                            icon = { Icon(destination.icon, contentDescription = null) },
                            label = { Text(destination.label, maxLines = 1) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        // Each screen draws its own top bar, so only the bottom inset is applied here.
        val bottom = PaddingValues(bottom = padding.calculateBottomPadding())
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = Modifier.padding(bottom).consumeWindowInsets(bottom),
            enterTransition = { fadeIn(tween(260)) + slideInVertically(tween(260)) { it / 30 } },
            exitTransition = { fadeOut(tween(160)) },
            popEnterTransition = { fadeIn(tween(260)) },
            popExitTransition = { fadeOut(tween(160)) },
        ) {
            composable(Routes.HOME) {
                DashboardScreen(
                    viewModel = viewModel(factory = viewModelFactory {
                        initializer {
                            DashboardViewModel(
                                container.dashboard, container.settings, container.sales,
                                container.marketBills, container.expenses, container.cash,
                            )
                        }
                    }),
                    onOpen = { openList(it) },
                    onAdd = { open(Routes.form(it)) },
                    onCash = { open(Routes.CASH) },
                    onReports = { openTab(Routes.REPORTS) },
                    onHistory = { open(Routes.HISTORY) },
                    onDetails = { type, id -> open(Routes.details(type, id)) },
                    onBackup = { openTab(Routes.SETTINGS) },
                )
            }
            TradeType.entries.forEach { type ->
                composable(Routes.list(type)) {
                    val listViewModel: TradeListViewModel = viewModel(factory = viewModelFactory {
                        initializer { TradeListViewModel(container.trade(type)) }
                    })
                    val onAdd = { open(Routes.form(type)) }
                    val onDetails = { id: String -> open(Routes.details(type, id)) }
                    val onEdit = { id: String -> open(Routes.edit(type, id)) }
                    if (type == TradeType.MARKET_BILL) {
                        TradeListScreen(
                            listViewModel, onAdd, onDetails, onEdit,
                            onBack = { close(Routes.list(type)) },
                            header = { BillScanButtons(onScan = { open(Routes.SCAN_CAMERA) }, onManual = onAdd) },
                        )
                    } else {
                        TradeListScreen(
                            viewModel = listViewModel,
                            onAdd = onAdd,
                            onDetails = onDetails,
                            onEdit = onEdit,
                            onBack = { close(Routes.list(type)) },
                        )
                    }
                }
                composable(Routes.form(type)) {
                    TradeFormScreen(
                        viewModel = viewModel(factory = viewModelFactory {
                            initializer {
                                TradeFormViewModel(
                                    repository = container.trade(type),
                                    categories = container.categories,
                                    images = container.images,
                                )
                            }
                        }),
                        images = container.images,
                        // Pops only this route, so a double tap cannot pop two screens.
                        onDone = { close(Routes.form(type)) },
                    )
                }
                composable(Routes.editPattern(type)) { entry ->
                    val id = entry.arguments?.getString("id").orEmpty()
                    TradeFormScreen(
                        viewModel = viewModel(factory = viewModelFactory {
                            initializer {
                                TradeFormViewModel(container.trade(type), container.categories, container.images, id)
                            }
                        }),
                        images = container.images,
                        onDone = { close(Routes.editPattern(type)) },
                    )
                }
                composable(Routes.detailsPattern(type)) { entry ->
                    val id = entry.arguments?.getString("id").orEmpty()
                    DetailsScreen(
                        viewModel = viewModel(factory = viewModelFactory {
                            initializer { DetailsViewModel(container.trade(type), container.cash, id) }
                        }),
                        images = container.images,
                        onEdit = { open(Routes.edit(type, id)) },
                        onBack = { close(Routes.detailsPattern(type)) },
                    )
                }
            }
            composable(Routes.SCAN_CAMERA) {
                BillCameraScreen(
                    viewModel = viewModel(factory = viewModelFactory {
                        initializer { BillScanViewModel(container.billScanner, container.images, container.scanHandoff) }
                    }),
                    onReview = { open(Routes.SCAN_REVIEW) },
                    onBack = { close(Routes.SCAN_CAMERA) },
                )
            }
            composable(Routes.SCAN_REVIEW) {
                ScanReviewScreen(
                    viewModel = viewModel(factory = viewModelFactory {
                        initializer {
                            ScanReviewViewModel(
                                repository = container.marketBills,
                                categories = container.categories,
                                images = container.images,
                                scan = container.scanHandoff.take(),
                            )
                        }
                    }),
                    images = container.images,
                    // Saved: leave the camera too, so Back does not return to a finished scan.
                    onDone = { close(Routes.SCAN_CAMERA) },
                    onBack = { close(Routes.SCAN_REVIEW) },
                )
            }
            composable(Routes.REPORTS) {
                ReportsScreen(
                    viewModel = viewModel(factory = viewModelFactory {
                        initializer {
                            ReportsViewModel(
                                container.sales, container.marketBills, container.expenses,
                                container.cash, container.fileWriter,
                            )
                        }
                    }),
                    onDetails = { type, id -> open(Routes.details(type, id)) },
                )
            }
            composable(Routes.HISTORY) {
                HistoryScreen(
                    viewModel = viewModel(factory = viewModelFactory {
                        initializer {
                            HistoryViewModel(container.sales, container.marketBills, container.expenses, container.cash)
                        }
                    }),
                    cashViewModel = viewModel(factory = viewModelFactory {
                        initializer { CashViewModel(container.cash, container.categories) }
                    }),
                    onDetails = { type, id -> open(Routes.details(type, id)) },
                    onBack = { close(Routes.HISTORY) },
                )
            }
            khataGraph(khataViewModel, go = { open(it) }, back = { navController.popBackStack() })
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    viewModel = viewModel(factory = viewModelFactory {
                        initializer { SettingsViewModel(container.settings, container.theme, container.backup) }
                    }),
                    onExpenses = { open(Routes.list(TradeType.EXPENSE)) },
                    onCash = { open(Routes.CASH) },
                    onCategories = { open(Routes.CATEGORIES) },
                    onHistory = { open(Routes.HISTORY) },
                )
            }
            composable(Routes.CASH) {
                CashScreen(
                    viewModel = viewModel(factory = viewModelFactory {
                        initializer { CashViewModel(container.cash, container.categories) }
                    }),
                    onBack = { close(Routes.CASH) },
                )
            }
            composable(Routes.CATEGORIES) {
                CategoriesScreen(
                    viewModel = viewModel(factory = viewModelFactory {
                        initializer { CategoriesViewModel(container.categories) }
                    }),
                    onBack = { close(Routes.CATEGORIES) },
                )
            }
        }
    }
}
