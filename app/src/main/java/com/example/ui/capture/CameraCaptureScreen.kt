package com.example.ui.capture

import android.content.Context
import android.util.Log
import android.view.MotionEvent
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ai.CoinSide
import java.io.File
import java.util.concurrent.TimeUnit

private const val TAG = "CameraCaptureScreen"

@Composable
fun CameraCaptureScreen(
    activeSide: CoinSide,
    onSideChange: (CoinSide) -> Unit,
    onPhotoCaptured: (File) -> Unit,
    onOpenGallery: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var torchEnabled by remember { mutableStateOf(false) }
    var zoomRatio by remember { mutableFloatStateOf(1f) }
    var maxZoom by remember { mutableFloatStateOf(4f) }
    var isCapturing by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    var camera by remember { mutableStateOf<Camera?>(null) }
    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
            .build()
    }

    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    DisposableEffect(lifecycleOwner) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val executor = ContextCompat.getMainExecutor(context)
        var provider: ProcessCameraProvider? = null

        cameraProviderFuture.addListener({
            try {
                provider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                provider?.unbindAll()
                val boundCamera = provider?.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    imageCapture
                )
                camera = boundCamera
                val zoomState = boundCamera?.cameraInfo?.zoomState?.value
                if (zoomState != null) {
                    maxZoom = zoomState.maxZoomRatio.coerceIn(1.5f, 8f)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to bind CameraX use cases", e)
                cameraError = "Camera preview unavailable on this device. Use Gallery to pick a coin photo."
            }
        }, executor)

        onDispose {
            runCatching { provider?.unbindAll() }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (cameraError == null) {
            AndroidView(
                factory = {
                    previewView.apply {
                        setOnTouchListener { view, event ->
                            if (event.action == MotionEvent.ACTION_UP) {
                                val factory = meteringPointFactory
                                val point = factory.createPoint(event.x, event.y)
                                val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF)
                                    .setAutoCancelDuration(3, TimeUnit.SECONDS)
                                    .build()
                                camera?.cameraControl?.startFocusAndMetering(action)
                                view.performClick()
                            }
                            true
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = cameraError.orEmpty(),
                    color = Color.White,
                    style = MaterialTheme.typography.bodyLarge
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(onClick = onOpenGallery) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Pick from Gallery")
                }
            }
        }

        // Circular Loupe Alignment Guide Overlay
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        ) {
            val circleRadius = size.minDimension * 0.34f
            val center = Offset(size.width / 2f, size.height * 0.46f)

            drawRect(Color.Black.copy(alpha = 0.52f))
            drawCircle(
                color = Color.Transparent,
                radius = circleRadius,
                center = center,
                blendMode = BlendMode.Clear
            )

            // Outer brass guide ring
            drawCircle(
                color = Color(0xFFE8C45E),
                radius = circleRadius,
                center = center,
                style = Stroke(width = 3.dp.toPx())
            )
            // Inner date/mint-mark inspection ring
            drawCircle(
                color = Color.White.copy(alpha = 0.45f),
                radius = circleRadius * 0.72f,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )
            // Subtle crosshairs
            val tick = 14.dp.toPx()
            drawLine(
                color = Color(0xFFE8C45E),
                start = Offset(center.x - circleRadius - tick, center.y),
                end = Offset(center.x - circleRadius + tick, center.y),
                strokeWidth = 2.dp.toPx()
            )
            drawLine(
                color = Color(0xFFE8C45E),
                start = Offset(center.x + circleRadius - tick, center.y),
                end = Offset(center.x + circleRadius + tick, center.y),
                strokeWidth = 2.dp.toPx()
            )
            drawLine(
                color = Color(0xFFE8C45E),
                start = Offset(center.x, center.y - circleRadius - tick),
                end = Offset(center.x, center.y - circleRadius + tick),
                strokeWidth = 2.dp.toPx()
            )
            drawLine(
                color = Color(0xFFE8C45E),
                start = Offset(center.x, center.y + circleRadius - tick),
                end = Offset(center.x, center.y + circleRadius + tick),
                strokeWidth = 2.dp.toPx()
            )
        }

        // Top Bar (Back, Side Toggle, Flash)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .testTag("camera_close_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Close camera",
                    tint = Color.White
                )
            }

            // Obverse / Reverse quick toggle pill
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color.Black.copy(alpha = 0.65f)
            ) {
                Row(modifier = Modifier.padding(4.dp)) {
                    CoinSide.entries.forEach { side ->
                        val selected = side == activeSide
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
                                )
                                .clickable { onSideChange(side) }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = if (side == CoinSide.OBVERSE) "Obverse" else "Reverse",
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            IconButton(
                onClick = {
                    val next = !torchEnabled
                    torchEnabled = next
                    camera?.cameraControl?.enableTorch(next)
                },
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        if (torchEnabled) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.55f)
                    )
                    .testTag("camera_torch_button")
            ) {
                Icon(
                    imageVector = if (torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                    contentDescription = if (torchEnabled) "Turn off light" else "Turn on light",
                    tint = Color.White
                )
            }
        }

        // Tip + Bottom Controls
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.65f),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    text = "Fill the gold ring • Tap coin to focus • Auto-crop & contrast applied",
                    color = Color.White,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Zoom Slider
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.ZoomIn,
                    contentDescription = "Zoom",
                    tint = Color(0xFFE8C45E),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Slider(
                    value = zoomRatio,
                    onValueChange = { value ->
                        zoomRatio = value
                        camera?.cameraControl?.setZoomRatio(value)
                    },
                    valueRange = 1f..maxZoom,
                    colors = SliderDefaults.colors(
                        thumbColor = Color(0xFFE8C45E),
                        activeTrackColor = Color(0xFFE8C45E)
                    ),
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = String.format("%.1fx", zoomRatio),
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Shutter Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onOpenGallery,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .testTag("camera_gallery_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.PhotoLibrary,
                        contentDescription = "Pick from gallery",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }

                // Large Shutter Button
                Box(
                    modifier = Modifier
                        .size(78.dp)
                        .clip(CircleShape)
                        .border(4.dp, Color(0xFFE8C45E), CircleShape)
                        .padding(6.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable(enabled = !isCapturing && cameraError == null) {
                            isCapturing = true
                            captureCoinPhoto(
                                context = context,
                                imageCapture = imageCapture,
                                side = activeSide,
                                onCaptured = { file ->
                                    isCapturing = false
                                    onPhotoCaptured(file)
                                },
                                onError = { msg ->
                                    isCapturing = false
                                    cameraError = msg
                                }
                            )
                        }
                        .testTag("camera_shutter_button"),
                    contentAlignment = Alignment.Center
                ) {
                    if (isCapturing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(30.dp),
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = "Capture coin photo",
                            tint = Color(0xFF1D1B16),
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                // Balance spacing
                Spacer(modifier = Modifier.size(56.dp))
            }
        }
    }
}

private fun captureCoinPhoto(
    context: Context,
    imageCapture: ImageCapture,
    side: CoinSide,
    onCaptured: (File) -> Unit,
    onError: (String) -> Unit
) {
    val dir = File(context.cacheDir, "coin_captures").apply { mkdirs() }
    val outFile = File(dir, "${side.name.lowercase()}_${System.currentTimeMillis()}.jpg")
    val outputOptions = ImageCapture.OutputFileOptions.Builder(outFile).build()

    imageCapture.takePicture(
        outputOptions,
        ContextCompat.getMainExecutor(context),
        object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                onCaptured(outFile)
            }

            override fun onError(exception: ImageCaptureException) {
                Log.e(TAG, "Photo capture failed", exception)
                onError("Capture failed: ${exception.message ?: "Unknown camera error"}")
            }
        }
    )
}
