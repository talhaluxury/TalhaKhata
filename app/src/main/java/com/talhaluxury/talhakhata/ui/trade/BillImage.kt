package com.talhaluxury.talhakhata.ui.trade

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.talhaluxury.talhakhata.data.images.ImageStore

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
