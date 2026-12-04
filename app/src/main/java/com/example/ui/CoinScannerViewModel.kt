package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.CoinAiAnalyzer
import com.example.ai.CoinInspectionResult
import com.example.ai.CoinSide
import com.example.ai.GroundedMarketResult
import com.example.data.local.CoinDatabase
import com.example.data.local.CoinRepository
import com.example.data.local.CoinSpecificationEntity
import com.example.data.local.SavedFindEntity
import com.example.imaging.CoinCropSpec
import com.example.imaging.CoinImagePreprocessor
import com.example.imaging.DetectedCoinCircle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

private const val TAG = "CoinScannerViewModel"

data class CoinCaptureSlot(
    val rawBitmap: Bitmap? = null,
    val processedBitmap: Bitmap? = null,
    val detectedCircle: DetectedCoinCircle? = null,
    val cropSpec: CoinCropSpec = CoinCropSpec(),
    val isPreprocessing: Boolean = false
)

sealed interface InspectionUiState {
    data object Idle : InspectionUiState
    data class Loading(val statusMessage: String) : InspectionUiState
    data class Success(
        val result: CoinInspectionResult,
        val matchedSpec: CoinSpecificationEntity?,
        val savedFindId: Long? = null
    ) : InspectionUiState
    data class Error(val message: String) : InspectionUiState
}

sealed interface GroundedLookupState {
    data object Idle : GroundedLookupState
    data object Loading : GroundedLookupState
    data class Success(val data: GroundedMarketResult) : GroundedLookupState
    data class Error(val message: String) : GroundedLookupState
}

enum class VaultFilter(val label: String) {
    ALL("All"),
    POTENTIAL_ERRORS("Potential Errors"),
    ABOVE_FACE("Above Face"),
    SILVER("Silver"),
    HIGH_INTEREST("Starred")
}

enum class SpecCategoryFilter(val label: String, val normalizedKey: String?) {
    ALL("All", null),
    SILVER("Silver", "silver"),
    CENT("Cents", "cent"),
    NICKEL("Nickels", "nickel"),
    DIME("Dimes", "dime"),
    QUARTER("Quarters", "quarter"),
    HALF("Halves", "half dollar"),
    DOLLAR("Dollars", "dollar")
}

class CoinScannerViewModel(application: Application) : AndroidViewModel(application) {

    private val database = CoinDatabase.getInstance(application)
    private val repository = CoinRepository(application, database.coinDao())
    private val aiAnalyzer = CoinAiAnalyzer()

    private val _obverseSlot = MutableStateFlow(CoinCaptureSlot())
    val obverseSlot: StateFlow<CoinCaptureSlot> = _obverseSlot.asStateFlow()

    private val _reverseSlot = MutableStateFlow(CoinCaptureSlot())
    val reverseSlot: StateFlow<CoinCaptureSlot> = _reverseSlot.asStateFlow()

    private val _inspectionState = MutableStateFlow<InspectionUiState>(InspectionUiState.Idle)
    val inspectionState: StateFlow<InspectionUiState> = _inspectionState.asStateFlow()

    private val _groundedState = MutableStateFlow<GroundedLookupState>(GroundedLookupState.Idle)
    val groundedState: StateFlow<GroundedLookupState> = _groundedState.asStateFlow()

    private val _vaultFilter = MutableStateFlow(VaultFilter.ALL)
    val vaultFilter: StateFlow<VaultFilter> = _vaultFilter.asStateFlow()

    private val _vaultQuery = MutableStateFlow("")
    val vaultQuery: StateFlow<String> = _vaultQuery.asStateFlow()

    private val _specFilter = MutableStateFlow(SpecCategoryFilter.ALL)
    val specFilter: StateFlow<SpecCategoryFilter> = _specFilter.asStateFlow()

    private val _specQuery = MutableStateFlow("")
    val specQuery: StateFlow<String> = _specQuery.asStateFlow()

    val allSpecifications: StateFlow<List<CoinSpecificationEntity>> =
        combine(repository.allSpecifications, _specFilter, _specQuery) { specs, filter, query ->
            val q = query.trim().lowercase()
            specs.filter { spec ->
                val matchesCategory = when (filter) {
                    SpecCategoryFilter.ALL -> true
                    SpecCategoryFilter.SILVER -> spec.silverContentPercent > 0.0
                    else -> spec.denominationNormalized == filter.normalizedKey
                }
                val matchesQuery = q.isEmpty() ||
                    spec.seriesName.lowercase().contains(q) ||
                    spec.denomination.lowercase().contains(q) ||
                    spec.yearsDisplay.lowercase().contains(q) ||
                    spec.keyErrorsAndVarieties.lowercase().contains(q) ||
                    spec.composition.lowercase().contains(q)
                matchesCategory && matchesQuery
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val filteredSavedFinds: StateFlow<List<SavedFindEntity>> =
        combine(repository.allSavedFinds, _vaultFilter, _vaultQuery) { finds, filter, query ->
            val q = query.trim().lowercase()
            finds.filter { find ->
                val matchesFilter = when (filter) {
                    VaultFilter.ALL -> true
                    VaultFilter.POTENTIAL_ERRORS -> find.hasPotentialError
                    VaultFilter.ABOVE_FACE -> find.aboveFaceValue
                    VaultFilter.SILVER -> "silver" in find.silverOrMetalNote.lowercase() ||
                        "silver" in find.seriesName.lowercase()
                    VaultFilter.HIGH_INTEREST -> find.isHighInterest
                }
                val matchesQuery = q.isEmpty() ||
                    find.seriesName.lowercase().contains(q) ||
                    find.denomination.lowercase().contains(q) ||
                    find.year.lowercase().contains(q) ||
                    find.mintMark.lowercase().contains(q) ||
                    find.userNotes.lowercase().contains(q) ||
                    find.summary.lowercase().contains(q)
                matchesFilter && matchesQuery
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    init {
        viewModelScope.launch {
            repository.ensureSpecificationsSeeded()
        }
    }

    fun processImageFromUri(side: CoinSide, uri: Uri) {
        val targetFlow = if (side == CoinSide.OBVERSE) _obverseSlot else _reverseSlot
        targetFlow.value = targetFlow.value.copy(isPreprocessing = true)
        viewModelScope.launch {
            try {
                val processed = CoinImagePreprocessor.preprocessFromUri(getApplication(), uri)
                if (processed != null) {
                    targetFlow.value = CoinCaptureSlot(
                        rawBitmap = processed.rawBitmap,
                        processedBitmap = processed.processedBitmap,
                        detectedCircle = processed.detectedCircle,
                        cropSpec = processed.activeCropSpec,
                        isPreprocessing = false
                    )
                    if (_inspectionState.value is InspectionUiState.Error) {
                        _inspectionState.value = InspectionUiState.Idle
                    }
                } else {
                    targetFlow.value = targetFlow.value.copy(isPreprocessing = false)
                    _inspectionState.value = InspectionUiState.Error(
                        "Could not read the selected photo. Please try another image."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error preprocessing gallery image", e)
                targetFlow.value = targetFlow.value.copy(isPreprocessing = false)
                _inspectionState.value = InspectionUiState.Error(
                    "Image preprocessing failed: ${e.localizedMessage ?: "Unknown error"}"
                )
            }
        }
    }

    fun processImageFromFile(side: CoinSide, file: File) {
        val targetFlow = if (side == CoinSide.OBVERSE) _obverseSlot else _reverseSlot
        targetFlow.value = targetFlow.value.copy(isPreprocessing = true)
        viewModelScope.launch {
            try {
                val processed = CoinImagePreprocessor.preprocessFromFile(file)
                if (processed != null) {
                    targetFlow.value = CoinCaptureSlot(
                        rawBitmap = processed.rawBitmap,
                        processedBitmap = processed.processedBitmap,
                        detectedCircle = processed.detectedCircle,
                        cropSpec = processed.activeCropSpec,
                        isPreprocessing = false
                    )
                    if (_inspectionState.value is InspectionUiState.Error) {
                        _inspectionState.value = InspectionUiState.Idle
                    }
                } else {
                    targetFlow.value = targetFlow.value.copy(isPreprocessing = false)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error preprocessing captured file", e)
                targetFlow.value = targetFlow.value.copy(isPreprocessing = false)
            }
        }
    }

    fun updateCropSpec(side: CoinSide, newSpec: CoinCropSpec) {
        val targetFlow = if (side == CoinSide.OBVERSE) _obverseSlot else _reverseSlot
        val raw = targetFlow.value.rawBitmap ?: return
        targetFlow.value = targetFlow.value.copy(isPreprocessing = true)
        viewModelScope.launch {
            val reprocessed = CoinImagePreprocessor.reprocessBitmap(raw, newSpec)
            targetFlow.value = targetFlow.value.copy(
                processedBitmap = reprocessed,
                cropSpec = newSpec,
                isPreprocessing = false
            )
        }
    }

    fun clearSide(side: CoinSide) {
        if (side == CoinSide.OBVERSE) {
            _obverseSlot.value = CoinCaptureSlot()
        } else {
            _reverseSlot.value = CoinCaptureSlot()
        }
        if (_obverseSlot.value.processedBitmap == null && _reverseSlot.value.processedBitmap == null) {
            _inspectionState.value = InspectionUiState.Idle
            _groundedState.value = GroundedLookupState.Idle
        }
    }

    fun inspectCurrentCoin() {
        val obv = _obverseSlot.value.processedBitmap
        val rev = _reverseSlot.value.processedBitmap
        if (obv == null && rev == null) {
            _inspectionState.value = InspectionUiState.Error(
                "Capture or select at least one side (obverse or reverse) before inspecting."
            )
            return
        }

        _groundedState.value = GroundedLookupState.Idle
        viewModelScope.launch {
            _inspectionState.value = InspectionUiState.Loading(
                "Examining date, mint mark, and surface details…"
            )
            try {
                val result = aiAnalyzer.analyzeCoin(obverseBitmap = obv, reverseBitmap = rev)
                val matchedSpec = repository.crossReferenceSpecification(
                    denomination = result.denomination,
                    seriesName = result.seriesName,
                    yearText = result.year
                )
                _inspectionState.value = InspectionUiState.Success(
                    result = result,
                    matchedSpec = matchedSpec,
                    savedFindId = null
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Coin inspection failed", e)
                _inspectionState.value = InspectionUiState.Error(
                    aiAnalyzer.formatFriendlyError(e)
                )
            }
        }
    }

    fun lookupLiveMarketContext(
        denomination: String,
        seriesName: String,
        year: String,
        mintMark: String,
        potentialErrors: List<String>
    ) {
        viewModelScope.launch {
            _groundedState.value = GroundedLookupState.Loading
            try {
                val data = aiAnalyzer.lookupLiveMarketContext(
                    denomination = denomination,
                    seriesName = seriesName,
                    year = year,
                    mintMark = mintMark,
                    potentialErrors = potentialErrors
                )
                _groundedState.value = GroundedLookupState.Success(data)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Google Search grounded lookup failed", e)
                _groundedState.value = GroundedLookupState.Error(
                    aiAnalyzer.formatFriendlyError(e)
                )
            }
        }
    }

    fun resetGroundedLookup() {
        _groundedState.value = GroundedLookupState.Idle
    }

    fun saveCurrentResultToVault(notes: String) {
        val current = _inspectionState.value as? InspectionUiState.Success ?: return
        if (current.savedFindId != null) return

        val res = current.result
        viewModelScope.launch {
            val entity = SavedFindEntity(
                denomination = res.denomination,
                seriesName = res.seriesName,
                year = res.year,
                mintMark = res.mintMark,
                matchedSpecId = current.matchedSpec?.id,
                hasPotentialError = res.hasPotentialError,
                aboveFaceValue = res.aboveFaceValue,
                estimatedValueRange = res.estimatedValueRange,
                confidenceScore = res.confidenceScore,
                identifiedErrorsJson = res.anomaliesToJson(),
                damageVsMintErrorAnalysis = res.damageVsMintErrorAnalysis,
                silverOrMetalNote = res.silverOrMetalNote,
                loupeChecklistJson = res.checklistToJson(),
                summary = res.summary,
                obverseImagePath = null,
                reverseImagePath = null,
                userNotes = notes.trim(),
                isHighInterest = res.hasPotentialError || res.aboveFaceValue
            )
            val savedId = repository.saveFindWithImages(
                find = entity,
                obverseBitmap = _obverseSlot.value.processedBitmap,
                reverseBitmap = _reverseSlot.value.processedBitmap
            )
            _inspectionState.value = current.copy(savedFindId = savedId)
        }
    }

    fun startNewScan() {
        _obverseSlot.value = CoinCaptureSlot()
        _reverseSlot.value = CoinCaptureSlot()
        _inspectionState.value = InspectionUiState.Idle
        _groundedState.value = GroundedLookupState.Idle
    }

    fun setVaultFilter(filter: VaultFilter) {
        _vaultFilter.value = filter
    }

    fun setVaultQuery(query: String) {
        _vaultQuery.value = query
    }

    fun setSpecFilter(filter: SpecCategoryFilter) {
        _specFilter.value = filter
    }

    fun setSpecQuery(query: String) {
        _specQuery.value = query
    }

    fun updateFindNotes(findId: Long, notes: String) {
        viewModelScope.launch {
            repository.updateNotes(findId, notes.trim())
        }
    }

    fun toggleFindHighInterest(find: SavedFindEntity) {
        viewModelScope.launch {
            repository.updateHighInterest(find.id, !find.isHighInterest)
        }
    }

    fun deleteSavedFind(find: SavedFindEntity) {
        viewModelScope.launch {
            repository.deleteSavedFind(find)
        }
    }

    suspend fun getSpecById(specId: Int?): CoinSpecificationEntity? {
        return specId?.let { repository.getSpecificationById(it) }
    }
}
