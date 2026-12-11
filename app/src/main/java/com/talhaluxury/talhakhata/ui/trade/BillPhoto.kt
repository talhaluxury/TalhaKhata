package com.talhaluxury.talhakhata.ui.trade

import android.content.ActivityNotFoundException
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import com.talhaluxury.talhakhata.data.images.ImageStore
import com.talhaluxury.talhakhata.ui.theme.Spacing
import java.io.File

internal fun photoFile(context: Context) = File(File(context.cacheDir, "scans").apply { mkdirs() }, "bill.jpg")

internal fun photoUri(context: Context): Uri =
    FileProvider.getUriForFile(context, "${context.packageName}.files", photoFile(context))

/** The saved bill photo; tap to see it large. */
@Composable
fun BillImage(images: ImageStore, name: String) {
    var large by rememberSaveable { mutableStateOf(false) }
    val bitmap by produceState<Bitmap?>(null, name, large) {
        value = images.load(name, if (large) 2000 else 800)
    }
    val image = bitmap
    if (image == null) {
        Text("Bill photo is not available", color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    Image(
        image.asImageBitmap(),
        contentDescription = "Bill photo, tap to enlarge",
        modifier = Modifier.fillMaxWidth().height(220.dp).clickable { large = true },
        contentScale = ContentScale.Fit,
    )
    if (large) {
        Dialog(onDismissRequest = { large = false }) {
            Image(
                image.asImageBitmap(),
                contentDescription = "Bill photo",
                modifier = Modifier.fillMaxSize().clickable { large = false },
                contentScale = ContentScale.Fit,
            )
        }
    }
}

/** Attach, replace or remove the photo on the bill form. */
@Composable
fun BillPhotoField(
    images: ImageStore,
    name: String,
    onPhoto: (Uri) -> Unit,
    onRemove: () -> Unit,
) {
    val context = LocalContext.current
    var cameraMissing by rememberSaveable { mutableStateOf(false) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        if (taken) onPhoto(photoUri(context))
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onPhoto(uri)
    }

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text("Bill photo (optional)", style = MaterialTheme.typography.titleSmall)
        if (name.isNotEmpty()) BillImage(images, name)
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            OutlinedButton(
                onClick = {
                    try {
                        photoFile(context).delete()
                        camera.launch(photoUri(context))
                    } catch (e: ActivityNotFoundException) {
                        cameraMissing = true
                    }
                },
                modifier = Modifier.weight(1f),
            ) { Text("Camera") }
            OutlinedButton(
                onClick = {
                    gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier.weight(1f),
            ) { Text("Gallery") }
            if (name.isNotEmpty()) TextButton(onClick = onRemove) { Text("Remove") }
        }
        if (cameraMissing) Text("No camera app found.", color = MaterialTheme.colorScheme.error)
    }
}
