package com.example.data.local

import android.content.Context
import android.graphics.Bitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class CoinRepository(
    private val context: Context,
    private val coinDao: CoinDao
) {
    val allSpecifications: Flow<List<CoinSpecificationEntity>> = coinDao.getAllSpecifications()
    val allSavedFinds: Flow<List<SavedFindEntity>> = coinDao.getAllSavedFinds()

    suspend fun ensureSpecificationsSeeded() {
        if (coinDao.getSpecificationCount() == 0) {
            coinDao.insertSpecifications(CoinSpecsSeedData.defaultSpecs)
        }
    }

    suspend fun getSpecificationById(specId: Int): CoinSpecificationEntity? =
        coinDao.getSpecificationById(specId)

    suspend fun crossReferenceSpecification(
        denomination: String,
        seriesName: String,
        yearText: String
    ): CoinSpecificationEntity? {
        ensureSpecificationsSeeded()
        val specs = coinDao.getAllSpecificationsOnce()
        val yearInt = Regex("\\b(1[789]\\d{2}|20\\d{2})\\b")
            .find(yearText)
            ?.groupValues
            ?.getOrNull(1)
            ?.toIntOrNull()

        val denomNorm = normalizeDenomination(denomination, seriesName)
        val seriesLower = seriesName.lowercase()

        val candidates = specs.filter { spec ->
            denomNorm == null || spec.denominationNormalized == denomNorm
        }

        val pool = candidates.ifEmpty { specs }

        return pool.maxByOrNull { spec ->
            var score = 0
            val specSeriesLower = spec.seriesName.lowercase()

            if (denomNorm != null && spec.denominationNormalized == denomNorm) {
                score += 40
            }
            if (yearInt != null && yearInt in spec.mintYearsStart..spec.mintYearsEnd) {
                score += 50
            }

            val seriesKeywords = listOf(
                "indian", "wheat", "steel", "memorial", "shield", "bicentennial",
                "buffalo", "wartime", "jefferson", "mercury", "roosevelt",
                "standing liberty", "washington", "state", "women",
                "walking liberty", "franklin", "kennedy", "morgan", "peace",
                "eisenhower", "susan b", "sacagawea", "native american", "presidential"
            )
            for (kw in seriesKeywords) {
                if (kw in seriesLower && kw in specSeriesLower) {
                    score += 35
                }
            }

            if (yearInt == 1943 && "steel" in seriesLower && "steel" in specSeriesLower) {
                score += 60
            }
            if (yearInt == 1982) {
                if ("zinc" in seriesLower && "zinc" in specSeriesLower) score += 25
                if ("bronze" in seriesLower && "bronze" in specSeriesLower) score += 25
            }
            if (yearInt != null && yearInt in 1965..1970 && "40%" in spec.composition && "kennedy" in seriesLower) {
                score += 30
            }
            if ("silver" in seriesLower && spec.silverContentPercent > 0.0) {
                score += 20
            }
            if ("clad" in seriesLower && spec.silverContentPercent == 0.0 && "clad" in spec.composition.lowercase()) {
                score += 20
            }

            score
        }?.takeIf { spec ->
            denomNorm == null || spec.denominationNormalized == denomNorm
        }
    }

    private fun normalizeDenomination(denomination: String, seriesName: String): String? {
        val combined = "$denomination $seriesName".lowercase()
        return when {
            "half dollar" in combined || "50 cent" in combined || "50¢" in combined || "0.50" in combined -> "half dollar"
            "quarter" in combined || "25 cent" in combined || "25¢" in combined || "0.25" in combined -> "quarter"
            "dime" in combined || "10 cent" in combined || "10¢" in combined || "0.10" in combined -> "dime"
            "nickel" in combined || "5 cent" in combined || "5¢" in combined || "0.05" in combined -> "nickel"
            "cent" in combined || "penny" in combined || "1¢" in combined || "0.01" in combined -> "cent"
            "dollar" in combined || "$1" in combined -> "dollar"
            else -> null
        }
    }

    suspend fun saveFindWithImages(
        find: SavedFindEntity,
        obverseBitmap: Bitmap?,
        reverseBitmap: Bitmap?
    ): Long = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "saved_coins").apply { mkdirs() }
        val stamp = System.currentTimeMillis()
        val obversePath = obverseBitmap?.let { bmp ->
            val file = File(dir, "obv_$stamp.jpg")
            FileOutputStream(file).use { out ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            file.absolutePath
        }
        val reversePath = reverseBitmap?.let { bmp ->
            val file = File(dir, "rev_$stamp.jpg")
            FileOutputStream(file).use { out ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            file.absolutePath
        }
        coinDao.insertSavedFind(
            find.copy(
                obverseImagePath = obversePath,
                reverseImagePath = reversePath
            )
        )
    }

    suspend fun updateNotes(findId: Long, notes: String) = coinDao.updateNotes(findId, notes)

    suspend fun updateHighInterest(findId: Long, isHighInterest: Boolean) =
        coinDao.updateHighInterest(findId, isHighInterest)

    suspend fun deleteSavedFind(find: SavedFindEntity) = withContext(Dispatchers.IO) {
        find.obverseImagePath?.let { runCatching { File(it).delete() } }
        find.reverseImagePath?.let { runCatching { File(it).delete() } }
        coinDao.deleteSavedFindById(find.id)
    }
}
