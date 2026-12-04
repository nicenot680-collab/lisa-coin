package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.CoinSide
import com.example.ui.CoinCaptureSlot
import com.example.ui.GroundedLookupState
import com.example.ui.InspectionUiState
import com.example.ui.components.CoinInspectionResultContent

@Composable
fun ScannerScreen(
    obverseSlot: CoinCaptureSlot,
    reverseSlot: CoinCaptureSlot,
    inspectionState: InspectionUiState,
    groundedState: GroundedLookupState,
    onOpenCamera: (CoinSide) -> Unit,
    onOpenGallery: (CoinSide) -> Unit,
    onOpenLoupeCrop: (CoinSide) -> Unit,
    onClearSide: (CoinSide) -> Unit,
    onInspectCoin: () -> Unit,
    onCheckLiveMarket: (String, String, String, String, List<String>) -> Unit,
    onSaveToVault: (String) -> Unit,
    onStartNewScan: () -> Unit,
    modifier: Modifier = Modifier
) {
    var notesText by remember(inspectionState) { mutableStateOf("") }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(152.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_coin_hero),
                            contentDescription = "Numismatic loupe and U.S. coins banner",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Black.copy(alpha = 0.25f),
                                            Color.Black.copy(alpha = 0.82f)
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(16.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.hero_title),
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.hero_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CoinSideCaptureCard(
                        side = CoinSide.OBVERSE,
                        slot = obverseSlot,
                        onOpenCamera = { onOpenCamera(CoinSide.OBVERSE) },
                        onOpenGallery = { onOpenGallery(CoinSide.OBVERSE) },
                        onOpenCrop = { onOpenLoupeCrop(CoinSide.OBVERSE) },
                        onClear = { onClearSide(CoinSide.OBVERSE) },
                        modifier = Modifier.weight(1f)
                    )
                    CoinSideCaptureCard(
                        side = CoinSide.REVERSE,
                        slot = reverseSlot,
                        onOpenCamera = { onOpenCamera(CoinSide.REVERSE) },
                        onOpenGallery = { onOpenGallery(CoinSide.REVERSE) },
                        onOpenCrop = { onOpenLoupeCrop(CoinSide.REVERSE) },
                        onClear = { onClearSide(CoinSide.REVERSE) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                val hasAnyImage = obverseSlot.processedBitmap != null || reverseSlot.processedBitmap != null
                val isPreprocessing = obverseSlot.isPreprocessing || reverseSlot.isPreprocessing
                val isAnalyzing = inspectionState is InspectionUiState.Loading

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onInspectCoin,
                        enabled = hasAnyImage && !isPreprocessing && !isAnalyzing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("analyze_coin_button"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        if (isAnalyzing || isPreprocessing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = if (isPreprocessing) {
                                    stringResource(R.string.preprocessing_coin)
                                } else {
                                    stringResource(R.string.analyzing_coin)
                                },
                                style = MaterialTheme.typography.titleSmall
                            )
                        } else {
                            Icon(Icons.Default.Search, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (obverseSlot.processedBitmap != null && reverseSlot.processedBitmap != null) {
                                    "Inspect Both Sides with AI"
                                } else {
                                    stringResource(R.string.analyze_coin)
                                },
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }

                    if (hasAnyImage) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (obverseSlot.processedBitmap != null && reverseSlot.processedBitmap != null) {
                                    "Both sides ready • Auto-cropped & contrast boosted"
                                } else {
                                    "Tip: Add both sides for best mint-mark & error accuracy"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = onStartNewScan,
                                modifier = Modifier.testTag("clear_scan_button")
                            ) {
                                Text("Reset")
                            }
                        }
                    }
                }
            }

            if (inspectionState is InspectionUiState.Error) {
                item {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        ),
                        modifier = Modifier.testTag("inspection_error_card")
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Inspection Interrupted",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = inspectionState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = onInspectCoin,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError
                                ),
                                modifier = Modifier.testTag("retry_inspection_button")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.retry_scan))
                            }
                        }
                    }
                }
            }

            if (inspectionState is InspectionUiState.Success) {
                val res = inspectionState.result
                item {
                    CoinInspectionResultContent(
                        denomination = res.denomination,
                        seriesName = res.seriesName,
                        year = res.year,
                        mintMark = res.mintMark,
                        strikeType = res.strikeType,
                        isSilverOrPreciousMetal = res.isSilverOrPreciousMetal,
                        silverOrMetalNote = res.silverOrMetalNote,
                        hasPotentialError = res.hasPotentialError,
                        aboveFaceValue = res.aboveFaceValue,
                        estimatedValueRange = res.estimatedValueRange,
                        confidenceScore = res.confidenceScore,
                        detectedAnomalies = res.detectedAnomalies,
                        damageVsMintErrorAnalysis = res.damageVsMintErrorAnalysis,
                        loupeChecklist = res.loupeChecklist,
                        summary = res.summary,
                        matchedSpec = inspectionState.matchedSpec,
                        groundedState = groundedState,
                        onCheckLiveMarket = {
                            onCheckLiveMarket(
                                res.denomination,
                                res.seriesName,
                                res.year,
                                res.mintMark,
                                res.detectedAnomalies.map { it.name }
                            )
                        },
                        modelUsedLabel = res.modelUsed
                    )
                }

                item {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Save to SavedFinds",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            AnimatedVisibility(visible = inspectionState.savedFindId == null) {
                                Column {
                                    OutlinedTextField(
                                        value = notesText,
                                        onValueChange = { notesText = it },
                                        label = { Text("Field notes (e.g., Found in bank roll, check D/D)") },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("save_notes_input"),
                                        minLines = 2,
                                        maxLines = 4
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Button(
                                        onClick = { onSaveToVault(notesText) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(50.dp)
                                            .testTag("save_to_vault_button")
                                    ) {
                                        Icon(Icons.Default.BookmarkAdd, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text(stringResource(R.string.save_to_vault))
                                    }
                                }
                            }
                            if (inspectionState.savedFindId != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.BookmarkAdded,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Saved to your Saved Finds vault!",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedButton(onClick = onStartNewScan) {
                                        Text("Next Coin")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun CoinSideCaptureCard(
    side: CoinSide,
    slot: CoinCaptureSlot,
    onOpenCamera: () -> Unit,
    onOpenGallery: () -> Unit,
    onOpenCrop: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sideTag = side.name.lowercase()
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (side == CoinSide.OBVERSE) "Obverse" else "Reverse",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                if (slot.processedBitmap != null) {
                    IconButton(
                        onClick = onClear,
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("${sideTag}_clear_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear ${side.label}",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                } else {
                    Text(
                        text = if (side == CoinSide.OBVERSE) "Front" else "Back",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable {
                        if (slot.rawBitmap != null) onOpenCrop() else onOpenCamera()
                    },
                contentAlignment = Alignment.Center
            ) {
                when {
                    slot.isPreprocessing -> {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp))
                    }
                    slot.processedBitmap != null -> {
                        CoinBitmapThumbnail(bitmap = slot.processedBitmap, label = side.label)
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(6.dp),
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.65f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Crop,
                                contentDescription = "Adjust loupe crop",
                                tint = Color.White,
                                modifier = Modifier
                                    .padding(6.dp)
                                    .size(16.dp)
                            )
                        }
                    }
                    else -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(58.dp)
                                    .clip(CircleShape)
                                    .border(
                                        width = 2.dp,
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CenterFocusStrong,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Tap Camera or Gallery",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            FilledTonalButton(
                onClick = onOpenCamera,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("${sideTag}_camera_button"),
                contentPadding = PaddingValues(horizontal = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CameraAlt,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.take_photo))
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenGallery,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("${sideTag}_gallery_button"),
                    contentPadding = PaddingValues(horizontal = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PhotoLibrary,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.pick_gallery),
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                if (slot.rawBitmap != null) {
                    OutlinedButton(
                        onClick = onOpenCrop,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("${sideTag}_crop_button"),
                        contentPadding = PaddingValues(horizontal = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Crop,
                            contentDescription = stringResource(R.string.zoom_crop),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CoinBitmapThumbnail(bitmap: Bitmap, label: String) {
    val img = remember(bitmap) { bitmap.asImageBitmap() }
    Image(
        bitmap = img,
        contentDescription = "$label preprocessed coin photo",
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize()
    )
}
