package com.example.ai

import org.json.JSONArray
import org.json.JSONObject

enum class CoinSide(val label: String) {
    OBVERSE("Obverse (Front)"),
    REVERSE("Reverse (Back)")
}

data class DetectedErrorItem(
    val name: String,
    val category: String,
    val likelihood: String,
    val explanation: String
)

data class GroundedSource(
    val title: String,
    val domain: String,
    val uri: String
)

data class GroundedMarketResult(
    val summary: String,
    val sources: List<GroundedSource>,
    val searchQueries: List<String>,
    val modelUsed: String
)

data class CoinInspectionResult(
    val denomination: String,
    val seriesName: String,
    val year: String,
    val mintMark: String,
    val strikeType: String,
    val isSilverOrPreciousMetal: Boolean,
    val silverOrMetalNote: String,
    val hasPotentialError: Boolean,
    val aboveFaceValue: Boolean,
    val estimatedValueRange: String,
    val confidenceScore: Int,
    val detectedAnomalies: List<DetectedErrorItem>,
    val damageVsMintErrorAnalysis: String,
    val loupeChecklist: List<String>,
    val summary: String,
    val modelUsed: String
) {
    fun anomaliesToJson(): String {
        val arr = JSONArray()
        detectedAnomalies.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("name", item.name)
                    put("category", item.category)
                    put("likelihood", item.likelihood)
                    put("explanation", item.explanation)
                }
            )
        }
        return arr.toString()
    }

    fun checklistToJson(): String {
        val arr = JSONArray()
        loupeChecklist.forEach { arr.put(it) }
        return arr.toString()
    }

    companion object {
        fun parseAnomalies(json: String): List<DetectedErrorItem> = runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                DetectedErrorItem(
                    name = obj.optString("name", "Observed Feature"),
                    category = obj.optString("category", "Observation"),
                    likelihood = obj.optString("likelihood", "Uncertain"),
                    explanation = obj.optString("explanation", "")
                )
            }
        }.getOrDefault(emptyList())

        fun parseChecklist(json: String): List<String> = runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
        }.getOrDefault(emptyList())
    }
}
