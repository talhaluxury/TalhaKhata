package com.talhaluxury.talhakhata.ui.more

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.talhaluxury.talhakhata.ui.components.ScreenScaffold

@Composable
fun MoreScreen(onCash: () -> Unit, onCategories: () -> Unit, onSettings: () -> Unit) {
    ScreenScaffold(title = "More") { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            MoreItem("Cash book", "Money in and out, opening balance, owner money", onCash)
            HorizontalDivider()
            MoreItem("Categories", "Add or remove your own categories", onCategories)
            HorizontalDivider()
            MoreItem("Business settings", "Name, owner and contact details", onSettings)
        }
    }
}

@Composable
private fun MoreItem(title: String, subtitle: String, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        modifier = Modifier.clickable(onClick = onClick),
    )
}
