package com.example.imaging

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.media.ExifInterface
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class DetectedCoinCircle(
    val centerXNorm: Float,
    val centerYNorm: Float,
    val radiusNorm: Float,
    val edgeConfidence: Float
)

data class CoinCropSpec(
    val centerXNorm: Float = 0.5f,
    val centerYNorm: Float = 0.5f,
    val radiusNorm: Float = 0.44f,
    val applyContrastBoost: Boolean = true
)

data class ProcessedCoinImage(
    val rawBitmap: Bitmap,
    val processedBitmap: Bitmap,
    val detectedCircle: DetectedCoinCircle,
    val activeCropSpec: CoinCropSpec
)

object CoinImagePreprocessor {

    private const val MAX_DECODE_DIMENSION = 1600
    private const val MAX_AI_DIMENSION = 1024

    suspend fun preprocessFromUri(
        context: Context,
        uri: Uri,
        contrastBoost: Boolean = true
    ): ProcessedCoinImage? = withContext(Dispatchers.Default) {
        val raw = decodeOrientedBitmapFromUri(context, uri) ?: return@withContext null
        val detected = detectCoinCircle(raw)
        val cropSpec = if (detected.edgeConfidence >= 0.18f) {
            CoinCropSpec(
                centerXNorm = detected.centerXNorm,
                centerYNorm = detected.centerYNorm,
                radiusNorm = (detected.radiusNorm * 1.12f).coerceIn(0.14f, 0.49f),
                applyContrastBoost = contrastBoost
            )
        } else {
            CoinCropSpec(
                centerXNorm = 0.5f,
                centerYNorm = 0.5f,
                radiusNorm = 0.45f,
                applyContrastBoost = contrastBoost
            )
        }
        val processed = applyCropAndContrast(raw, cropSpec)
        ProcessedCoinImage(
            rawBitmap = raw,
            processedBitmap = processed,
            detectedCircle = detected,
            activeCropSpec = cropSpec
        )
    }

    suspend fun preprocessFromFile(
        file: File,
        contrastBoost: Boolean = true
    ): ProcessedCoinImage? = withContext(Dispatchers.Default) {
        val raw = decodeOrientedBitmapFromFile(file) ?: return@withContext null
        val detected = detectCoinCircle(raw)
        val cropSpec = if (detected.edgeConfidence >= 0.18f) {
            CoinCropSpec(
                centerXNorm = detected.centerXNorm,
                centerYNorm = detected.centerYNorm,
                radiusNorm = (detected.radiusNorm * 1.12f).coerceIn(0.14f, 0.49f),
                applyContrastBoost = contrastBoost
            )
        } else {
            CoinCropSpec(
                centerXNorm = 0.5f,
                centerYNorm = 0.5f,
                radiusNorm = 0.45f,
                applyContrastBoost = contrastBoost
            )
        }
        val processed = applyCropAndContrast(raw, cropSpec)
        ProcessedCoinImage(
            rawBitmap = raw,
            processedBitmap = processed,
            detectedCircle = detected,
            activeCropSpec = cropSpec
        )
    }

    suspend fun reprocessBitmap(
        rawBitmap: Bitmap,
        cropSpec: CoinCropSpec
    ): Bitmap = withContext(Dispatchers.Default) {
        applyCropAndContrast(rawBitmap, cropSpec)
    }

    /**
     * Detects the coin's circular rim using Sobel edge gradients and radial gradient voting
     * on a lightweight scaled luminance buffer. Pure Kotlin/Android Bitmap implementation.
     */
    fun detectCoinCircle(bitmap: Bitmap): DetectedCoinCircle {
        val targetSize = 144
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) {
            return DetectedCoinCircle(0.5f, 0.5f, 0.42f, 0f)
        }

        val scale = targetSize.toFloat() / max(w, h).toFloat()
        val sw = max(32, (w * scale).roundToInt())
        val sh = max(32, (h * scale).roundToInt())
        val small = Bitmap.createScaledBitmap(bitmap, sw, sh, true)

        val pixels = IntArray(sw * sh)
        small.getPixels(pixels, 0, sw, 0, 0, sw, sh)
        if (small != bitmap) small.recycle()

        val lum = FloatArray(sw * sh)
        for (i in pixels.indices) {
            val c = pixels[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            lum[i] = 0.299f * r + 0.587f * g + 0.114f * b
        }

        // Compute Sobel gradient components (gx, gy, mag)
        val gx = FloatArray(sw * sh)
        val gy = FloatArray(sw * sh)
        val mag = FloatArray(sw * sh)
        var maxMag = 1f
        for (y in 1 until sh - 1) {
            val rowOffset = y * sw
            for (x in 1 until sw - 1) {
                val tl = lum[(y - 1) * sw + (x - 1)]
                val tc = lum[(y - 1) * sw + x]
                val tr = lum[(y - 1) * sw + (x + 1)]
                val ml = lum[rowOffset + (x - 1)]
                val mr = lum[rowOffset + (x + 1)]
                val bl = lum[(y + 1) * sw + (x - 1)]
                val bc = lum[(y + 1) * sw + x]
                val br = lum[(y + 1) * sw + (x + 1)]

                val dx = (-tl + tr - 2f * ml + 2f * mr - bl + br)
                val dy = (-tl - 2f * tc - tr + bl + 2f * bc + br)
                val m = sqrt(dx * dx + dy * dy)
                val idx = rowOffset + x
                gx[idx] = dx
                gy[idx] = dy
                mag[idx] = m
                if (m > maxMag) maxMag = m
            }
        }

        val minDim = min(sw, sh).toFloat()
        val numAngles = 36
        val cosTable = FloatArray(numAngles) { i -> cos(2.0 * Math.PI * i / numAngles).toFloat() }
        val sinTable = FloatArray(numAngles) { i -> sin(2.0 * Math.PI * i / numAngles).toFloat() }

        var bestScore = -1f
        var bestCx = sw / 2f
        var bestCy = sh / 2f
        var bestR = minDim * 0.4f

        val cxCandidates = listOf(0.38f, 0.44f, 0.50f, 0.56f, 0.62f)
        val cyCandidates = listOf(0.38f, 0.44f, 0.50f, 0.56f, 0.62f)
        val rMin = (minDim * 0.22f).roundToInt()
        val rMax = (minDim * 0.47f).roundToInt()
        val rStep = max(2, (rMax - rMin) / 14)

        for (cxNorm in cxCandidates) {
            val cx = sw * cxNorm
            for (cyNorm in cyCandidates) {
                val cy = sh * cyNorm
                var r = rMin
                while (r <= rMax) {
                    var radialEdgeSum = 0f
                    var validPoints = 0
                    for (a in 0 until numAngles) {
                        val px = (cx + r * cosTable[a]).roundToInt()
                        val py = (cy + r * sinTable[a]).roundToInt()
                        if (px in 1 until sw - 1 && py in 1 until sh - 1) {
                            val idx = py * sw + px
                            // Check radial alignment of Sobel gradient with circle normal
                            val dot = abs(gx[idx] * cosTable[a] + gy[idx] * sinTable[a])
                            radialEdgeSum += dot / maxMag
                            validPoints++
                        }
                    }
                    if (validPoints >= 24) {
                        // Slight bias against tiny false inner rings by weighting by sqrt(r / minDim)
                        val avgEdge = radialEdgeSum / validPoints
                        val sizeBonus = 0.85f + 0.15f * (r / minDim)
                        val score = avgEdge * sizeBonus
                        if (score > bestScore) {
                            bestScore = score
                            bestCx = cx
                            bestCy = cy
                            bestR = r.toFloat()
                        }
                    }
                    r += rStep
                }
            }
        }

        // Normalize coordinates back to [0..1] of original bitmap
        val centerXNorm = (bestCx / sw.toFloat()).coerceIn(0.15f, 0.85f)
        val centerYNorm = (bestCy / sh.toFloat()).coerceIn(0.15f, 0.85f)
        val radiusNorm = (bestR / minDim).coerceIn(0.18f, 0.48f)

        return DetectedCoinCircle(
            centerXNorm = centerXNorm,
            centerYNorm = centerYNorm,
            radiusNorm = radiusNorm,
            edgeConfidence = bestScore.coerceIn(0f, 1f)
        )
    }

    fun applyCropAndContrast(source: Bitmap, cropSpec: CoinCropSpec): Bitmap {
        val w = source.width
        val h = source.height
        val minDim = min(w, h).toFloat()

        val halfSide = (cropSpec.radiusNorm * minDim).roundToInt().coerceAtLeast(32)
        val centerX = (cropSpec.centerXNorm * w).roundToInt()
        val centerY = (cropSpec.centerYNorm * h).roundToInt()

        val left = (centerX - halfSide).coerceIn(0, max(0, w - 64))
        val top = (centerY - halfSide).coerceIn(0, max(0, h - 64))
        val right = (centerX + halfSide).coerceIn(left + 32, w)
        val bottom = (centerY + halfSide).coerceIn(top + 32, h)

        val cropW = max(32, right - left)
        val cropH = max(32, bottom - top)

        val scale = if (max(cropW, cropH) > MAX_AI_DIMENSION) {
            MAX_AI_DIMENSION.toFloat() / max(cropW, cropH).toFloat()
        } else {
            1f
        }
        val outW = max(32, (cropW * scale).roundToInt())
        val outH = max(32, (cropH * scale).roundToInt())

        val output = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        if (cropSpec.applyContrastBoost) {
            // Balanced contrast boost (1.28x) + slight brightness lift so dates and mint marks pop
            val contrast = 1.28f
            val translate = (-0.5f * contrast + 0.5f) * 255f + 6f
            val matrix = ColorMatrix(
                floatArrayOf(
                    contrast, 0f, 0f, 0f, translate,
                    0f, contrast, 0f, 0f, translate,
                    0f, 0f, contrast, 0f, translate,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            paint.colorFilter = ColorMatrixColorFilter(matrix)
        }

        val srcRect = Rect(left, top, right, bottom)
        val dstRect = Rect(0, 0, outW, outH)
        canvas.drawBitmap(source, srcRect, dstRect, paint)
        return output
    }

    private fun decodeOrientedBitmapFromUri(context: Context, uri: Uri): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        } ?: return null

        val sampleSize = calculateInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, MAX_DECODE_DIMENSION)
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val bitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val rotationDegrees = context.contentResolver.openInputStream(uri)?.use { stream ->
            readExifRotation(ExifInterface(stream))
        } ?: 0f

        return rotateBitmapIfNeeded(bitmap, rotationDegrees)
    }

    private fun decodeOrientedBitmapFromFile(file: File): Bitmap? {
        if (!file.exists()) return null
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
        val sampleSize = calculateInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, MAX_DECODE_DIMENSION)
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val bitmap = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: return null
        val rotationDegrees = runCatching {
            readExifRotation(ExifInterface(file.absolutePath))
        }.getOrDefault(0f)
        return rotateBitmapIfNeeded(bitmap, rotationDegrees)
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var inSampleSize = 1
        if (width > maxDim || height > maxDim) {
            var halfW = width / 2
            var halfH = height / 2
            while (halfW / inSampleSize >= maxDim || halfH / inSampleSize >= maxDim) {
                inSampleSize *= 2
            }
        }
        return max(1, inSampleSize)
    }

    private fun readExifRotation(exif: ExifInterface): Float {
        return when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
    }

    private fun rotateBitmapIfNeeded(bitmap: Bitmap, degrees: Float): Bitmap {
        if (degrees == 0f) return bitmap
        val matrix = Matrix().apply { postRotate(degrees) }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated != bitmap) {
            bitmap.recycle()
        }
        return rotated
    }
}
