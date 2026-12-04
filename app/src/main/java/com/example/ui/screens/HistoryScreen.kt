package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ai.CoinInspectionResult
import com.example.data.local.CoinSpecificationEntity
import com.example.data.local.SavedFindEntity
import com.example.ui.GroundedLookupState
import com.example.ui.VaultFilter
import com.example.ui.components.CoinInspectionResultContent
import com.example.ui.theme.GoldHighlight
import com.example.ui.theme.MintErrorEmerald
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    savedFinds: List<SavedFindEntity>,
    activeFilter: VaultFilter,
    searchQuery: String,
    groundedState: GroundedLookupState,
    onFilterChange: (VaultFilter) -> Unit,
    onQueryChange: (String) -> Unit,
    onToggleHighInterest: (SavedFindEntity) -> Unit,
    onUpdateNotes: (Long, String) -> Unit,
    onDeleteFind: (SavedFindEntity) -> Unit,
    onLoadSpec: suspend (Int?) -> CoinSpecificationEntity?,
    onCheckLiveMarket: (String, String, String, String, List<String>) -> Unit,
    onResetGrounded: () -> Unit,
    onGoToScanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedFind by remember { mutableStateOf<SavedFindEntity?>(null) }

    if (selectedFind != null) {
        val current = savedFinds.firstOrNull { it.id == selectedFind?.id } ?: selectedFind!!
        BackHandler {
            onResetGrounded()
            selectedFind = null
        }
        SavedFindDetailView(
            find = current,
            groundedState = groundedState,
            onLoadSpec = onLoadSpec,
            onUpdateNotes = { notes -> onUpdateNotes(current.id, notes) },
            onToggleStar = { onToggleHighInterest(current) },
            onDelete = {
                onDeleteFind(current)
                onResetGrounded()
                selectedFind = null
            },
            onCheckLiveMarket = onCheckLiveMarket,
            onBack = {
                onResetGrounded()
                selectedFind = null
            }
        )
        return
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onQueryChange,
                    placeholder = { Text("Search year, mint mark, series, or notes…") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_search_input")
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(VaultFilter.entries) { filter ->
                        FilterChip(
                            selected = filter == activeFilter,
                            onClick = { onFilterChange(filter) },
                            label = { Text(filter.label) },
                            modifier = Modifier.testTag("vault_filter_${filter.name.lowercase()}")
                        )
                    }
                }
            }

            if (savedFinds.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_empty_vault),
                            contentDescription = "Empty collector coin tray",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth(0.82f)
                                .height(190.dp)
                                .clip(MaterialTheme.shapes.large)
                        )
                        Text(
                            text = if (activeFilter == VaultFilter.ALL && searchQuery.isBlank()) {
                                "Your Saved Finds Vault is Empty"
                            } else {
                                "No Matching Coins Found"
                            },
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "Scan any coin's front and back to log dates, mint marks, silver content, and potential mint errors.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onGoToScanner,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("empty_vault_scan_button")
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Scan a Coin")
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(savedFinds, key = { it.id }) { find ->
                        SavedFindCard(
                            find = find,
                            onClick = {
                                onResetGrounded()
                                selectedFind = find
                            },
                            onToggleStar = { onToggleHighInterest(find) }
                        )
                    }
                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }
        }
    }
}

@Composable
private fun SavedFindCard(
    find: SavedFindEntity,
    onClick: () -> Unit,
    onToggleStar: () -> Unit
) {
    val dateLabel = remember(find.createdAtMillis) {
        SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(find.createdAtMillis))
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("saved_coin_card_${find.id}"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(
            1.dp,
            if (find.hasPotentialError || find.aboveFaceValue) {
                GoldHighlight.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val thumbPath = find.obverseImagePath ?: find.reverseImagePath
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                if (thumbPath != null && File(thumbPath).exists()) {
                    AsyncImage(
                        model = File(thumbPath),
                        contentDescription = "${find.seriesName} thumbnail",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = find.year,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${find.year} ${find.mintMark}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = find.seriesName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Est: ${find.estimatedValueRange}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (find.hasPotentialError || find.aboveFaceValue) {
                    Spacer(Modifier.height(4.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MintErrorEmerald.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = if (find.hasPotentialError) "Potential Error / Variety" else "Above Face Value",
                            style = MaterialTheme.typography.labelSmall,
                            color = MintErrorEmerald,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                if (find.userNotes.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Note: ${find.userNotes}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = onToggleStar,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("star_coin_button_${find.id}")
            ) {
                Icon(
                    imageVector = if (find.isHighInterest) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    contentDescription = "Toggle high interest",
                    tint = if (find.isHighInterest) GoldHighlight else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SavedFindDetailView(
    find: SavedFindEntity,
    groundedState: GroundedLookupState,
    onLoadSpec: suspend (Int?) -> CoinSpecificationEntity?,
    onUpdateNotes: (String) -> Unit,
    onToggleStar: () -> Unit,
    onDelete: () -> Unit,
    onCheckLiveMarket: (String, String, String, String, List<String>) -> Unit,
    onBack: () -> Unit
) {
    var matchedSpec by remember(find.matchedSpecId) { mutableStateOf<CoinSpecificationEntity?>(null) }
    var editableNotes by remember(find.id) { mutableStateOf(find.userNotes) }

    LaunchedEffect(find.matchedSpecId) {
        matchedSpec = onLoadSpec(find.matchedSpecId)
    }

    val anomalies = remember(find.identifiedErrorsJson) {
        CoinInspectionResult.parseAnomalies(find.identifiedErrorsJson)
    }
    val checklist = remember(find.loupeChecklistJson) {
        CoinInspectionResult.parseChecklist(find.loupeChecklistJson)
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("detail_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to saved finds")
                }
                Text(
                    text = "Saved Coin Details",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onToggleStar) {
                    Icon(
                        imageVector = if (find.isHighInterest) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        contentDescription = "Toggle high interest",
                        tint = if (find.isHighInterest) GoldHighlight else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("detail_delete_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete saved coin",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            if (find.obverseImagePath != null || find.reverseImagePath != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    find.obverseImagePath?.let { path ->
                        if (File(path).exists()) {
                            AsyncImage(
                                model = File(path),
                                contentDescription = "Saved obverse coin photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(160.dp)
                                    .clip(MaterialTheme.shapes.medium)
                            )
                        }
                    }
                    find.reverseImagePath?.let { path ->
                        if (File(path).exists()) {
                            AsyncImage(
                                model = File(path),
                                contentDescription = "Saved reverse coin photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(160.dp)
                                    .clip(MaterialTheme.shapes.medium)
                            )
                        }
                    }
                }
            }

            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(text = "Lisa's Field Notes", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = editableNotes,
                        onValueChange = { editableNotes = it },
                        placeholder = { Text("Add weight, rim notes, or roll location…") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { onUpdateNotes(editableNotes) },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Save Note")
                    }
                }
            }

            CoinInspectionResultContent(
                denomination = find.denomination,
                seriesName = find.seriesName,
                year = find.year,
                mintMark = find.mintMark,
                strikeType = "Saved Find",
                isSilverOrPreciousMetal = "silver" in find.silverOrMetalNote.lowercase(),
                silverOrMetalNote = find.silverOrMetalNote,
                hasPotentialError = find.hasPotentialError,
                aboveFaceValue = find.aboveFaceValue,
                estimatedValueRange = find.estimatedValueRange,
                confidenceScore = find.confidenceScore,
                detectedAnomalies = anomalies,
                damageVsMintErrorAnalysis = find.damageVsMintErrorAnalysis,
                loupeChecklist = checklist,
                summary = find.summary,
                matchedSpec = matchedSpec,
                groundedState = groundedState,
                onCheckLiveMarket = {
                    onCheckLiveMarket(
                        find.denomination,
                        find.seriesName,
                        find.year,
                        find.mintMark,
                        anomalies.map { it.name }
                    )
                }
            )
        }
    }
}
