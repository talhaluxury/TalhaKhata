package com.talhaluxury.talhakhata.ui.settings

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.talhaluxury.talhakhata.data.prefs.ThemeMode
import com.talhaluxury.talhakhata.ui.components.CenteredContent
import com.talhaluxury.talhakhata.ui.components.ChoiceChips
import com.talhaluxury.talhakhata.ui.components.ConfirmDialog
import com.talhaluxury.talhakhata.ui.components.IconBadge
import com.talhaluxury.talhakhata.ui.components.ScreenScaffold
import com.talhaluxury.talhakhata.ui.components.SectionTitle
import com.talhaluxury.talhakhata.ui.components.SoftCard
import com.talhaluxury.talhakhata.ui.components.TextEntryField
import com.talhaluxury.talhakhata.ui.theme.Spacing
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onExpenses: () -> Unit,
    onCash: () -> Unit,
    onCategories: () -> Unit,
    onHistory: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val settings = state.settings
    var confirmRestore by rememberSaveable { mutableStateOf(false) }
    var confirmUndo by rememberSaveable { mutableStateOf(false) }

    val backup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) viewModel.backup(uri)
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.restore(uri)
    }
    val context = LocalContext.current
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            val kept = try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
                true
            } catch (e: SecurityException) {
                false
            }
            if (kept) viewModel.chooseBackupFolder(uri) else viewModel.showMessage("This folder cannot be used. Please choose another one.")
        }
    }

    ScreenScaffold(title = "Settings") { padding ->
        CenteredContent(Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState())) {
            Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionTitle("Business")
                SoftCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        TextEntryField("Business name", settings.businessName, { v -> viewModel.edit { it.copy(businessName = v) } })
                        TextEntryField("Owner name", settings.ownerName, { v -> viewModel.edit { it.copy(ownerName = v) } })
                        TextEntryField("Phone", settings.phone, { v -> viewModel.edit { it.copy(phone = v) } })
                        TextEntryField("Address", settings.address, { v -> viewModel.edit { it.copy(address = v) } }, singleLine = false)
                        Button(onClick = viewModel::save, enabled = state.loaded, modifier = Modifier.fillMaxWidth()) {
                            Text(if (state.saved) "Saved" else "Save")
                        }
                    }
                }

                SoftCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Rounded.Payments, MaterialTheme.colorScheme.primary)
                        Text("  Currency", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                        Text("PKR (Rs)", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                SectionTitle("Theme")
                ChoiceChips(ThemeMode.entries, themeMode, { it.title }, viewModel::setTheme)

                SectionTitle("Manage")
                SoftCard(Modifier.fillMaxWidth()) {
                    Column {
                        SettingRow(Icons.Rounded.Payments, "All transactions", "Search, edit and delete", onHistory)
                        SettingRow(Icons.Rounded.Bolt, "Expenses", "Add and review business expenses", onExpenses)
                        SettingRow(Icons.Rounded.AccountBalanceWallet, "Cash book", "Opening balance, money in and out", onCash)
                        SettingRow(Icons.Rounded.Category, "Categories", "Add or remove your own categories", onCategories)
                    }
                }

                SectionTitle("Backup and restore")
                SoftCard(Modifier.fillMaxWidth()) {
                    Column {
                        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                        SettingRow(Icons.Rounded.FileDownload, "Back up data", "Save all records and bill photos to a file") {
                            if (!state.busy) backup.launch("talha-khata-${LocalDate.now()}.zip")
                        }
                        SettingRow(Icons.Rounded.UploadFile, "Restore backup", "Replace all records from a file") {
                            if (!state.busy) confirmRestore = true
                        }
                        SettingRow(Icons.Rounded.Share, "Share backup", "Send a backup to WhatsApp, Google Drive or email") {
                            if (!state.busy) {
                                viewModel.share { file ->
                                    val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
                                    val send = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/zip"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(send, "Send backup"))
                                }
                            }
                        }
                        SettingRow(
                            Icons.Rounded.Folder,
                            if (state.backupFolder == null) "Automatic daily backup" else "Backup folder: " + state.backupFolder,
                            if (state.backupFolder == null) "Choose a folder; a backup is saved there every day" else "Tap to choose a different folder",
                        ) {
                            if (!state.busy) pickFolder.launch(null)
                        }
                        if (state.backupFolder != null) {
                            SettingRow(Icons.Rounded.FileDownload, "Back up to the folder now", "Save a fresh backup in your folder") {
                                if (!state.busy) viewModel.backupToFolderNow()
                            }
                            SettingRow(Icons.Rounded.Refresh, "Turn off automatic backup", "Stop the daily backup to the folder") {
                                if (!state.busy) viewModel.stopFolderBackup()
                            }
                        }
                        if (state.canUndoRestore) {
                            SettingRow(Icons.Rounded.Refresh, "Undo last restore", "Put back the data from before the last restore") {
                                if (!state.busy) confirmUndo = true
                            }
                        }
                    }
                }
                Text(
                    if (state.lastBackupAt == 0L) {
                        "No backup has been saved yet."
                    } else {
                        "Last backup: " + Instant.ofEpochMilli(state.lastBackupAt).atZone(ZoneId.systemDefault()).toLocalDate()
                    },
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    "The backup file is not password protected. Keep it somewhere safe.\n" +
                        "Talha Khata works fully offline.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (confirmRestore) {
        ConfirmDialog(
            title = "Restore a backup?",
            message = "All records now in the app will be replaced by the records in the file. " +
                "The file is checked first, and a safety copy of your current data is kept inside the app " +
                "so that you can undo. A backup file saved outside the phone is still the safest copy.",
            confirmLabel = "Choose file",
            onConfirm = {
                confirmRestore = false
                restore.launch(arrayOf("*/*"))
            },
            onDismiss = { confirmRestore = false },
        )
    }

    if (confirmUndo) {
        ConfirmDialog(
            title = "Undo the last restore?",
            message = "The records now in the app will be replaced by the data that was here just before the last restore.",
            confirmLabel = "Undo restore",
            onConfirm = {
                confirmUndo = false
                viewModel.undoRestore()
            },
            onDismiss = { confirmUndo = false },
        )
    }

    state.message?.let { message ->
        AlertDialog(
            onDismissRequest = viewModel::clearMessage,
            text = { Text(message) },
            confirmButton = { TextButton(onClick = viewModel::clearMessage) { Text("OK") } },
        )
    }
}

@Composable
private fun SettingRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Surface(onClick = onClick, color = Color.Transparent) {
        Row(
            Modifier.fillMaxWidth().padding(Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            IconBadge(icon, MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
        }
    }
}
