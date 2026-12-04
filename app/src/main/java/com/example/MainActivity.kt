package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.CoinSide
import com.example.ai.configureAppCheck
import com.example.ui.CoinScannerViewModel
import com.example.ui.capture.CameraCaptureScreen
import com.example.ui.capture.LoupeCropDialog
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.ScannerScreen
import com.example.ui.screens.SpecsGuideScreen
import com.example.ui.theme.CoinScannerTheme
import kotlinx.coroutines.launch

enum class AppTab(
    val titleRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    SCAN(R.string.tab_scan, Icons.Filled.CameraAlt, Icons.Outlined.CameraAlt, "nav_scan"),
    VAULT(R.string.tab_vault, Icons.Filled.Bookmarks, Icons.Outlined.Bookmarks, "nav_vault"),
    GUIDE(R.string.tab_specs, Icons.Filled.MenuBook, Icons.Outlined.MenuBook, "nav_guide")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            CoinScannerTheme {
                CoinScannerApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoinScannerApp(
    viewModel: CoinScannerViewModel = viewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val obverseSlot by viewModel.obverseSlot.collectAsStateWithLifecycle()
    val reverseSlot by viewModel.reverseSlot.collectAsStateWithLifecycle()
    val inspectionState by viewModel.inspectionState.collectAsStateWithLifecycle()
    val groundedState by viewModel.groundedState.collectAsStateWithLifecycle()
    val filteredSavedFinds by viewModel.filteredSavedFinds.collectAsStateWithLifecycle()
    val vaultFilter by viewModel.vaultFilter.collectAsStateWithLifecycle()
    val vaultQuery by viewModel.vaultQuery.collectAsStateWithLifecycle()
    val specifications by viewModel.allSpecifications.collectAsStateWithLifecycle()
    val specFilter by viewModel.specFilter.collectAsStateWithLifecycle()
    val specQuery by viewModel.specQuery.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(AppTab.SCAN) }
    var activeCaptureSide by remember { mutableStateOf(CoinSide.OBVERSE) }
    var showCameraScreen by remember { mutableStateOf(false) }
    var loupeCropSide by remember { mutableStateOf<CoinSide?>(null) }
    var showCameraPermissionDialog by remember { mutableStateOf(false) }

    // Zero-permission Android Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                viewModel.processImageFromUri(activeCaptureSide, uri)
                showCameraScreen = false
            }
        }
    )

    // Runtime Camera permission launcher
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            if (granted) {
                showCameraScreen = true
            } else {
                showCameraPermissionDialog = true
            }
        }
    )

    fun launchCameraFor(side: CoinSide) {
        activeCaptureSide = side
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPermission) {
            showCameraScreen = true
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    fun launchGalleryFor(side: CoinSide) {
        activeCaptureSide = side
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    if (showCameraScreen) {
        BackHandler { showCameraScreen = false }
        CameraCaptureScreen(
            activeSide = activeCaptureSide,
            onSideChange = { activeCaptureSide = it },
            onPhotoCaptured = { file ->
                viewModel.processImageFromFile(activeCaptureSide, file)
                showCameraScreen = false
            },
            onOpenGallery = {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onClose = { showCameraScreen = false }
        )
        return
    }

    if (showCameraPermissionDialog) {
        AlertDialog(
            onDismissRequest = { showCameraPermissionDialog = false },
            title = { Text("Camera Permission Needed") },
            text = { Text(stringResource(R.string.camera_permission_rationale)) },
            confirmButton = {
                TextButton(onClick = {
                    showCameraPermissionDialog = false
                    launchGalleryFor(activeCaptureSide)
                }) {
                    Text("Use Gallery Instead")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCameraPermissionDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    loupeCropSide?.let { side ->
        val slot = if (side == CoinSide.OBVERSE) obverseSlot else reverseSlot
        val raw = slot.rawBitmap
        val circle = slot.detectedCircle
        if (raw != null && circle != null) {
            LoupeCropDialog(
                side = side,
                rawBitmap = raw,
                detectedCircle = circle,
                initialSpec = slot.cropSpec,
                onApply = { newSpec ->
                    viewModel.updateCropSpec(side, newSpec)
                    loupeCropSide = null
                },
                onDismiss = { loupeCropSide = null }
            )
        }
    }

    if (currentTab != AppTab.SCAN) {
        BackHandler { currentTab = AppTab.SCAN }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge
                        )
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.titleRes)
                                    )
                                },
                                label = { Text(stringResource(tab.titleRes)) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.titleRes)
                                    )
                                },
                                label = { Text(stringResource(tab.titleRes)) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                    Spacer(Modifier.width(4.dp))
                }

                Column(modifier = Modifier.weight(1f)) {
                    when (currentTab) {
                        AppTab.SCAN -> ScannerScreen(
                            obverseSlot = obverseSlot,
                            reverseSlot = reverseSlot,
                            inspectionState = inspectionState,
                            groundedState = groundedState,
                            onOpenCamera = ::launchCameraFor,
                            onOpenGallery = ::launchGalleryFor,
                            onOpenLoupeCrop = { side -> loupeCropSide = side },
                            onClearSide = viewModel::clearSide,
                            onInspectCoin = viewModel::inspectCurrentCoin,
                            onCheckLiveMarket = viewModel::lookupLiveMarketContext,
                            onSaveToVault = { notes ->
                                viewModel.saveCurrentResultToVault(notes)
                                scope.launch {
                                    snackbarHostState.showSnackbar("Coin saved to SavedFinds")
                                }
                            },
                            onStartNewScan = viewModel::startNewScan
                        )

                        AppTab.VAULT -> HistoryScreen(
                            savedFinds = filteredSavedFinds,
                            activeFilter = vaultFilter,
                            searchQuery = vaultQuery,
                            groundedState = groundedState,
                            onFilterChange = viewModel::setVaultFilter,
                            onQueryChange = viewModel::setVaultQuery,
                            onToggleHighInterest = viewModel::toggleFindHighInterest,
                            onUpdateNotes = { id, notes ->
                                viewModel.updateFindNotes(id, notes)
                                scope.launch {
                                    snackbarHostState.showSnackbar("Note updated")
                                }
                            },
                            onDeleteFind = { find ->
                                viewModel.deleteSavedFind(find)
                                scope.launch {
                                    snackbarHostState.showSnackbar("Removed from SavedFinds")
                                }
                            },
                            onLoadSpec = viewModel::getSpecById,
                            onCheckLiveMarket = viewModel::lookupLiveMarketContext,
                            onResetGrounded = viewModel::resetGroundedLookup,
                            onGoToScanner = { currentTab = AppTab.SCAN }
                        )

                        AppTab.GUIDE -> SpecsGuideScreen(
                            specifications = specifications,
                            activeFilter = specFilter,
                            searchQuery = specQuery,
                            onFilterChange = viewModel::setSpecFilter,
                            onQueryChange = viewModel::setSpecQuery
                        )
                    }
                }
            }
        }
    }
}
