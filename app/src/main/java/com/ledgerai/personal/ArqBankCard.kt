package com.ledgerai.personal

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.sin

enum class CardTextureStyle {
    GEOMETRIC_FACETS,
    GUILLOCHE_WAVES,
    BRUSHED_SHEEN,
    OBSIDIAN_DIAMOND
}

data class BankCardTheme(
    val id: String,
    val label: String,
    val badgeText: String,
    val startColor: Color,
    val endColor: Color,
    val accentColor: Color,
    val texture: CardTextureStyle,
    val lightInk: Boolean = startColor.luminance() < 0.42f && endColor.luminance() < 0.42f
) {
    val inkColor: Color get() = if (lightInk) Color(0xFFF6F6F2) else Color(0xFF141614)
    val mutedInkColor: Color get() = inkColor.copy(alpha = if (lightInk) 0.72f else 0.65f)
    val chipGold: Boolean get() = lightInk && id != "pearl_guilloche"
}

object BankCardCatalog {
    const val CUSTOM_PREFIX = "card:"

    val customStyles: List<BankCardTheme> = listOf(
        BankCardTheme("obsidian_gold", "Obsidian Gold", "ARQ", Color(0xFF1A1C16), Color(0xFF0D0E0B), Color(0xFFFBD102), CardTextureStyle.OBSIDIAN_DIAMOND, lightInk = true),
        BankCardTheme("tovio_teal", "Electric Teal", "ARQ", Color(0xFF28E2DA), Color(0xFF0FA8B8), Color(0xFFFFFFFF), CardTextureStyle.GEOMETRIC_FACETS, lightInk = false),
        BankCardTheme("royal_navy", "Royal Navy", "DEBIT", Color(0xFF164A8A), Color(0xFF0A244D), Color(0xFF60A5FA), CardTextureStyle.GEOMETRIC_FACETS, lightInk = true),
        BankCardTheme("midnight_carbon", "Midnight Carbon", "BLACK", Color(0xFF22252A), Color(0xFF0B0C0E), Color(0xFFD1D5DB), CardTextureStyle.BRUSHED_SHEEN, lightInk = true),
        BankCardTheme("pearl_guilloche", "Pearl Satin", "PEARL", Color(0xFFF4F5F7), Color(0xFFE2E6EC), Color(0xFF94A3B8), CardTextureStyle.GUILLOCHE_WAVES, lightInk = false),
        BankCardTheme("emerald_glass", "Emerald Glass", "ARQ", Color(0xFF0E6B58), Color(0xFF06382E), Color(0xFF5EC9A1), CardTextureStyle.GEOMETRIC_FACETS, lightInk = true),
        BankCardTheme("royal_violet", "Royal Violet", "ARQ", Color(0xFF7B3FE4), Color(0xFF4C1D95), Color(0xFFC4B5FD), CardTextureStyle.OBSIDIAN_DIAMOND, lightInk = true),
        BankCardTheme("sunset_amber", "Champagne Gold", "GOLD", Color(0xFFF3D56B), Color(0xFFD9A72A), Color(0xFF191A18), CardTextureStyle.GUILLOCHE_WAVES, lightInk = false),
        BankCardTheme("crimson_silk", "Crimson Silk", "ARQ", Color(0xFFD9384E), Color(0xFF88132B), Color(0xFFFDA4AF), CardTextureStyle.GUILLOCHE_WAVES, lightInk = true),
        BankCardTheme("ocean_wave", "Ocean Wave", "ARQ", Color(0xFF0D4E6D), Color(0xFF06293B), Color(0xFF38BDF8), CardTextureStyle.GUILLOCHE_WAVES, lightInk = true),
        BankCardTheme("graphite_matte", "Graphite Matte", "PRO", Color(0xFF4B5056), Color(0xFF282B30), Color(0xFFE5E7EB), CardTextureStyle.BRUSHED_SHEEN, lightInk = true),
        BankCardTheme("sky_frost", "Sky Metallic", "ARQ", Color(0xFF38BDF8), Color(0xFF0284C7), Color(0xFFE0F2FE), CardTextureStyle.GEOMETRIC_FACETS, lightInk = false)
    )

    val bankPresets: List<Pair<String, String>> = listOf(
        "BCA" to "Bank",
        "Mandiri" to "Bank",
        "BNI" to "Bank",
        "BRI" to "Bank",
        "BSI" to "Bank",
        "CIMB Niaga" to "Bank",
        "Bank Jago" to "Bank",
        "SeaBank" to "Bank",
        "Jenius" to "Bank",
        "blu" to "Bank",
        "Permata" to "Bank",
        "OCBC" to "Bank",
        "GoPay" to "E-wallet",
        "OVO" to "E-wallet",
        "DANA" to "E-wallet",
        "ShopeePay" to "E-wallet",
        "LinkAja" to "E-wallet",
        "Kredivo" to "Credit"
    )

    fun encodeCustomStyle(styleId: String): String =
        if (styleId.isBlank() || styleId == "auto") "" else "$CUSTOM_PREFIX$styleId"

    fun decodeCustomStyle(icon: String): String? =
        icon.takeIf { it.startsWith(CUSTOM_PREFIX) }?.removePrefix(CUSTOM_PREFIX)?.takeIf { it.isNotBlank() }

    fun customThemeById(styleId: String): BankCardTheme? =
        customStyles.firstOrNull { it.id == styleId }

    fun resolve(account: Account): BankCardTheme {
        decodeCustomStyle(account.icon)?.let { id ->
            customThemeById(id)?.let { return it }
        }
        val query = "${account.provider} ${account.name}".lowercase()
        return when {
            "bca" in query || "mybca" in query || "tahapan" in query ->
                BankCardTheme("bca", "BCA", "BCA", Color(0xFF0060AF), Color(0xFF003B73), Color(0xFF60A5FA), CardTextureStyle.GEOMETRIC_FACETS, lightInk = true)
            "mandiri" in query || "livin" in query ->
                BankCardTheme("mandiri", "Mandiri", "mandiri", Color(0xFF003D79), Color(0xFF002044), Color(0xFFF7B500), CardTextureStyle.BRUSHED_SHEEN, lightInk = true)
            "bni" in query || "wondr" in query ->
                BankCardTheme("bni", "BNI", "BNI", Color(0xFF005E6A), Color(0xFF00363E), Color(0xFFF15A22), CardTextureStyle.GEOMETRIC_FACETS, lightInk = true)
            "bri" in query || "brimo" in query ->
                BankCardTheme("bri", "BRI", "BRI", Color(0xFF00529C), Color(0xFF003160), Color(0xFFF37021), CardTextureStyle.GUILLOCHE_WAVES, lightInk = true)
            "bsi" in query || "syariah" in query ->
                BankCardTheme("bsi", "BSI", "BSI", Color(0xFF00A39D), Color(0xFF006562), Color(0xFFFBD102), CardTextureStyle.GUILLOCHE_WAVES, lightInk = true)
            "cimb" in query || "octo" in query ->
                BankCardTheme("cimb", "CIMB Niaga", "CIMB", Color(0xFF8A0A12), Color(0xFF470308), Color(0xFFF87171), CardTextureStyle.OBSIDIAN_DIAMOND, lightInk = true)
            "jago" in query ->
                BankCardTheme("jago", "Bank Jago", "Jago", Color(0xFFF6A623), Color(0xFFD97706), Color(0xFF4C1D95), CardTextureStyle.GEOMETRIC_FACETS, lightInk = false)
            "seabank" in query ->
                BankCardTheme("seabank", "SeaBank", "SeaBank", Color(0xFFFF6B00), Color(0xFFC94400), Color(0xFFFDE68A), CardTextureStyle.GEOMETRIC_FACETS, lightInk = true)
            "jenius" in query || "btpn" in query ->
                BankCardTheme("jenius", "Jenius", "Jenius", Color(0xFF00AEEF), Color(0xFF0077B6), Color(0xFFE0F2FE), CardTextureStyle.GEOMETRIC_FACETS, lightInk = true)
            "blu" in query ->
                BankCardTheme("blu", "blu by BCA", "blu", Color(0xFF00C2CB), Color(0xFF008391), Color(0xFFFFFFFF), CardTextureStyle.GUILLOCHE_WAVES, lightInk = false)
            "permata" in query ->
                BankCardTheme("permata", "Permata", "Permata", Color(0xFF007A3D), Color(0xFF004824), Color(0xFF86EFAC), CardTextureStyle.BRUSHED_SHEEN, lightInk = true)
            "ocbc" in query ->
                BankCardTheme("ocbc", "OCBC", "OCBC", Color(0xFFC8102E), Color(0xFF7D091B), Color(0xFFFECDD3), CardTextureStyle.BRUSHED_SHEEN, lightInk = true)
            "gopay" in query ->
                BankCardTheme("gopay", "GoPay", "gopay", Color(0xFF00AED6), Color(0xFF007A99), Color(0xFFE0F7FA), CardTextureStyle.GEOMETRIC_FACETS, lightInk = true)
            "ovo" in query ->
                BankCardTheme("ovo", "OVO", "OVO", Color(0xFF4C3494), Color(0xFF2B1A60), Color(0xFFC4B5FD), CardTextureStyle.OBSIDIAN_DIAMOND, lightInk = true)
            "dana" in query ->
                BankCardTheme("dana", "DANA", "DANA", Color(0xFF118EEA), Color(0xFF095EA0), Color(0xFFBAE6FD), CardTextureStyle.GEOMETRIC_FACETS, lightInk = true)
            "shopee" in query || "spay" in query ->
                BankCardTheme("shopeepay", "ShopeePay", "SPay", Color(0xFFEE4D2D), Color(0xFFB52D14), Color(0xFFFED7AA), CardTextureStyle.BRUSHED_SHEEN, lightInk = true)
            "linkaja" in query ->
                BankCardTheme("linkaja", "LinkAja", "LinkAja", Color(0xFFE31E25), Color(0xFF991116), Color(0xFFFECACA), CardTextureStyle.BRUSHED_SHEEN, lightInk = true)
            "kredivo" in query ->
                BankCardTheme("kredivo", "Kredivo", "Kredivo", Color(0xFF1B75BC), Color(0xFF0F4C81), Color(0xFFF97316), CardTextureStyle.GEOMETRIC_FACETS, lightInk = true)
            account.type == "Credit" ->
                BankCardTheme("credit_obsidian", "Credit", "CARD", Color(0xFF1E201B), Color(0xFF0D0E0B), Color(0xFFFBD102), CardTextureStyle.OBSIDIAN_DIAMOND, lightInk = true)
            account.type == "Savings" ->
                BankCardTheme("savings_champagne", "Savings", "SAVE", Color(0xFFE2D8B3), Color(0xFFC9BC89), Color(0xFF191A18), CardTextureStyle.GUILLOCHE_WAVES, lightInk = false)
            account.type == "Cash" ->
                BankCardTheme("cash_slate", "Cash", "CASH", Color(0xFF263832), Color(0xFF16221E), Color(0xFF5EC9A1), CardTextureStyle.BRUSHED_SHEEN, lightInk = true)
            account.type == "Investment" ->
                BankCardTheme("invest_graphite", "Invest", "INVEST", Color(0xFF25232E), Color(0xFF131218), Color(0xFFFBD102), CardTextureStyle.OBSIDIAN_DIAMOND, lightInk = true)
            else ->
                BankCardTheme("default_gold", "arq.", "ARQ", Color(0xFFEDE2BA), Color(0xFFD9C789), Color(0xFF191A18), CardTextureStyle.GEOMETRIC_FACETS, lightInk = false)
        }
    }
}

@Composable
fun ArqPhysicalBankCard(
    account: Account,
    balance: Long,
    hidden: Boolean,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val theme = remember(account.provider, account.name, account.type, account.icon) {
        BankCardCatalog.resolve(account)
    }
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(26.dp)
    val ink = theme.inkColor
    val mutedInk = theme.mutedInkColor
    val isEwallet = account.type == "E-wallet" || theme.id in setOf("gopay", "ovo", "dana", "shopeepay", "linkaja")
    val isCash = account.type == "Cash"

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(if (compact) Modifier.height(178.dp) else Modifier.height(216.dp))
            .then(if (onClick != null) Modifier.arqPressScale(interactionSource) else Modifier)
            .clip(shape)
            .then(
                if (onClick != null) Modifier.clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
                else Modifier
            ),
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(
            0.75.dp,
            Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = if (theme.lightInk) 0.24f else 0.55f),
                    Color.White.copy(alpha = 0.04f)
                )
            )
        )
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(listOf(theme.startColor, theme.endColor)))
        ) {
            BankCardTextureCanvas(theme = theme, modifier = Modifier.matchParentSize())

            Column(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 22.dp, vertical = 19.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top Row: Card type label + Bank / E-Wallet monogram badge
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = UiCopy.text(if (account.type == "Credit") account.loanKind else account.type).uppercase(),
                        fontSize = 10.sp,
                        letterSpacing = 1.2.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = mutedInk
                    )
                    Surface(
                        shape = CircleShape,
                        color = ink.copy(alpha = if (theme.lightInk) 0.14f else 0.10f),
                        border = BorderStroke(0.5.dp, ink.copy(alpha = 0.18f))
                    ) {
                        Text(
                            text = theme.badgeText,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp,
                            color = ink
                        )
                    }
                }

                // Middle Row: Realistic EMV Chip (or Wallet wave) + Balance
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (!isCash && !isEwallet) {
                        EmvChipVector(gold = theme.chipGold, modifier = Modifier.size(width = 40.dp, height = 30.dp))
                    } else {
                        Box(
                            Modifier
                                .size(34.dp)
                                .background(ink.copy(alpha = 0.14f), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (isEwallet) CoolIcons.Wallet else CoolIcons.Shield,
                                null,
                                Modifier.size(18.dp),
                                tint = ink
                            )
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        V6MoneyText(
                            visibleMoney(hidden, balance),
                            fontSize = if (compact) 25.sp else 28.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = ink
                        )
                        if (account.type == "Credit" && account.creditLimit > 0L) {
                            Text(
                                text = v6Text("Limit ", "Limit ") + visibleMoney(hidden, account.creditLimit),
                                fontSize = 10.sp,
                                color = mutedInk,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Bottom Row: Account holder / name + network circles emblem
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = account.name,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (account.provider.isNotBlank()) account.provider else "••••  ${account.id.takeLast(4).uppercase()}",
                            fontSize = 10.sp,
                            letterSpacing = 0.8.sp,
                            color = mutedInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    // Overlapping dual-circle network mark (subtle geometric card signature)
                    Box(Modifier.size(width = 34.dp, height = 22.dp), contentAlignment = Alignment.CenterEnd) {
                        Box(
                            Modifier
                                .offset(x = (-10).dp)
                                .size(19.dp)
                                .background(theme.accentColor.copy(alpha = 0.72f), CircleShape)
                        )
                        Box(
                            Modifier
                                .size(19.dp)
                                .background(ink.copy(alpha = 0.48f), CircleShape)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ArqNetWorthHeroCard(
    netWorth: Long,
    hidden: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = BankCardCatalog.customStyles.first()
    val shape = RoundedCornerShape(28.dp)
    val ink = theme.inkColor
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = modifier.fillMaxWidth().arqPressScale(interactionSource),
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(
            0.8.dp,
            Brush.linearGradient(
                listOf(
                    Color(0xFFFBD102).copy(alpha = 0.45f),
                    Color.White.copy(alpha = 0.08f)
                )
            )
        )
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(listOf(Color(0xFF1D1F18), Color(0xFF0E0F0C))))
        ) {
            BankCardTextureCanvas(theme = theme, modifier = Modifier.matchParentSize())
            Column(
                Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "TOTAL NET WORTH",
                        Modifier.weight(1f),
                        fontSize = 11.sp,
                        letterSpacing = 1.1.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFFBD102)
                    )
                    Icon(CoolIcons.Wallet, null, tint = Color(0xFFFBD102))
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        v6Text("Kekayaan bersih tercatat", "Recorded net worth"),
                        fontSize = 12.sp,
                        color = ink.copy(alpha = 0.72f)
                    )
                    V6MoneyText(
                        visibleMoney(hidden, netWorth),
                        fontSize = 32.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = ink
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        v6Text("Berdasarkan catatan rekening & utang", "Based on recorded accounts & debt"),
                        Modifier.weight(1f),
                        fontSize = 10.sp,
                        color = ink.copy(alpha = 0.65f)
                    )
                    Icon(CoolIcons.Outgoing, null, tint = Color(0xFFFBD102), modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun BankCardTextureCanvas(theme: BankCardTheme, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val highlight = if (theme.lightInk) Color.White else Color.Black
        when (theme.texture) {
            CardTextureStyle.GEOMETRIC_FACETS -> {
                val p1 = Path().apply {
                    moveTo(w * 0.48f, 0f)
                    lineTo(w, 0f)
                    lineTo(w, h)
                    lineTo(w * 0.28f, h)
                    close()
                }
                drawPath(p1, highlight.copy(alpha = 0.08f))
                val p2 = Path().apply {
                    moveTo(w * 0.65f, h * 0.42f)
                    lineTo(w * 0.94f, h * 0.42f)
                    lineTo(w * 0.78f, h)
                    lineTo(w * 0.48f, h)
                    close()
                }
                drawPath(p2, theme.accentColor.copy(alpha = 0.14f))
            }
            CardTextureStyle.GUILLOCHE_WAVES -> {
                for (wave in 0..7) {
                    val path = Path()
                    val yBase = h * (0.25f + wave * 0.09f)
                    path.moveTo(0f, yBase)
                    var x = 0f
                    while (x <= w) {
                        val y = yBase + sin((x / w) * 6.28f + wave * 0.6f) * (h * 0.06f)
                        path.lineTo(x, y)
                        x += 18f
                    }
                    drawPath(
                        path,
                        highlight.copy(alpha = 0.09f),
                        style = Stroke(width = 1.2f, cap = StrokeCap.Round)
                    )
                }
            }
            CardTextureStyle.BRUSHED_SHEEN -> {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(theme.accentColor.copy(alpha = 0.22f), Color.Transparent),
                        center = Offset(w * 0.85f, h * 0.15f),
                        radius = w * 0.75f
                    )
                )
            }
            CardTextureStyle.OBSIDIAN_DIAMOND -> {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(theme.accentColor.copy(alpha = 0.16f), Color.Transparent),
                        center = Offset(w * 0.88f, h * 0.12f),
                        radius = w * 0.65f
                    )
                )
                val step = w * 0.14f
                var sx = -h
                while (sx < w + h) {
                    drawLine(
                        color = highlight.copy(alpha = 0.05f),
                        start = Offset(sx, h),
                        end = Offset(sx + h * 0.75f, 0f),
                        strokeWidth = 1f
                    )
                    sx += step
                }
            }
        }
    }
}

@Composable
private fun EmvChipVector(gold: Boolean, modifier: Modifier = Modifier) {
    val base = if (gold) Color(0xFFE7C766) else Color(0xFFD5DCE2)
    val dark = if (gold) Color(0xFFB5902E) else Color(0xFF94A3B8)
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawRoundRect(
            brush = Brush.linearGradient(listOf(base, dark)),
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
        )
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.28f),
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
            style = Stroke(width = 1f)
        )
        val lineColor = Color.Black.copy(alpha = 0.26f)
        drawLine(lineColor, Offset(w * 0.34f, 0f), Offset(w * 0.34f, h), strokeWidth = 1f)
        drawLine(lineColor, Offset(w * 0.66f, 0f), Offset(w * 0.66f, h), strokeWidth = 1f)
        drawLine(lineColor, Offset(0f, h * 0.36f), Offset(w * 0.34f, h * 0.36f), strokeWidth = 1f)
        drawLine(lineColor, Offset(0f, h * 0.64f), Offset(w * 0.34f, h * 0.64f), strokeWidth = 1f)
        drawLine(lineColor, Offset(w * 0.66f, h * 0.36f), Offset(w, h * 0.36f), strokeWidth = 1f)
        drawLine(lineColor, Offset(w * 0.66f, h * 0.64f), Offset(w, h * 0.64f), strokeWidth = 1f)
        drawRoundRect(
            color = lineColor,
            topLeft = Offset(w * 0.34f, h * 0.28f),
            size = Size(w * 0.32f, h * 0.44f),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
            style = Stroke(width = 1f)
        )
    }
}
