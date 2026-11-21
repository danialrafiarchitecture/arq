package com.ledgerai.personal

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object ReceiptInput {
    suspend fun imageBytes(context: Context, uri: Uri): ByteArray = withContext(Dispatchers.IO) {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val scale = 1600f / maxOf(info.size.width, info.size.height)
            if (scale < 1) {
                decoder.setTargetSize(
                    (info.size.width * scale).toInt().coerceAtLeast(1),
                    (info.size.height * scale).toInt().coerceAtLeast(1)
                )
            }
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
        try {
            ByteArrayOutputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
                out.toByteArray()
            }
        } finally {
            bitmap.recycle()
        }
    }

    suspend fun ocr(context: Context, uri: Uri): String = ocrBytes(imageBytes(context, uri))

    suspend fun ocrBytes(bytes: ByteArray): String = withContext(Dispatchers.Default + NonCancellable) {
        val bitmap = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: error("Image unreadable")
        // ML Kit owns the bitmap until its task completes, even if the UI is dismissed.
        try {
            fun score(text: String) =
                Regex("(?i)total|subtotal|tunai|tanggal|cash|change|qris|lunas|harga|belanja").findAll(text).count() * 30 +
                    Regex("\\d[\\d.,]{3,}").findAll(text).count() * 5 +
                    text.length.coerceAtMost(500) / 20

            var best = ocr(bitmap)
            var highest = score(best)
            if (highest < 70) {
                for (rotation in listOf(90, 180, 270)) {
                    val candidate = ocr(bitmap, rotation)
                    val value = score(candidate)
                    if (value > highest) {
                        best = candidate
                        highest = value
                    }
                }
            }
            best
        } finally {
            bitmap.recycle()
        }
    }

    suspend fun ocr(bitmap: Bitmap, rotation: Int = 0): String = suspendCancellableCoroutine { continuation ->
        val recognizer = com.google.mlkit.vision.text.TextRecognition.getClient(
            com.google.mlkit.vision.text.latin.TextRecognizerOptions.DEFAULT_OPTIONS
        )
        recognizer.process(com.google.mlkit.vision.common.InputImage.fromBitmap(bitmap, rotation))
            .addOnSuccessListener { result ->
                if (continuation.isActive) continuation.resume(orderReceiptLines(result))
            }
            .addOnFailureListener { if (continuation.isActive) continuation.resumeWithException(it) }
            .addOnCompleteListener { recognizer.close() }
    }

    /** Reconstructs physical left-to-right receipt rows so item labels and right-aligned amounts stay together. */
    private fun orderReceiptLines(result: com.google.mlkit.vision.text.Text): String {
        val lines = result.textBlocks.flatMap { it.lines }
        if (lines.isEmpty()) return result.text
        val items = lines.mapNotNull { line ->
            val box = line.boundingBox
            val txt = line.text.trim()
            if (txt.isBlank()) null else Triple(box?.centerY() ?: 0, box?.left ?: 0, (box?.height() ?: 24).coerceAtLeast(12) to txt)
        }.sortedWith(compareBy<Triple<Int, Int, Pair<Int, String>>> { it.first }.thenBy { it.second })

        if (items.isEmpty()) return result.text
        val groupedRows = mutableListOf<MutableList<Pair<Int, String>>>()
        var currentAnchorY = items.first().first
        var currentTol = (items.first().third.first * 0.48f).toInt().coerceIn(8, 28)
        for ((cy, left, hTxt) in items) {
            if (groupedRows.isEmpty() || kotlin.math.abs(cy - currentAnchorY) > currentTol) {
                groupedRows += mutableListOf(left to hTxt.second)
                currentAnchorY = cy
                currentTol = (hTxt.first * 0.48f).toInt().coerceIn(8, 28)
            } else {
                groupedRows.last() += left to hTxt.second
            }
        }
        return groupedRows.joinToString("\n") { row ->
            row.sortedBy { it.first }.joinToString("  ") { it.second }
        }
    }

    fun wav(pcm: ByteArray): ByteArray {
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray()).putInt(pcm.size + 36).put("WAVEfmt ".toByteArray())
            .putInt(16).putShort(1).putShort(1).putInt(16000).putInt(32000).putShort(2).putShort(16)
            .put("data".toByteArray()).putInt(pcm.size)
        return header.array() + pcm
    }
}
