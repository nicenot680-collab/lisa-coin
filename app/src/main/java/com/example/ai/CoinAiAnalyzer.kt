package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "CoinAiAnalyzer"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class CoinAiAnalyzer {

    private val coinAnalysisSchema = Schema.obj(
        properties = mapOf(
            "denomination" to Schema.string(
                description = "U.S. coin denomination, e.g. 'Cent ($0.01)', 'Nickel ($0.05)', 'Dime ($0.10)', 'Quarter ($0.25)', 'Half Dollar ($0.50)', 'Dollar ($1.00)', or 'Unidentified / Non-U.S.'"
            ),
            "seriesName" to Schema.string(
                description = "Specific U.S. coin series or design type, e.g. 'Lincoln Wheat Cent', 'Roosevelt Dime (Silver)', 'Washington Quarter', 'Morgan Dollar'"
            ),
            "year" to Schema.string(
                description = "4-digit mint year visible on the coin, or 'Unknown / Worn' if illegible"
            ),
            "mintMark" to Schema.string(
                description = "Mint mark observed (e.g., 'P', 'D', 'S', 'W', 'O', 'CC', 'No Mint Mark (Philadelphia)', or 'Not Visible')"
            ),
            "strikeType" to Schema.string(
                description = "Strike type clue: 'Business Strike', 'Proof Strike', or 'Unclear from Photo'"
            ),
            "isSilverOrPreciousMetal" to Schema.boolean(
                description = "True if the coin series/date indicates 90% silver, 40% silver, or 35% silver wartime composition"
            ),
            "silverOrMetalNote" to Schema.string(
                description = "Notes on metallic composition (e.g., 90% silver pre-1965, 35% silver 1942-1945 war nickel, copper vs zinc 1982 transition, or steel 1943 cent)"
            ),
            "hasPotentialError" to Schema.boolean(
                description = "True ONLY if there is a plausible mint error, die variety, or key transition/wrong-planchet clue worth verifying—false for normal coins or ordinary post-mint damage"
            ),
            "aboveFaceValue" to Schema.boolean(
                description = "True if silver melt value, key date/mint mark, or plausible mint error/variety could give collector value noticeably above face value"
            ),
            "estimatedValueRange" to Schema.string(
                description = "Conservative informational range, e.g. 'Face Value ($0.25)' or '$5 – $8 (90% Silver Melt)' or '$15 – $60+ if confirmed DDO'"
            ),
            "confidenceScore" to Schema.integer(
                description = "Integer from 0 to 100 indicating how confident the visual inspection is based on lighting, sharpness, and whether both sides were provided"
            ),
            "detectedAnomalies" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(description = "Short name of the anomaly or variety"),
                        "category" to Schema.enumeration(
                            values = listOf(
                                "True Mint Error",
                                "Die Variety",
                                "Post-Mint Damage",
                                "Precious Metal / Key Date"
                            ),
                            description = "Classification separating genuine minting anomalies from post-mint damage"
                        ),
                        "likelihood" to Schema.enumeration(
                            values = listOf("High", "Possible", "Needs Loupe Verification", "Unlikely / PMD"),
                            description = "Visual confidence that this feature is genuine"
                        ),
                        "explanation" to Schema.string(description = "Specific visual evidence observed on the coin")
                    )
                ),
                description = "List of mint errors, varieties, precious metal flags, or post-mint damage features seen"
            ),
            "damageVsMintErrorAnalysis" to Schema.string(
                description = "Clear explanation distinguishing normal circulation wear, scratches, stains, heat damage, or home-altered post-mint damage (PMD) from genuine minting anomalies"
            ),
            "loupeChecklist" to Schema.array(
                items = Schema.string(),
                description = "2 to 5 concrete things Lisa should check under a 10x loupe or on a 0.01g scale/magnet"
            ),
            "summary" to Schema.string(
                description = "Concise 2-3 sentence collector takeaway summarizing identification, error/silver findings, and next step"
            )
        )
    )

    private val numismaticSystemInstruction: Content = content {
        text(
            """
            You are an expert U.S. numismatist and mint-error authenticator assisting Lisa with field checks.
            Carefully inspect the provided coin image(s) (obverse and/or reverse) and return accurate, conservative, structured JSON.

            Inspection rules:
            1. Identify denomination, exact U.S. series/design, year, mint mark (P, D, S, W, CC, O, or 'No Mint Mark' when notable such as pre-1968 Philadelphia issues or missing-mint-mark proof varieties), and proof vs. circulation strike clues.
            2. Evaluate potential genuine mint errors & die varieties: Doubled Die Obverse/Reverse (DDO/DDR), Repunched Mint Mark (RPM), off-center strike, broadstrike, clipped planchet, die cracks, cuds, die clashes, struck-through errors, wrong planchet / transition years (e.g., 1943 steel vs bronze, 1982 copper vs zinc, 1964/1965 silver-to-clad, 1942-1945 35% silver war nickels, 1965-1970 40% silver Kennedy halves).
            3. Strictly separate Post-Mint Damage (PMD) from true mint errors: circulation scratches, bag marks, toning/stains, heat/acid damage, parking-lot scrapes, vise impressions, or plating bubbles are NOT mint errors. Never hype ordinary circulation wear as a rare error.
            4. Flag silver/precious metal content accurately (pre-1965 90% silver dimes/quarters/halves, 1965-1970 40% silver halves, 1942-1945 35% silver war nickels with large P/D/S above Monticello dome).
            5. If image blur, glare, or a missing side prevents certainty, lower confidenceScore accordingly and list exact checks for Lisa's 10x loupe or digital scale.
            6. Provide conservative informational value ranges only; never claim certified grading authority.
            """.trimIndent()
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = coinAnalysisSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = numismaticSystemInstruction
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = numismaticSystemInstruction
        )
    }

    private fun buildGroundedConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryGroundedModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            tools = listOf(Tool.googleSearch()),
            generationConfig = buildGroundedConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackGroundedModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            tools = listOf(Tool.googleSearch()),
            generationConfig = buildGroundedConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel = primaryModel,
        fallback: GenerativeModel = fallbackModel,
        block: suspend (GenerativeModel, String) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) {
                block(primary, "Gemini 4 Hydrogen")
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over to Flash-Lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; failing over to Flash-Lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) {
            block(fallback, "Gemini 3.5 Flash-Lite")
        }
    }

    suspend fun analyzeCoin(
        obverseBitmap: Bitmap?,
        reverseBitmap: Bitmap?
    ): CoinInspectionResult {
        require(obverseBitmap != null || reverseBitmap != null) {
            "At least one coin photo (obverse or reverse) is required."
        }

        val promptContent = content {
            obverseBitmap?.let {
                text("Image 1 — OBVERSE (front) of the U.S. coin:")
                image(it)
            }
            reverseBitmap?.let {
                text(
                    if (obverseBitmap != null) {
                        "Image 2 — REVERSE (back) of the same U.S. coin:"
                    } else {
                        "Image 1 — REVERSE (back) of the U.S. coin (obverse not provided):"
                    }
                )
                image(it)
            }
            text(
                "Perform a thorough numismatic inspection of the provided side(s), checking date, mint mark, metal/silver status, mint errors vs. post-mint damage, and collector value above face value."
            )
        }

        val (jsonString, usedModel) = runWithFallback { model, modelLabel ->
            val buffer = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString() to modelLabel
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Gemini returned an empty inspection response.")
        }

        val obj = JSONObject(jsonString)
        val anomaliesArr = obj.optJSONArray("detectedAnomalies")
        val anomalies = if (anomaliesArr != null) {
            (0 until anomaliesArr.length()).mapNotNull { idx ->
                val item = anomaliesArr.optJSONObject(idx) ?: return@mapNotNull null
                DetectedErrorItem(
                    name = item.optString("name", "Observed Feature"),
                    category = item.optString("category", "Post-Mint Damage"),
                    likelihood = item.optString("likelihood", "Needs Loupe Verification"),
                    explanation = item.optString("explanation", "")
                )
            }
        } else {
            emptyList()
        }

        val checklistArr = obj.optJSONArray("loupeChecklist")
        val checklist = if (checklistArr != null) {
            (0 until checklistArr.length()).map { checklistArr.optString(it) }.filter { it.isNotBlank() }
        } else {
            emptyList()
        }

        return CoinInspectionResult(
            denomination = obj.optString("denomination", "Unknown Coin"),
            seriesName = obj.optString("seriesName", "Unknown Series"),
            year = obj.optString("year", "Unknown"),
            mintMark = obj.optString("mintMark", "Not Visible"),
            strikeType = obj.optString("strikeType", "Unclear from Photo"),
            isSilverOrPreciousMetal = obj.optBoolean("isSilverOrPreciousMetal", false),
            silverOrMetalNote = obj.optString("silverOrMetalNote", ""),
            hasPotentialError = obj.optBoolean("hasPotentialError", false),
            aboveFaceValue = obj.optBoolean("aboveFaceValue", false),
            estimatedValueRange = obj.optString("estimatedValueRange", "Face Value"),
            confidenceScore = obj.optInt("confidenceScore", 50).coerceIn(0, 100),
            detectedAnomalies = anomalies,
            damageVsMintErrorAnalysis = obj.optString("damageVsMintErrorAnalysis", ""),
            loupeChecklist = checklist,
            summary = obj.optString("summary", ""),
            modelUsed = usedModel
        )
    }

    suspend fun lookupLiveMarketContext(
        denomination: String,
        seriesName: String,
        year: String,
        mintMark: String,
        potentialErrors: List<String>
    ): GroundedMarketResult {
        val errorPart = if (potentialErrors.isNotEmpty()) {
            " and known error/variety values (${potentialErrors.joinToString(", ")})"
        } else {
            ""
        }
        val queryPrompt = """
            Use Google Search to find current, accurate collector and bullion reference information for this U.S. coin:
            - Coin: $year $mintMark $seriesName ($denomination)
            Check:
            1. Current silver or metal melt value (if applicable) and recent circulated vs uncirculated collector price ranges$errorPart.
            2. Any known key-date mintage figures or top mint-error diagnostics collectors check for this specific year and mint mark.
            Provide a concise, plain-text collector brief (4-6 bullet points max, no markdown tables).
        """.trimIndent()

        val (response, usedModel) = runWithFallback(
            primary = primaryGroundedModel,
            fallback = fallbackGroundedModel
        ) { model, modelLabel ->
            model.generateContent(queryPrompt) to modelLabel
        }

        val text = response.text.orEmpty().trim()
        if (text.isBlank()) {
            throw IllegalStateException("No grounded search results returned.")
        }

        val grounding = response.candidates.firstOrNull()?.groundingMetadata
        val sources = grounding?.groundingChunks
            ?.mapNotNull { chunk ->
                val web = chunk.web ?: return@mapNotNull null
                val uri = web.uri ?: return@mapNotNull null
                GroundedSource(
                    title = web.title?.takeIf { it.isNotBlank() } ?: web.domain.orEmpty().ifBlank { "Reference Source" },
                    domain = web.domain.orEmpty(),
                    uri = uri
                )
            }
            ?.distinctBy { it.uri }
            ?: emptyList()

        val queries = grounding?.webSearchQueries.orEmpty()

        return GroundedMarketResult(
            summary = text,
            sources = sources,
            searchQueries = queries,
            modelUsed = "$usedModel + Google Search"
        )
    }

    fun formatFriendlyError(e: Throwable): String {
        val raw = e.message.orEmpty()
        val lower = raw.lowercase()
        return when {
            e is TimeoutCancellationException || e is RequestTimeoutException ->
                "Inspection timed out while reaching Gemini. Check your connection and tap Retry."
            e is QuotaExceededException || "429" in lower || "quota" in lower || "rate limit" in lower || "resource_exhausted" in lower ->
                "Free-tier AI rate limit reached right now. Wait a few seconds and tap Retry."
            "403" in lower || "app check" in lower ->
                "App verification (App Check) failed. Please restart the app or check network connectivity."
            "unknownhost" in lower || "unable to resolve host" in lower || "network" in lower || "connect" in lower ->
                "No internet connection detected. You can still browse the offline Coin Guide or retry once online."
            else -> e.localizedMessage ?: "Unable to complete coin inspection. Please try again."
        }
    }
}
