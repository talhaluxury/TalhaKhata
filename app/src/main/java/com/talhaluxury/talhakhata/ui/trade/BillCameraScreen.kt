package com.talhaluxury.talhakhata.ui.trade

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.talhaluxury.talhakhata.ui.theme.EmeraldBright
import com.talhaluxury.talhakhata.ui.theme.Spacing
import java.io.File
import java.util.UUID

private val ScanBackdrop = Color(0xFF020A14)

/**
 * In-app camera (CameraX) for bills. Capture or pick from the gallery; the photo is then read
 * on the phone and sent to the review screen. Nothing is saved here.
 */
@Composable
fun BillCameraScreen(
    viewModel: BillCameraViewModel,
    onReview: () -> Unit,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var hasPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var permissionAsked by rememberSaveable { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted
        permissionAsked = true
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.scan(uri)
    }
    LaunchedEffect(Unit) {
        if (!hasPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
    }
    LaunchedEffect(state) {
        if (state == CameraScanState.ReadyToReview) {
            viewModel.reset()
            onReview()
        }
    }

    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var torchOn by rememberSaveable { mutableStateOf(false) }
    val reading = state == CameraScanState.Reading

    Box(Modifier.fillMaxSize().background(ScanBackdrop)) {
        if (hasPermission) {
            CameraPreview(
                onReady = { capture, bound -> imageCapture = capture; camera = bound },
                onError = { viewModel.fail("The camera could not be started. Choose a photo from the gallery instead.") },
            )
            ScanFrame(Modifier.fillMaxSize())
        } else {
            PermissionNeeded(
                askedBefore = permissionAsked,
                onAllow = { permissionLauncher.launch(Manifest.permission.CAMERA) },
            )
        }

        // Top bar
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = Spacing.sm, vertical = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Text("Scan bill", color = Color.White, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            if (hasPermission && camera?.cameraInfo?.hasFlashUnit() == true) {
                IconButton(onClick = {
                    torchOn = !torchOn
                    camera?.cameraControl?.enableTorch(torchOn)
                }) {
                    Icon(
                        if (torchOn) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                        contentDescription = if (torchOn) "Turn light off" else "Turn light on",
                        tint = Color.White,
                    )
                }
            }
        }

        // Bottom controls
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(bottom = Spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Text(
                "Lay the bill flat, fill the frame, keep it sharp. You will check every value next.",
                color = Color.White.copy(alpha = 0.85f),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = Spacing.lg),
            )
            Row(
                Modifier.fillMaxWidth().padding(horizontal = Spacing.lg),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    enabled = !reading,
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = Color.White)
                    Text("  Gallery", color = Color.White)
                }
                ShutterButton(
                    enabled = hasPermission && imageCapture != null && !reading,
                    onClick = { capture(context, imageCapture, viewModel::scan) { viewModel.fail("The photo could not be taken. Try again.") } },
                )
                // Keeps the shutter centred.
                Box(Modifier.size(width = 112.dp, height = 1.dp))
            }
        }

        if (reading) ReadingOverlay()
    }

    (state as? CameraScanState.Failed)?.let { failed ->
        AlertDialog(
            onDismissRequest = viewModel::reset,
            text = { Text(failed.message) },
            confirmButton = { TextButton(onClick = viewModel::reset) { Text("OK") } },
        )
    }
}

@Composable
private fun CameraPreview(onReady: (ImageCapture, Camera) -> Unit, onError: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER }
    }

    DisposableEffect(lifecycleOwner) {
        val future = ProcessCameraProvider.getInstance(context)
        val listener = Runnable {
            try {
                val provider = future.get()
                val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                val capture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                    .build()
                provider.unbindAll()
                val camera = provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, capture)
                onReady(capture, camera)
            } catch (e: Exception) {
                onError()
            }
        }
        future.addListener(listener, ContextCompat.getMainExecutor(context))
        onDispose {
            // Releases the camera when the screen is left.
            if (future.isDone) {
                try {
                    future.get().unbindAll()
                } catch (e: Exception) {
                    // Nothing to release.
                }
            }
        }
    }
    AndroidView({ previewView }, Modifier.fillMaxSize())
}

private fun capture(context: Context, imageCapture: ImageCapture?, onSaved: (Uri) -> Unit, onFailed: () -> Unit) {
    val capture = imageCapture ?: return
    val folder = File(context.cacheDir, "scans").apply { mkdirs() }
    val file = File(folder, "capture-${UUID.randomUUID()}.jpg")
    val options = ImageCapture.OutputFileOptions.Builder(file).build()
    capture.takePicture(
        options,
        ContextCompat.getMainExecutor(context),
        object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(output: ImageCapture.OutputFileResults) = onSaved(Uri.fromFile(file))
            override fun onError(exception: ImageCaptureException) = onFailed()
        },
    )
}

@Composable
private fun ScanFrame(modifier: Modifier) {
    Canvas(modifier) {
        val frameWidth = size.width * 0.86f
        val frameHeight = size.height * 0.62f
        val left = (size.width - frameWidth) / 2
        val top = size.height * 0.14f
        val arm = 44.dp.toPx()
        val stroke = Stroke(width = 4.dp.toPx())
        val color = EmeraldBright
        // Four corner brackets.
        fun corner(x: Float, y: Float, dx: Float, dy: Float) {
            drawLine(color, Offset(x, y), Offset(x + dx * arm, y), strokeWidth = stroke.width)
            drawLine(color, Offset(x, y), Offset(x, y + dy * arm), strokeWidth = stroke.width)
        }
        corner(left, top, 1f, 1f)
        corner(left + frameWidth, top, -1f, 1f)
        corner(left, top + frameHeight, 1f, -1f)
        corner(left + frameWidth, top + frameHeight, -1f, -1f)
        drawRoundRect(
            color.copy(alpha = 0.25f),
            topLeft = Offset(left, top),
            size = Size(frameWidth, frameHeight),
            cornerRadius = CornerRadius(12.dp.toPx()),
            style = Stroke(width = 1.dp.toPx()),
        )
    }
}

@Composable
private fun ShutterButton(enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(78.dp).border(4.dp, Color.White.copy(alpha = if (enabled) 1f else 0.4f), CircleShape).padding(7.dp),
        contentAlignment = Alignment.Center,
    ) {
        IconButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.fillMaxSize().background(Color.White.copy(alpha = if (enabled) 1f else 0.4f), CircleShape),
        ) { Text("") }
    }
}

@Composable
private fun ReadingOverlay() {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.72f)), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            CircularProgressIndicator(color = EmeraldBright)
            Text("Reading bill on your phone…", color = Color.White, style = MaterialTheme.typography.titleMedium)
            Text("Nothing is uploaded", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun PermissionNeeded(askedBefore: Boolean, onAllow: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(Spacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Camera access is needed to scan a bill", color = Color.White, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(
            if (askedBefore) {
                "If the permission prompt does not appear, allow Camera for this app in the phone's Settings. " +
                    "You can also choose a photo from the gallery."
            } else {
                "The photo stays on this phone."
            },
            color = Color.White.copy(alpha = 0.8f),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = Spacing.md),
        )
        Button(onClick = onAllow) { Text("Allow camera") }
    }
}
