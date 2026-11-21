package com.ledgerai.personal

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/**
 * Interactive local photo review gate before OCR/local AI: supports 90° rotation,
 * framing crop presets, optical quality check, and optional offline OCR text verification.
 */
@Composable
fun V6ReceiptPhotoReview(
    uri: Uri,
    retake: () -> Unit,
    usePhoto: () -> Unit,
    onUseProcessed: ((Uri, String?) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loaded by remember(uri) { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var rotation by remember(uri) { mutableIntStateOf(0) }
    var crop by remember(uri) { mutableStateOf(ReceiptCropBounds.FULL) }
    var ocrOpen by remember(uri) { mutableStateOf(false) }
    var ocrBusy by remember(uri) { mutableStateOf(false) }
    var ocrText by remember(uri) { mutableStateOf<String?>(null) }
    var ocrError by remember(uri) { mutableStateOf("") }

    val sourceBitmap by produceState<Bitmap?>(null, uri) {
        value = ReceiptImageTransform.loadPreviewBitmap(context, uri)
        loaded = true
    }

    val displayedBitmap = remember(sourceBitmap, rotation, crop) {
        sourceBitmap?.let { ReceiptImageTransform.rotateAndCrop(it, rotation, crop) }
    }

    DisposableEffect(displayedBitmap, sourceBitmap) {
        onDispose {
            if (displayedBitmap != null && displayedBitmap !== sourceBitmap) {
                displayedBitmap.recycle()
            }
        }
    }

    val quality = remember(displayedBitmap) {
        displayedBitmap?.let { ReceiptImageQuality.assess(it) }
    }

    Form(
        v6Text("Periksa foto", "Review photo"),
        retake,
        fullScreen = true,
        footer = {
            Button(
                onClick = {
                    val base = sourceBitmap ?: return@Button
                    if (onUseProcessed == null && rotation == 0 && crop.isFull) {
                        usePhoto()
                        return@Button
                    }
                    saving = true
                    scope.launch {
                        try {
                            val finalUri = ReceiptImageTransform.saveTransformed(context, uri, base, rotation, crop)
                            if (finalUri != uri) TemporaryMedia.deleteCapture(context, uri)
                            if (onUseProcessed != null) onUseProcessed(finalUri, ocrText?.takeIf { it.isNotBlank() })
                            else usePhoto()
                        } finally {
                            saving = false
                        }
                    }
                },
                Modifier.fillMaxWidth().height(52.dp),
                enabled = displayedBitmap != null && !saving,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.onBackground,
                    contentColor = MaterialTheme.colorScheme.background
                )
            ) {
                Text(v6Text(if (saving) "Memproses…" else "Gunakan foto", if (saving) "Preparing…" else "Use photo"), fontSize = 12.sp)
            }
            TextButton(retake, Modifier.fillMaxWidth(), enabled = !saving) {
                Text(v6Text("Ambil ulang", "Retake"), fontSize = 12.sp)
            }
        }
    ) {
        val active = displayedBitmap
        if (active != null) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 220.dp, max = 380.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f), RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    active.asImageBitmap(),
                    v6Text("Foto struk yang akan dibaca", "Receipt photo to analyze"),
                    Modifier.fillMaxWidth().heightIn(min = 220.dp, max = 380.dp).padding(6.dp),
                    contentScale = ContentScale.Fit
                )
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                quality?.let { q ->
                    val dark = MaterialTheme.colorScheme.background == Color.Black
                    val tint = when (q.level) {
                        ReceiptQualityLevel.GOOD -> if (dark) Mint else MaterialTheme.colorScheme.secondary
                        ReceiptQualityLevel.LOW_LIGHT, ReceiptQualityLevel.LOW_CONTRAST -> Lavender
                        ReceiptQualityLevel.LOW_RES -> if (dark) Coral else MaterialTheme.colorScheme.error
                    }
                    Surface(shape = CircleShape, color = tint.copy(alpha = 0.14f)) {
                        Text(
                            ReceiptImageQuality.badgeLabel(q),
                            Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = tint
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                OutlinedButton(
                    onClick = { rotation = (rotation + 90) % 360; ocrText = null },
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(v6Text("Putar 90°", "Rotate 90°"), fontSize = 11.sp)
                }
                OutlinedButton(
                    onClick = {
                        crop = if (crop.isFull) ReceiptCropBounds.RECEIPT_FRAME else ReceiptCropBounds.FULL
                        ocrText = null
                    },
                    shape = CircleShape,
                    border = BorderStroke(
                        1.dp,
                        if (!crop.isFull) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        if (crop.isFull) v6Text("Potong tepi", "Trim edges") else v6Text("Penuh", "Full frame"),
                        fontSize = 11.sp
                    )
                }
            }
            TextButton(
                onClick = {
                    if (!ocrOpen && ocrText == null && !ocrBusy) {
                        ocrOpen = true
                        ocrBusy = true
                        ocrError = ""
                        scope.launch {
                            runCatching { ReceiptInput.ocr(active, 0) }
                                .onSuccess { ocrText = it }
                                .onFailure { ocrError = v6Text("Teks belum terbaca dari foto ini.", "No text could be read from this image.") }
                            ocrBusy = false
                        }
                    } else {
                        ocrOpen = !ocrOpen
                    }
                },
                enabled = !ocrBusy
            ) {
                Text(
                    if (ocrOpen) v6Text("Sembunyikan teks OCR", "Hide OCR preview")
                    else v6Text("Periksa teks OCR sebelum kirim", "Preview & edit OCR text"),
                    fontSize = 11.sp
                )
            }
            if (ocrOpen) {
                if (ocrBusy) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text(v6Text("Membaca teks struk secara offline…", "Reading receipt text offline…"), fontSize = 11.sp)
                    }
                } else {
                    if (ocrError.isNotBlank()) InlineValidationMessage(ocrError)
                    Field(
                        label = v6Text("Teks terbaca (opsional untuk koreksi)", "Extracted text (optional edit)"),
                        value = ocrText.orEmpty(),
                        onChange = { ocrText = it.take(3000) },
                        single = false
                    )
                }
            }
        } else if (loaded) {
            InlineValidationMessage(v6Text("Foto tidak bisa dibuka. Pilih foto lain atau ambil ulang.", "This photo could not be opened. Choose another image or retake it."))
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CircularProgressIndicator(Modifier.size(24.dp))
                Text(v6Text("Membuka foto…", "Opening photo…"), fontSize = 11.sp)
            }
        }
        Text(
            v6Text("Pastikan nominal, merchant, dan tanggal terbaca sebelum dianalisis.", "Check that the amount, merchant and date are readable before analysis."),
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
