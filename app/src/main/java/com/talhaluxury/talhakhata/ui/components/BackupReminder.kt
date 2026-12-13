package com.talhaluxury.talhakhata.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.talhaluxury.talhakhata.data.backup.BackupPrefs
import com.talhaluxury.talhakhata.ui.theme.Spacing

/** A red notice that shows only when the data has not been backed up for a week. Tapping it opens Settings. */
@Composable
fun BackupReminder(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val message = remember {
        val now = System.currentTimeMillis()
        val last = BackupPrefs(context).lastBackupAt
        if (last == 0L) {
            val installed = try {
                context.packageManager.getPackageInfo(context.packageName, 0).firstInstallTime
            } catch (e: Exception) {
                now
            }
            if (now - installed >= DAY) "No backup has been saved yet. Tap here to protect your data." else null
        } else {
            val days = (now - last) / DAY
            if (days >= 7) "Your last backup was $days days ago. Tap here to back up now." else null
        }
    }
    if (message != null) {
        SoftCard(modifier.fillMaxWidth(), onClick = onClick, color = MaterialTheme.colorScheme.errorContainer) {
            Row(
                Modifier.padding(Spacing.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(Icons.Rounded.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                Text(message, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
            }
        }
    }
}

private const val DAY = 86_400_000L
