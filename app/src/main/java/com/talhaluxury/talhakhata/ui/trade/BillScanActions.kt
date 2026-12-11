package com.talhaluxury.talhakhata.ui.trade

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.talhaluxury.talhakhata.core.DateTimeFormats
import com.talhaluxury.talhakhata.core.Money
import com.talhaluxury.talhakhata.ui.theme.Spacing
import java.io.File

internal fun photoFile(context: Context) = File(File(context.cacheDir, "scans").apply { mkdirs() }, "bill.jpg")

internal fun photoUri(context: Context): Uri =
    FileProvider.getUriForFile(context, "${context.packageName}.files", photoFile(context))

/** "Scan bill" and "Add manually" buttons, plus the dialogs of the scan flow. */
@Composable
fun BillScanActions(viewModel: BillScanViewModel, onOpenForm: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var choosing by rememberSaveable { mutableStateOf(false) }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        if (taken) viewModel.scan(photoUri(context))
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.scan(uri)
    }
    fun takePhoto() {
        try {
            photoFile(context).delete()
            camera.launch(photoUri(context))
        } catch (e: ActivityNotFoundException) {
            viewModel.fail("No camera app found. Choose a photo from the gallery instead.")
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Button(onClick = { choosing = true }, modifier = Modifier.weight(1f)) {
            Icon(Icons.Rounded.PhotoCamera, contentDescription = null)
            Text("  Scan bill")
        }
        OutlinedButton(onClick = onOpenForm, modifier = Modifier.weight(1f)) { Text("Add manually") }
    }

    if (choosing) {
        AlertDialog(
            onDismissRequest = { choosing = false },
            title = { Text("Scan a printed bill") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text("Works with printed English text. Check every value before saving.")
                    Button(
                        onClick = {
                            choosing = false
                            takePhoto()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.PhotoCamera, contentDescription = null)
                        Text("  Take photo")
                    }
                    OutlinedButton(
                        onClick = {
                            choosing = false
                            gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null)
                        Text("  Choose from gallery")
                    }
                }
            },
            confirmButton = { TextButton(onClick = { choosing = false }) { Text("Cancel") } },
        )
    }

    when (val current = state) {
        ScanState.Idle -> Unit
        ScanState.Reading -> AlertDialog(
            onDismissRequest = { },
            title = { Text("Reading bill…") },
            text = {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                }
            },
            confirmButton = { },
        )
        is ScanState.Done -> {
            val bill = current.bill
            AlertDialog(
                onDismissRequest = viewModel::reset,
                title = { Text(if (bill.totalPaisa != null) "Bill detected" else "Total not found") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        Text("Total: ${bill.totalPaisa?.let { Money.format(it) } ?: "enter it yourself"}")
                        if (bill.supplierName.isNotBlank()) Text("Supplier: ${bill.supplierName}")
                        if (bill.billNumber.isNotBlank()) Text("Bill number: ${bill.billNumber}")
                        bill.date?.let { Text("Date: ${DateTimeFormats.date(it)}") }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        viewModel.accept(bill)
                        onOpenForm()
                    }) { Text("Continue") }
                },
                dismissButton = {
                    TextButton(onClick = {
                        viewModel.reset()
                        choosing = true
                    }) { Text("Retake") }
                },
            )
        }
        is ScanState.Failed -> AlertDialog(
            onDismissRequest = viewModel::reset,
            text = { Text(current.message) },
            confirmButton = { TextButton(onClick = viewModel::reset) { Text("OK") } },
        )
    }
}
