package com.talhaluxury.talhakhata.ui.trade

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.talhaluxury.talhakhata.ui.theme.Spacing

/** "Scan bill" opens the in-app camera; "Add manually" opens the ordinary form. */
@Composable
fun BillScanButtons(onScan: () -> Unit, onManual: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Button(onClick = onScan, modifier = Modifier.weight(1f)) {
            Icon(Icons.Rounded.PhotoCamera, contentDescription = null)
            Text("  Scan bill")
        }
        OutlinedButton(onClick = onManual, modifier = Modifier.weight(1f)) { Text("Add manually") }
    }
}
