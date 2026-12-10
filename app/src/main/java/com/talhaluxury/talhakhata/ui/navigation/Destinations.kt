package com.talhaluxury.talhakhata.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.ui.graphics.vector.ImageVector
import com.talhaluxury.talhakhata.domain.model.TradeType

object Routes {
    const val HOME = "home"
    const val MORE = "more"
    const val CASH = "cash"
    const val CATEGORIES = "categories"
    const val SETTINGS = "settings"

    fun list(type: TradeType) = "list/${type.name}"
    fun form(type: TradeType) = "form/${type.name}"
}

/** Bottom bar entries. */
enum class TopDestination(val route: String, val label: String, val icon: ImageVector) {
    HOME(Routes.HOME, "Home", Icons.Filled.Home),
    SALES(Routes.list(TradeType.SALE), "Sales", Icons.Filled.Star),
    BILLS(Routes.list(TradeType.MARKET_BILL), "Bills", Icons.Filled.ShoppingCart),
    EXPENSES(Routes.list(TradeType.EXPENSE), "Expenses", Icons.AutoMirrored.Filled.List),
    MORE(Routes.MORE, "More", Icons.Filled.Menu),
}
