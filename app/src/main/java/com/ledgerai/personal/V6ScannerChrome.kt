package com.ledgerai.personal

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

/** V6 scanner chrome. A real camera preview lives underneath; no prototype receipt is rendered. */
@Composable
internal fun V6ScannerChrome(
    permitted: Boolean,
    taking: Boolean,
    error: String,
    flash: Boolean,
    back: () -> Unit,
    toggleFlash: () -> Unit,
    gallery: () -> Unit,
    capture: () -> Unit,
    scan: Float,
    focusPoint: Offset? = null,
    onRetryPermission: (() -> Unit)? = null
) {
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(160.dp)
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = .85f), Color.Transparent)))
        )
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(260.dp)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
        )
        focusPoint?.let { pt ->
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(
                    color = Lavender,
                    radius = 28.dp.toPx(),
                    center = pt,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.8.dp.toPx())
                )
            }
        }
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 24.dp, vertical = 18.dp)
        ) {
            val compact = maxHeight < 600.dp
            val topReach = (maxHeight * .10f).coerceIn(36.dp, 88.dp)
            val bottomReach = (maxHeight * .12f).coerceIn(40.dp, 100.dp)
            val frameHeight = (maxHeight - topReach - bottomReach - 222.dp).coerceIn(160.dp, 480.dp)
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                if (!compact) Spacer(Modifier.height(topReach))
                Row(Modifier.fillMaxWidth().testTag("scanner-toolbar"), verticalAlignment = Alignment.CenterVertically) {
                    ScannerIcon(CoolIcons.Back, UiCopy.key(R.string.ui_close_camera_6a8adc94), true, back)
                    Text(
                        UiCopy.key(R.string.ui_scan_receipt_13ea7e52),
                        Modifier.weight(1f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    ScannerIcon(
                        CoolIcons.Sun,
                        UiCopy.key(if (flash) R.string.aiux_flashlight_off else R.string.aiux_flashlight_on),
                        permitted && !taking,
                        toggleFlash,
                        if (flash) Lavender else Color.White
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    v6Text("Posisikan struk di dalam bingkai · ketuk untuk fokus", "Frame the receipt · tap preview to focus"),
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    color = Color(0xFFD0D1CB)
                )
                if (error.isNotBlank()) {
                    Text(UiCopy.text(error), fontSize = 11.sp, lineHeight = 16.sp, color = Coral)
                    if (!permitted && onRetryPermission != null) {
                        TextButton(onRetryPermission) {
                            Text(v6Text("Minta izin kamera lagi", "Allow camera permission"), color = Lavender, fontSize = 11.sp)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                if (compact) {
                    Row(
                        Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ScannerFrame(Modifier.weight(1f).fillMaxHeight(), scan)
                        Column(
                            Modifier.width(80.dp).testTag("scanner-actions"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            ScannerShutter(permitted && !taking, taking, capture)
                            ScannerIcon(CoolIcons.Image, UiCopy.key(R.string.ui_choose_image_346eea72), !taking, gallery)
                        }
                    }
                } else {
                    ScannerFrame(Modifier.fillMaxWidth().height(frameHeight).padding(horizontal = 8.dp), scan)
                    Spacer(Modifier.weight(1f))
                    Column(
                        Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 12.dp).testTag("scanner-actions"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        Text(v6Text("Struk & bukti transaksi", "Receipt & slip"), fontSize = 11.sp, color = Color(0xFFD0D1CB))
                        Row(
                            Modifier.fillMaxWidth().height(76.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            ScannerIcon(CoolIcons.Image, UiCopy.key(R.string.ui_choose_image_346eea72), !taking, gallery)
                            ScannerShutter(permitted && !taking, taking, capture)
                            Spacer(Modifier.size(46.dp))
                        }
                    }
                    Spacer(Modifier.height(bottomReach))
                }
            }
        }
    }
}

@Composable
private fun ScannerFrame(modifier: Modifier, scan: Float) {
    Box(modifier.testTag("scanner-viewfinder").border(1.dp, Color.White.copy(alpha = .24f), RoundedCornerShape(20.dp))) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 2.5.dp.toPx()
            val len = 22.dp.toPx()
            val inset = 2.dp.toPx()
            val w = size.width - inset
            val h = size.height - inset
            val cap = StrokeCap.Round
            // Four crisp V6 saffron corner brackets
            drawLine(Lavender, Offset(inset, inset + len), Offset(inset, inset), stroke, cap)
            drawLine(Lavender, Offset(inset, inset), Offset(inset + len, inset), stroke, cap)
            drawLine(Lavender, Offset(w - len, inset), Offset(w, inset), stroke, cap)
            drawLine(Lavender, Offset(w, inset), Offset(w, inset + len), stroke, cap)
            drawLine(Lavender, Offset(inset, h - len), Offset(inset, h), stroke, cap)
            drawLine(Lavender, Offset(inset, h), Offset(inset + len, h), stroke, cap)
            drawLine(Lavender, Offset(w - len, h), Offset(w, h), stroke, cap)
            drawLine(Lavender, Offset(w, h - len), Offset(w, h), stroke, cap)
        }
        Box(
            Modifier.fillMaxWidth().fillMaxHeight(scan.coerceIn(.05f, .95f)).padding(horizontal = 12.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            Box(Modifier.fillMaxWidth().height(2.dp).background(Brush.verticalGradient(listOf(Color.Transparent, Lavender.copy(alpha = .5f)))))
        }
    }
}

@Composable
private fun ScannerIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean,
    click: () -> Unit,
    ink: Color = Color.White
) {
    IconButton(click, Modifier.size(46.dp), enabled = enabled) {
        Surface(Modifier.size(32.dp), shape = CircleShape, color = Color(0xCC272B23)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, label, Modifier.size(18.dp), tint = if (enabled) ink else ink.copy(alpha = .4f))
            }
        }
    }
}

@Composable
private fun ScannerShutter(enabled: Boolean, taking: Boolean, capture: () -> Unit) {
    Surface(
        onClick = capture,
        enabled = enabled,
        modifier = Modifier
            .size(68.dp)
            .testTag("receipt-shutter")
            .semantics { contentDescription = UiCopy.key(R.string.ui_capture_receipt_ae74ddd9) },
        shape = CircleShape,
        color = Color.Transparent,
        border = BorderStroke(1.5.dp, if (enabled) Color.White else Color.White.copy(alpha = .4f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (taking) CircularProgressIndicator(Modifier.size(24.dp), color = Color.White, strokeWidth = 2.dp)
            else Box(Modifier.size(54.dp).background(Color.White.copy(alpha = .06f), CircleShape))
        }
    }
}
