package com.talhaluxury.talhakhata.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.ui.graphics.vector.ImageVector
import com.talhaluxury.talhakhata.domain.model.TradeType

object Routes {
    const val HOME = "home"
    const val REPORTS = "reports"
    const val CASH = "cash"
    const val CATEGORIES = "categories"
    const val SETTINGS = "settings"

    fun list(type: TradeType) = "list/${type.name}"
    fun form(type: TradeType) = "form/${type.name}"
    const val HISTORY = "history"
    const val SCAN_CAMERA = "scan/camera"
    const val SCAN_REVIEW = "scan/review"

    /** Route patterns; "{id}" is filled in by [details] and [edit]. */
    fun detailsPattern(type: TradeType) = "details/${type.name}/{id}"
    fun editPattern(type: TradeType) = "edit/${type.name}/{id}"
    fun details(type: TradeType, id: String) = "details/${type.name}/$id"
    fun edit(type: TradeType, id: String) = "edit/${type.name}/$id"
}

/** Bottom bar entries. */
enum class TopDestination(val route: String, val label: String, val icon: ImageVector) {
    HOME(Routes.HOME, "Home", Icons.Rounded.Home),
    SALES(Routes.list(TradeType.SALE), "Sales", Icons.Rounded.ShoppingBag),
    BILLS(Routes.list(TradeType.MARKET_BILL), "Bills", Icons.AutoMirrored.Rounded.ReceiptLong),
    REPORTS(Routes.REPORTS, "Reports", Icons.Rounded.BarChart),
    SETTINGS(Routes.SETTINGS, "Settings", Icons.Rounded.Settings),
}
