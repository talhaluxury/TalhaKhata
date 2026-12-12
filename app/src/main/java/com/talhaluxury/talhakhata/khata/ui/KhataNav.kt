package com.talhaluxury.talhakhata.khata.ui

import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable

private fun NavBackStackEntry.id(): String = arguments?.getString("id").orEmpty()

/** "-" in a route means that no supplier / customer was chosen. */
private fun NavBackStackEntry.party(): String? = arguments?.getString("party")?.takeIf { it != "-" }

/** All Khata screens. [go] opens a route on top of the current screen, [back] closes the current screen. */
fun NavGraphBuilder.khataGraph(vm: KhataViewModel, go: (String) -> Unit, back: () -> Unit) {
    composable(KhataRoutes.HOME) { KhataHomeScreen(vm, go) }

    composable(KhataRoutes.SUPPLIERS) { PartyListScreen(vm, true, go, back) }
    composable(KhataRoutes.CUSTOMERS) { PartyListScreen(vm, false, go, back) }
    composable(KhataRoutes.SUPPLIER) { PartyLedgerScreen(vm, true, it.id(), go, back) }
    composable(KhataRoutes.CUSTOMER) { PartyLedgerScreen(vm, false, it.id(), go, back) }

    composable(KhataRoutes.PURCHASES) { PurchaseListScreen(vm, go, back) }
    composable(KhataRoutes.PURCHASE_NEW) { PurchaseFormScreen(vm, null, it.party(), back) }
    composable(KhataRoutes.PURCHASE_EDIT) { PurchaseFormScreen(vm, it.id(), null, back) }
    composable(KhataRoutes.PURCHASE) { PurchaseDetailsScreen(vm, it.id(), go, back) }

    composable(KhataRoutes.SALES) { SaleListScreen(vm, go, back) }
    composable(KhataRoutes.SALE_NEW) { SaleFormScreen(vm, null, it.party(), back) }
    composable(KhataRoutes.SALE_EDIT) { SaleFormScreen(vm, it.id(), null, back) }
    composable(KhataRoutes.SALE) { SaleDetailsScreen(vm, it.id(), go, back) }

    composable(KhataRoutes.SUPPLIER_PAYMENTS) { PaymentListScreen(vm, true, go, back) }
    composable(KhataRoutes.SPAY_NEW) { PaymentFormScreen(vm, true, null, it.party(), back) }
    composable(KhataRoutes.SPAY_EDIT) { PaymentFormScreen(vm, true, it.id(), null, back) }
    composable(KhataRoutes.CUSTOMER_PAYMENTS) { PaymentListScreen(vm, false, go, back) }
    composable(KhataRoutes.CPAY_NEW) { PaymentFormScreen(vm, false, null, it.party(), back) }
    composable(KhataRoutes.CPAY_EDIT) { PaymentFormScreen(vm, false, it.id(), null, back) }

    composable(KhataRoutes.STOCK) { StockScreen(vm, back) }
    composable(KhataRoutes.CASHBOOK) { CashBookScreen(vm, back) }
    composable(KhataRoutes.REPORTS) { KhataReportsScreen(vm, back) }
    composable(KhataRoutes.SEARCH) { KhataSearchScreen(vm, go, back) }
}
