package com.ledgerai.personal

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs

internal enum class ReceiptQualityLevel { GOOD, LOW_LIGHT, LOW_RES, LOW_CONTRAST }

internal data class ReceiptImageQualityReport(
    val level: ReceiptQualityLevel,
    val width: Int,
    val height: Int,
    val meanLuma: Float,
    val edgeContrast: Float
)

internal data class ReceiptCropBounds(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f
) {
    val isFull: Boolean get() = left <= 0.01f && top <= 0.01f && right >= 0.99f && bottom >= 0.99f

    fun normalized(): ReceiptCropBounds {
        val l = left.coerceIn(0f, 0.85f)
        val t = top.coerceIn(0f, 0.85f)
        val r = right.coerceIn(l + 0.15f, 1f)
        val b = bottom.coerceIn(t + 0.15f, 1f)
        return ReceiptCropBounds(l, t, r, b)
    }

    companion object {
        val FULL = ReceiptCropBounds(0f, 0f, 1f, 1f)
        val RECEIPT_FRAME = ReceiptCropBounds(0.08f, 0.10f, 0.92f, 0.90f)
    }
}

internal object ReceiptImageQuality {
    fun assess(bitmap: Bitmap): ReceiptImageQualityReport {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) {
            return ReceiptImageQualityReport(ReceiptQualityLevel.LOW_RES, w, h, 0f, 0f)
        }
        val stepX = (w / 32).coerceAtLeast(1)
        val stepY = (h / 32).coerceAtLeast(1)
        var sumLuma = 0.0
        var sumDiff = 0.0
        var count = 0
        var prevLuma = -1.0

        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                val c = bitmap.getPixel(x, y)
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val b = c and 0xFF
                val luma = 0.299 * r + 0.587 * g + 0.114 * b
                sumLuma += luma
                if (prevLuma >= 0) sumDiff += abs(luma - prevLuma)
                prevLuma = luma
                count++
                x += stepX
            }
            prevLuma = -1.0
            y += stepY
        }

        val meanLuma = if (count > 0) (sumLuma / count).toFloat() else 0f
        val edgeContrast = if (count > 1) (sumDiff / (count - 1)).toFloat() else 0f

        val level = when {
            minOf(w, h) < 320 -> ReceiptQualityLevel.LOW_RES
            meanLuma < 52f -> ReceiptQualityLevel.LOW_LIGHT
            edgeContrast < 6.5f -> ReceiptQualityLevel.LOW_CONTRAST
            else -> ReceiptQualityLevel.GOOD
        }
        return ReceiptImageQualityReport(level, w, h, meanLuma, edgeContrast)
    }

    fun badgeLabel(report: ReceiptImageQualityReport): String = when (report.level) {
        ReceiptQualityLevel.GOOD -> v6Text("Foto jelas", "Clear photo")
        ReceiptQualityLevel.LOW_LIGHT -> v6Text("Agak gelap — cek angka", "Low light — check numbers")
        ReceiptQualityLevel.LOW_RES -> v6Text("Resolusi rendah — dekatkan kamera", "Low resolution — move closer")
        ReceiptQualityLevel.LOW_CONTRAST -> v6Text("Kontras rendah — rapikan fokus", "Soft contrast — check details")
    }
}

internal object ReceiptImageTransform {
    suspend fun loadPreviewBitmap(context: Context, uri: Uri, maxDim: Int = 1800): Bitmap? =
        withContext(Dispatchers.IO) {
            runCatching {
                if (Build.VERSION.SDK_INT >= 28) {
                    val src = ImageDecoder.createSource(context.contentResolver, uri)
                    ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                        val scale = (maxDim.toFloat() / maxOf(info.size.width, info.size.height)).coerceAtMost(1f)
                        decoder.setTargetSize(
                            (info.size.width * scale).toInt().coerceAtLeast(1),
                            (info.size.height * scale).toInt().coerceAtLeast(1)
                        )
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    }
                } else {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, BitmapFactory.Options().apply { inSampleSize = 2 })
                    }
                }
            }.getOrNull()
        }

    fun rotateAndCrop(bitmap: Bitmap, rotationDegrees: Int, crop: ReceiptCropBounds): Bitmap {
        val rot = ((rotationDegrees % 360) + 360) % 360
        val rotated = if (rot != 0) {
            val m = Matrix().apply { postRotate(rot.toFloat()) }
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, m, true)
        } else {
            bitmap
        }
        val norm = crop.normalized()
        if (norm.isFull) return rotated
        val x = (norm.left * rotated.width).toInt().coerceIn(0, rotated.width - 1)
        val y = (norm.top * rotated.height).toInt().coerceIn(0, rotated.height - 1)
        val w = ((norm.right - norm.left) * rotated.width).toInt().coerceIn(1, rotated.width - x)
        val h = ((norm.bottom - norm.top) * rotated.height).toInt().coerceIn(1, rotated.height - y)
        return try {
            Bitmap.createBitmap(rotated, x, y, w, h)
        } finally {
            if (rotated !== bitmap) rotated.recycle()
        }
    }

    suspend fun saveTransformed(
        context: Context,
        sourceUri: Uri,
        sourceBitmap: Bitmap,
        rotationDegrees: Int,
        crop: ReceiptCropBounds
    ): Uri = withContext(Dispatchers.IO) {
        val rot = ((rotationDegrees % 360) + 360) % 360
        if (rot == 0 && crop.normalized().isFull) return@withContext sourceUri
        val processed = rotateAndCrop(sourceBitmap, rot, crop)
        try {
            val folder = File(context.cacheDir, "receipts").apply { mkdirs() }
            val outFile = File(folder, "edit-${uid()}.jpg")
            FileOutputStream(outFile).use { out ->
                processed.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
            FileProvider.getUriForFile(context, "${context.packageName}.files", outFile)
        } finally {
            if (processed !== sourceBitmap) processed.recycle()
        }
    }
}
