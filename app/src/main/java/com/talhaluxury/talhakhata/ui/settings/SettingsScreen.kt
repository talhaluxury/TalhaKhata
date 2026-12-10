package com.talhaluxury.talhakhata.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.talhaluxury.talhakhata.ui.components.ScreenScaffold
import com.talhaluxury.talhakhata.ui.components.TextEntryField
import com.talhaluxury.talhakhata.ui.theme.Spacing

@Composable
fun SettingsScreen(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings = state.settings

    ScreenScaffold(title = "Business settings", onBack = onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding()
                .verticalScroll(rememberScrollState()).padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            TextEntryField("Business name", settings.businessName, { v -> viewModel.edit { it.copy(businessName = v) } })
            TextEntryField("Owner name", settings.ownerName, { v -> viewModel.edit { it.copy(ownerName = v) } })
            TextEntryField("Phone", settings.phone, { v -> viewModel.edit { it.copy(phone = v) } })
            TextEntryField("Address", settings.address, { v -> viewModel.edit { it.copy(address = v) } }, singleLine = false)
            Text("Currency: Pakistani Rupee (PKR)")
            Button(onClick = viewModel::save, enabled = state.loaded, modifier = Modifier.fillMaxWidth()) {
                Text(if (state.saved) "Saved" else "Save")
            }
        }
    }
}
