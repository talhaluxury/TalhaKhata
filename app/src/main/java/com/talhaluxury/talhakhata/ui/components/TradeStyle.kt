package com.talhaluxury.talhakhata.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.talhaluxury.talhakhata.domain.model.TradeType
import com.talhaluxury.talhakhata.ui.theme.LocalAccents

val TradeType.icon: ImageVector
    get() = when (this) {
        TradeType.SALE -> Icons.Rounded.ShoppingBag
        TradeType.MARKET_BILL -> Icons.Rounded.ShoppingCart
        TradeType.EXPENSE -> Icons.Rounded.Bolt
    }

@Composable
fun TradeType.tint(): Color = when (this) {
    TradeType.SALE -> LocalAccents.current.sales
    TradeType.MARKET_BILL -> LocalAccents.current.purchases
    TradeType.EXPENSE -> LocalAccents.current.expenses
}
