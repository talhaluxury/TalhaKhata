package com.talhaluxury.talhakhata.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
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
    KHATA(com.talhaluxury.talhakhata.khata.ui.KhataRoutes.HOME, "Khata", Icons.Rounded.AccountBalance),
    REPORTS(Routes.REPORTS, "Reports", Icons.Rounded.BarChart),
    SETTINGS(Routes.SETTINGS, "Settings", Icons.Rounded.Settings),
}
