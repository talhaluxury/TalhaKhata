package com.talhaluxury.talhakhata.ui.categories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.talhaluxury.talhakhata.domain.model.CategoryType
import com.talhaluxury.talhakhata.ui.components.ChoiceChips
import com.talhaluxury.talhakhata.ui.components.ScreenScaffold
import com.talhaluxury.talhakhata.ui.components.TextEntryField
import com.talhaluxury.talhakhata.ui.theme.Spacing

@Composable
fun CategoriesScreen(viewModel: CategoriesViewModel, onBack: () -> Unit) {
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    var type by rememberSaveable { mutableStateOf(CategoryType.SALE) }
    var name by rememberSaveable { mutableStateOf("") }

    ScreenScaffold(title = "Categories", onBack = onBack) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding).imePadding().padding(horizontal = Spacing.md)) {
            item {
                ChoiceChips(CategoryType.entries, type, { it.title }, { type = it })
            }
            item {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextEntryField("New category", name, { name = it }, Modifier.weight(1f))
                    Button(onClick = { viewModel.add(type, name) { name = "" } }) { Text("Add") }
                }
            }
            error?.let { message ->
                item { Text(message, color = MaterialTheme.colorScheme.error) }
            }
            items(categories.filter { it.type == type }, key = { it.id }) { category ->
                ListItem(
                    headlineContent = { Text(category.name) },
                    trailingContent = {
                        if (!category.isDefault) {
                            IconButton(onClick = { viewModel.archive(category.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Remove ${category.name}")
                            }
                        }
                    },
                )
            }
        }
    }
}
