package com.example.ui.capture

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ai.CoinSide
import com.example.imaging.CoinCropSpec
import com.example.imaging.DetectedCoinCircle
import kotlin.math.min

@Composable
fun LoupeCropDialog(
    side: CoinSide,
    rawBitmap: Bitmap,
    detectedCircle: DetectedCoinCircle,
    initialSpec: CoinCropSpec,
    onApply: (CoinCropSpec) -> Unit,
    onDismiss: () -> Unit
) {
    var centerXNorm by remember { mutableFloatStateOf(initialSpec.centerXNorm) }
    var centerYNorm by remember { mutableFloatStateOf(initialSpec.centerYNorm) }
    var radiusNorm by remember { mutableFloatStateOf(initialSpec.radiusNorm) }
    var applyContrastBoost by remember { mutableStateOf(initialSpec.applyContrastBoost) }

    val imageBitmap = remember(rawBitmap) { rawBitmap.asImageBitmap() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${side.label} Loupe Crop",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "Drag & adjust ring to isolate coin, date, or mint mark",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("loupe_close_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close cropper")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Interactive Loupe Viewport
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF141310)),
                    contentAlignment = Alignment.Center
                ) {
                    val aspect = rawBitmap.width.toFloat() / rawBitmap.height.coerceAtLeast(1).toFloat()
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(aspect.coerceIn(0.6f, 1.8f))
                            .pointerInput(Unit) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    if (size.width > 0 && size.height > 0) {
                                        centerXNorm = (centerXNorm + pan.x / size.width).coerceIn(0.12f, 0.88f)
                                        centerYNorm = (centerYNorm + pan.y / size.height).coerceIn(0.12f, 0.88f)
                                        if (zoom != 1f) {
                                            radiusNorm = (radiusNorm / zoom).coerceIn(0.10f, 0.49f)
                                        }
                                    }
                                }
                            }
                    ) {
                        Image(
                            bitmap = imageBitmap,
                            contentDescription = "Coin photo for cropping",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )

                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val minDim = min(size.width, size.height)
                            val cx = centerXNorm * size.width
                            val cy = centerYNorm * size.height
                            val rad = radiusNorm * minDim

                            // Crop square & inscribed coin circle
                            drawRect(
                                color = Color(0xFFE8C45E).copy(alpha = 0.65f),
                                topLeft = Offset(cx - rad, cy - rad),
                                size = androidx.compose.ui.geometry.Size(rad * 2f, rad * 2f),
                                style = Stroke(width = 2.dp.toPx())
                            )
                            drawCircle(
                                color = Color(0xFFE8C45E),
                                radius = rad,
                                center = Offset(cx, cy),
                                style = Stroke(width = 2.5.dp.toPx())
                            )
                            // Center dot
                            drawCircle(
                                color = Color(0xFFE8C45E),
                                radius = 4.dp.toPx(),
                                center = Offset(cx, cy)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Quick Preset & Auto-detect buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            centerXNorm = detectedCircle.centerXNorm
                            centerYNorm = detectedCircle.centerYNorm
                            radiusNorm = (detectedCircle.radiusNorm * 1.12f).coerceIn(0.14f, 0.49f)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("loupe_auto_detect_button")
                    ) {
                        Icon(
                            Icons.Default.CenterFocusStrong,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Auto Rim")
                    }

                    FilterChip(
                        selected = radiusNorm <= 0.24f,
                        onClick = {
                            radiusNorm = if (radiusNorm <= 0.24f) 0.44f else 0.18f
                        },
                        label = { Text(if (radiusNorm <= 0.24f) "Detail Zoom" else "Macro Zoom") },
                        modifier = Modifier.testTag("loupe_macro_chip")
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Loupe Radius / Zoom Slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Crop Size",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.width(80.dp)
                    )
                    Slider(
                        value = radiusNorm,
                        onValueChange = { radiusNorm = it },
                        valueRange = 0.10f..0.49f,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Contrast Boost Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.AutoFixHigh,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Mint Mark Contrast Boost",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Sharpens date digits & die doubling lines",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = applyContrastBoost,
                        onCheckedChange = { applyContrastBoost = it },
                        modifier = Modifier.testTag("loupe_contrast_switch")
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = {
                        onApply(
                            CoinCropSpec(
                                centerXNorm = centerXNorm,
                                centerYNorm = centerYNorm,
                                radiusNorm = radiusNorm,
                                applyContrastBoost = applyContrastBoost
                            )
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("loupe_apply_button")
                ) {
                    Icon(Icons.Default.Check, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Apply Framing & Contrast")
                }
            }
        }
    }
}
