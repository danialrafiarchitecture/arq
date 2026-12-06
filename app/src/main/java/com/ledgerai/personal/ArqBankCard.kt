package com.ledgerai.personal

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.PI
import kotlin.math.sin

enum class CardTextureStyle {
    GEOMETRIC_FACETS,
    GUILLOCHE_WAVES,
    BRUSHED_SHEEN,
    OBSIDIAN_DIAMOND
}

enum class CardNetwork(val id: String, val labelId: String, val labelEn: String) {
    NONE("none", "Tanpa logo", "No logo"),
    VISA("visa", "Visa", "Visa"),
    MASTERCARD("mastercard", "Mastercard", "Mastercard"),
    GPN("gpn", "GPN", "GPN")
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
    const val NETWORK_PREFIX = "net:"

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

    fun encodeCardMeta(styleId: String, network: CardNetwork): String {
        val stylePart = encodeCustomStyle(styleId)
        val networkPart = if (network == CardNetwork.NONE) "" else "$NETWORK_PREFIX${network.id}"
        return listOf(stylePart, networkPart).filter { it.isNotBlank() }.joinToString("|")
    }

    fun decodeCustomStyle(icon: String): String? =
        icon.split('|')
            .firstOrNull { it.startsWith(CUSTOM_PREFIX) }
            ?.removePrefix(CUSTOM_PREFIX)
            ?.takeIf { it.isNotBlank() }

    fun decodeNetwork(icon: String): CardNetwork {
        val raw = icon.split('|')
            .firstOrNull { it.startsWith(NETWORK_PREFIX) }
            ?.removePrefix(NETWORK_PREFIX)
            ?.lowercase()
            ?: return CardNetwork.NONE
        return CardNetwork.entries.firstOrNull { it.id == raw } ?: CardNetwork.NONE
    }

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

private data class CardSheenState(
    val sweep: Float,
    val drift: Float
)

@Composable
private fun rememberCardSheenState(): CardSheenState {
    val owner = LocalLifecycleOwner.current
    var resumed by remember(owner) {
        mutableStateOf(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, _ ->
            resumed = owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    val reduceMotion = LocalV6ReduceMotion.current
    if (!resumed || reduceMotion) {
        return CardSheenState(sweep = -1f, drift = 0.5f)
    }
    val transition = rememberInfiniteTransition(label = "card live sheen")
    val sweep by transition.animateFloat(
        initialValue = -0.40f,
        targetValue = 1.40f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "diagonal metallic sweep"
    )
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 8600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ambient radial drift"
    )
    return CardSheenState(sweep = sweep, drift = drift)
}

@Composable
private fun CardLiveSheenLayer(
    theme: BankCardTheme,
    sheen: CardSheenState,
    modifier: Modifier = Modifier
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val specular = Color.White

        // Gentle ambient radial highlight drift
        val ambientAlpha = if (theme.lightInk) 0.08f else 0.10f
        val driftX = w * (0.24f + 0.54f * sheen.drift)
        val driftY = h * (0.16f + 0.18f * sin(sheen.drift * PI).toFloat())
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(specular.copy(alpha = ambientAlpha), Color.Transparent),
                center = Offset(driftX, driftY),
                radius = w * 0.72f
            )
        )

        // Slow diagonal metallic light sweep ribbon across surface
        if (sheen.sweep in -0.39f..1.39f) {
            val ribbonAlpha = if (theme.lightInk) 0.085f else 0.105f
            val bandHalf = w * 0.20f
            val cx = w * sheen.sweep
            val skew = h * 0.38f
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        specular.copy(alpha = ribbonAlpha * 0.42f),
                        specular.copy(alpha = ribbonAlpha),
                        specular.copy(alpha = ribbonAlpha * 0.42f),
                        Color.Transparent
                    ),
                    start = Offset(cx - bandHalf, 0f),
                    end = Offset(cx + bandHalf + skew, h)
                )
            )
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
    val network = remember(account.icon) {
        BankCardCatalog.decodeNetwork(account.icon)
    }
    val sheen = rememberCardSheenState()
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
            CardLiveSheenLayer(theme = theme, sheen = sheen, modifier = Modifier.matchParentSize())

            Column(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 22.dp, vertical = 19.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top Row: Card type label + Vector Bank / E-Wallet brand mark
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
                    BankBrandMark(theme = theme)
                }

                // Middle Row: Realistic EMV Chip (or Wallet wave) + Balance
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (!isCash && !isEwallet) {
                        EmvChipVector(
                            gold = theme.chipGold,
                            sweepPhase = sheen.sweep,
                            modifier = Modifier.size(width = 40.dp, height = 30.dp)
                        )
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

                // Bottom Row: Account holder / name + selectable card network emblem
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
                    CardNetworkMark(network = network, ink = ink)
                }
            }
        }
    }
}

@Composable
fun BankBrandMark(theme: BankCardTheme, modifier: Modifier = Modifier) {
    val ink = theme.inkColor
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        when (theme.id) {
            "bca" -> {
                Canvas(Modifier.size(width = 22.dp, height = 16.dp)) {
                    val w = size.width
                    val h = size.height
                    val wing = Path().apply {
                        moveTo(w * 0.08f, h * 0.78f)
                        cubicTo(w * 0.30f, h * 0.28f, w * 0.62f, h * 0.14f, w * 0.92f, h * 0.24f)
                        cubicTo(w * 0.66f, h * 0.32f, w * 0.46f, h * 0.54f, w * 0.34f, h * 0.84f)
                        close()
                    }
                    drawPath(wing, Color.White)
                    val innerArc = Path().apply {
                        moveTo(w * 0.26f, h * 0.86f)
                        cubicTo(w * 0.44f, h * 0.48f, w * 0.70f, h * 0.42f, w * 0.94f, h * 0.52f)
                        cubicTo(w * 0.72f, h * 0.58f, w * 0.54f, h * 0.68f, w * 0.44f, h * 0.90f)
                        close()
                    }
                    drawPath(innerArc, Color(0xFF93C5FD))
                }
                Text(
                    text = "BCA",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontStyle = FontStyle.Italic,
                    letterSpacing = 0.4.sp,
                    color = ink,
                    maxLines = 1,
                    softWrap = false
                )
            }
            "mandiri" -> {
                Column(horizontalAlignment = Alignment.End) {
                    Canvas(Modifier.size(width = 48.dp, height = 6.dp)) {
                        val w = size.width
                        val h = size.height
                        val ribbon = Path().apply {
                            moveTo(0f, h * 0.85f)
                            cubicTo(w * 0.28f, h * 0.10f, w * 0.66f, h * 0.05f, w, h * 0.72f)
                            cubicTo(w * 0.66f, h * 0.42f, w * 0.32f, h * 0.48f, 0f, h * 0.85f)
                            close()
                        }
                        drawPath(ribbon, Color(0xFFF7B500))
                    }
                    Text(
                        text = "mandiri",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4).sp,
                        color = ink,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            "bni" -> {
                Canvas(Modifier.size(width = 16.dp, height = 16.dp)) {
                    val w = size.width
                    val h = size.height
                    val slash = Path().apply {
                        moveTo(w * 0.10f, h * 0.88f)
                        lineTo(w * 0.54f, h * 0.12f)
                        lineTo(w * 0.90f, h * 0.12f)
                        lineTo(w * 0.46f, h * 0.88f)
                        close()
                    }
                    drawPath(slash, Color(0xFFF15A22))
                    drawCircle(Color(0xFF5EEAD4), radius = w * 0.16f, center = Offset(w * 0.80f, h * 0.74f))
                }
                Text(
                    text = "BNI",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.6.sp,
                    color = ink,
                    maxLines = 1,
                    softWrap = false
                )
            }
            "bri" -> {
                Canvas(Modifier.size(width = 20.dp, height = 16.dp)) {
                    val w = size.width
                    val h = size.height
                    drawRoundRect(
                        color = Color(0xFF93C5FD),
                        topLeft = Offset(0f, h * 0.18f),
                        size = Size(w * 0.56f, h * 0.70f),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                        style = Stroke(width = 1.8.dp.toPx())
                    )
                    drawRoundRect(
                        color = Color(0xFFF37021),
                        topLeft = Offset(w * 0.40f, h * 0.08f),
                        size = Size(w * 0.56f, h * 0.70f),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                        style = Stroke(width = 1.8.dp.toPx())
                    )
                }
                Text(
                    text = "BRI",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.6.sp,
                    color = ink,
                    maxLines = 1,
                    softWrap = false
                )
            }
            "bsi" -> {
                Canvas(Modifier.size(18.dp)) {
                    val w = size.width
                    val h = size.height
                    val cx = w * 0.46f
                    val cy = h * 0.54f
                    drawArc(
                        color = Color(0xFFFBD102),
                        startAngle = 45f,
                        sweepAngle = 250f,
                        useCenter = false,
                        topLeft = Offset(w * 0.10f, h * 0.16f),
                        size = Size(w * 0.72f, h * 0.72f),
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                    )
                    val star = Path().apply {
                        val sx = w * 0.74f
                        val sy = h * 0.24f
                        val r = w * 0.18f
                        moveTo(sx, sy - r)
                        lineTo(sx + r * 0.34f, sy - r * 0.34f)
                        lineTo(sx + r, sy)
                        lineTo(sx + r * 0.34f, sy + r * 0.34f)
                        lineTo(sx, sy + r)
                        lineTo(sx - r * 0.34f, sy + r * 0.34f)
                        lineTo(sx - r, sy)
                        lineTo(sx - r * 0.34f, sy - r * 0.34f)
                        close()
                    }
                    drawPath(star, Color(0xFFFBD102))
                    drawCircle(Color.White.copy(alpha = 0.85f), radius = w * 0.08f, center = Offset(cx, cy))
                }
                Text(
                    text = "BSI",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.6.sp,
                    color = ink,
                    maxLines = 1,
                    softWrap = false
                )
            }
            "cimb" -> {
                Canvas(Modifier.size(18.dp)) {
                    val w = size.width
                    val h = size.height
                    val oct = Path().apply {
                        moveTo(w * 0.30f, h * 0.06f)
                        lineTo(w * 0.70f, h * 0.06f)
                        lineTo(w * 0.94f, h * 0.30f)
                        lineTo(w * 0.94f, h * 0.70f)
                        lineTo(w * 0.70f, h * 0.94f)
                        lineTo(w * 0.30f, h * 0.94f)
                        lineTo(w * 0.06f, h * 0.70f)
                        lineTo(w * 0.06f, h * 0.30f)
                        close()
                    }
                    drawPath(oct, Color(0xFFDC2626))
                    drawPath(oct, Color.White.copy(alpha = 0.7f), style = Stroke(width = 1.dp.toPx()))
                    val chevron = Path().apply {
                        moveTo(w * 0.36f, h * 0.32f)
                        lineTo(w * 0.68f, h * 0.50f)
                        lineTo(w * 0.36f, h * 0.68f)
                        lineTo(w * 0.48f, h * 0.50f)
                        close()
                    }
                    drawPath(chevron, Color.White)
                }
                Text(
                    text = "CIMB",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.5.sp,
                    color = ink,
                    maxLines = 1,
                    softWrap = false
                )
            }
            "jago" -> {
                Canvas(Modifier.size(18.dp)) {
                    val w = size.width
                    val h = size.height
                    drawCircle(Color(0xFF4C1D95), radius = w * 0.13f, center = Offset(w * 0.32f, h * 0.28f))
                    drawCircle(Color(0xFF4C1D95), radius = w * 0.13f, center = Offset(w * 0.68f, h * 0.28f))
                    drawArc(
                        color = Color(0xFF4C1D95),
                        startAngle = 15f,
                        sweepAngle = 150f,
                        useCenter = false,
                        topLeft = Offset(w * 0.18f, h * 0.22f),
                        size = Size(w * 0.64f, h * 0.58f),
                        style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                Text(
                    text = "Jago",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.2).sp,
                    color = Color(0xFF2E1065),
                    maxLines = 1,
                    softWrap = false
                )
            }
            "seabank" -> {
                Canvas(Modifier.size(18.dp)) {
                    val w = size.width
                    val h = size.height
                    val wave = Path().apply {
                        moveTo(w * 0.78f, h * 0.24f)
                        cubicTo(w * 0.32f, h * 0.10f, w * 0.16f, h * 0.44f, w * 0.52f, h * 0.50f)
                        cubicTo(w * 0.86f, h * 0.56f, w * 0.70f, h * 0.90f, w * 0.22f, h * 0.78f)
                    }
                    drawPath(wave, Color.White, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
                    drawCircle(Color(0xFFFDE68A), radius = w * 0.10f, center = Offset(w * 0.80f, h * 0.24f))
                }
                Text(
                    text = "SeaBank",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.2).sp,
                    color = ink,
                    maxLines = 1,
                    softWrap = false
                )
            }
            "jenius" -> {
                Canvas(Modifier.size(18.dp)) {
                    val w = size.width
                    val h = size.height
                    drawCircle(
                        color = Color.White.copy(alpha = 0.92f),
                        radius = w * 0.34f,
                        center = Offset(w * 0.50f, h * 0.52f),
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                    drawCircle(Color.White, radius = w * 0.14f, center = Offset(w * 0.50f, h * 0.52f))
                    drawCircle(Color(0xFFE0F2FE), radius = w * 0.10f, center = Offset(w * 0.80f, h * 0.20f))
                }
                Text(
                    text = "Jenius",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.2).sp,
                    color = ink,
                    maxLines = 1,
                    softWrap = false
                )
            }
            "blu" -> {
                Canvas(Modifier.size(18.dp)) {
                    val w = size.width
                    val h = size.height
                    drawCircle(Color(0xFF0A2E36), radius = w * 0.42f, center = Offset(w * 0.50f, h * 0.52f))
                    drawCircle(Color.White, radius = w * 0.17f, center = Offset(w * 0.50f, h * 0.55f))
                    drawLine(
                        color = Color.White,
                        start = Offset(w * 0.34f, h * 0.22f),
                        end = Offset(w * 0.34f, h * 0.55f),
                        strokeWidth = 2.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
                Text(
                    text = "blu",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.3).sp,
                    color = ink,
                    maxLines = 1,
                    softWrap = false
                )
            }
            "permata" -> {
                Canvas(Modifier.size(18.dp)) {
                    val w = size.width
                    val h = size.height
                    val gem = Path().apply {
                        moveTo(w * 0.50f, h * 0.08f)
                        lineTo(w * 0.90f, h * 0.44f)
                        lineTo(w * 0.50f, h * 0.92f)
                        lineTo(w * 0.10f, h * 0.44f)
                        close()
                    }
                    drawPath(gem, Color(0xFF86EFAC))
                    val inner = Path().apply {
                        moveTo(w * 0.50f, h * 0.24f)
                        lineTo(w * 0.72f, h * 0.44f)
                        lineTo(w * 0.50f, h * 0.74f)
                        lineTo(w * 0.28f, h * 0.44f)
                        close()
                    }
                    drawPath(inner, Color.White)
                }
                Text(
                    text = "Permata",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.2).sp,
                    color = ink,
                    maxLines = 1,
                    softWrap = false
                )
            }
            "ocbc" -> {
                Canvas(Modifier.size(18.dp)) {
                    val w = size.width
                    val h = size.height
                    drawCircle(
                        color = Color.White,
                        radius = w * 0.38f,
                        center = Offset(w * 0.50f, h * 0.50f),
                        style = Stroke(width = 1.8.dp.toPx())
                    )
                    val hull = Path().apply {
                        moveTo(w * 0.26f, h * 0.56f)
                        lineTo(w * 0.74f, h * 0.56f)
                        lineTo(w * 0.62f, h * 0.72f)
                        lineTo(w * 0.38f, h * 0.72f)
                        close()
                    }
                    drawPath(hull, Color(0xFFFECDD3))
                    val sail = Path().apply {
                        moveTo(w * 0.50f, h * 0.22f)
                        lineTo(w * 0.66f, h * 0.50f)
                        lineTo(w * 0.38f, h * 0.50f)
                        close()
                    }
                    drawPath(sail, Color.White)
                }
                Text(
                    text = "OCBC",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.5.sp,
                    color = ink,
                    maxLines = 1,
                    softWrap = false
                )
            }
            "gopay" -> {
                Canvas(Modifier.size(18.dp)) {
                    val w = size.width
                    val h = size.height
                    drawCircle(Color.White, radius = w * 0.44f, center = Offset(w * 0.50f, h * 0.50f))
                    drawRoundRect(
                        color = Color(0xFF00AED6),
                        topLeft = Offset(w * 0.25f, h * 0.32f),
                        size = Size(w * 0.50f, h * 0.36f),
                        cornerRadius = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx())
                    )
                    drawCircle(Color.White, radius = w * 0.08f, center = Offset(w * 0.60f, h * 0.50f))
                }
                Text(
                    text = "gopay",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.3).sp,
                    color = ink,
                    maxLines = 1,
                    softWrap = false
                )
            }
            "ovo" -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Canvas(Modifier.size(14.dp)) {
                        drawCircle(
                            color = Color.White,
                            radius = size.minDimension * 0.36f,
                            style = Stroke(width = 2.2.dp.toPx())
                        )
                    }
                    Canvas(Modifier.size(width = 12.dp, height = 14.dp)) {
                        val v = Path().apply {
                            moveTo(size.width * 0.12f, size.height * 0.18f)
                            lineTo(size.width * 0.50f, size.height * 0.84f)
                            lineTo(size.width * 0.88f, size.height * 0.18f)
                        }
                        drawPath(v, Color(0xFFC4B5FD), style = Stroke(width = 2.3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                    Canvas(Modifier.size(14.dp)) {
                        drawCircle(
                            color = Color.White,
                            radius = size.minDimension * 0.36f,
                            style = Stroke(width = 2.2.dp.toPx())
                        )
                    }
                }
            }
            "dana" -> {
                Canvas(Modifier.size(width = 20.dp, height = 15.dp)) {
                    val w = size.width
                    val h = size.height
                    val topRibbon = Path().apply {
                        moveTo(w * 0.08f, h * 0.36f)
                        cubicTo(w * 0.34f, h * 0.06f, w * 0.66f, h * 0.56f, w * 0.92f, h * 0.24f)
                        lineTo(w * 0.92f, h * 0.52f)
                        cubicTo(w * 0.66f, h * 0.84f, w * 0.34f, h * 0.34f, w * 0.08f, h * 0.64f)
                        close()
                    }
                    drawPath(topRibbon, Color.White)
                }
                Text(
                    text = "DANA",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.4.sp,
                    color = ink,
                    maxLines = 1,
                    softWrap = false
                )
            }
            "shopeepay" -> {
                Canvas(Modifier.size(18.dp)) {
                    val w = size.width
                    val h = size.height
                    drawArc(
                        color = Color.White,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(w * 0.30f, h * 0.08f),
                        size = Size(w * 0.40f, h * 0.34f),
                        style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawRoundRect(
                        color = Color.White,
                        topLeft = Offset(w * 0.16f, h * 0.28f),
                        size = Size(w * 0.68f, h * 0.62f),
                        cornerRadius = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx())
                    )
                    val sPath = Path().apply {
                        moveTo(w * 0.62f, h * 0.44f)
                        cubicTo(w * 0.36f, h * 0.38f, w * 0.34f, h * 0.56f, w * 0.52f, h * 0.58f)
                        cubicTo(w * 0.68f, h * 0.60f, w * 0.62f, h * 0.78f, w * 0.36f, h * 0.74f)
                    }
                    drawPath(sPath, Color(0xFFEE4D2D), style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round))
                }
                Text(
                    text = "ShopeePay",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.2).sp,
                    color = ink,
                    maxLines = 1,
                    softWrap = false
                )
            }
            "linkaja" -> {
                Canvas(Modifier.size(18.dp)) {
                    val w = size.width
                    val h = size.height
                    drawArc(
                        color = Color.White,
                        startAngle = 140f,
                        sweepAngle = 240f,
                        useCenter = false,
                        topLeft = Offset(w * 0.12f, h * 0.18f),
                        size = Size(w * 0.48f, h * 0.48f),
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = Color(0xFFFECACA),
                        startAngle = 320f,
                        sweepAngle = 240f,
                        useCenter = false,
                        topLeft = Offset(w * 0.40f, h * 0.34f),
                        size = Size(w * 0.48f, h * 0.48f),
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                Text(
                    text = "LinkAja",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.2).sp,
                    color = ink,
                    maxLines = 1,
                    softWrap = false
                )
            }
            "kredivo" -> {
                Canvas(Modifier.size(18.dp)) {
                    val w = size.width
                    val h = size.height
                    drawLine(
                        color = Color.White,
                        start = Offset(w * 0.24f, h * 0.16f),
                        end = Offset(w * 0.24f, h * 0.84f),
                        strokeWidth = 2.4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    val chevron = Path().apply {
                        moveTo(w * 0.78f, h * 0.18f)
                        lineTo(w * 0.38f, h * 0.50f)
                        lineTo(w * 0.78f, h * 0.82f)
                    }
                    drawPath(chevron, Color(0xFFF97316), style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                Text(
                    text = "Kredivo",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.2).sp,
                    color = ink,
                    maxLines = 1,
                    softWrap = false
                )
            }
            else -> {
                // Clean arq. architectural arch mark fallback for generic/custom cards
                Canvas(Modifier.size(17.dp)) {
                    val w = size.width
                    val h = size.height
                    val arch = Path().apply {
                        moveTo(w * 0.18f, h * 0.86f)
                        lineTo(w * 0.18f, h * 0.46f)
                        cubicTo(w * 0.18f, h * 0.16f, w * 0.82f, h * 0.16f, w * 0.82f, h * 0.46f)
                        lineTo(w * 0.82f, h * 0.86f)
                    }
                    drawPath(arch, ink, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
                    drawCircle(theme.accentColor, radius = w * 0.11f, center = Offset(w * 0.50f, h * 0.56f))
                }
                Text(
                    text = if (theme.badgeText == "ARQ") "arq." else theme.badgeText,
                    fontSize = if (theme.badgeText == "ARQ") 14.sp else 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = if (theme.badgeText == "ARQ") (-0.2).sp else 0.7.sp,
                    color = ink,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
fun CardNetworkMark(network: CardNetwork, ink: Color, modifier: Modifier = Modifier) {
    when (network) {
        CardNetwork.NONE -> return
        CardNetwork.VISA -> {
            Box(modifier, contentAlignment = Alignment.CenterEnd) {
                Canvas(
                    Modifier
                        .align(Alignment.TopStart)
                        .offset(x = (-1).dp, y = 2.dp)
                        .size(width = 10.dp, height = 6.dp)
                ) {
                    val flicker = Path().apply {
                        moveTo(0f, 0f)
                        lineTo(size.width * 0.78f, 0f)
                        lineTo(size.width, size.height)
                        lineTo(size.width * 0.42f, size.height)
                        close()
                    }
                    drawPath(flicker, Color(0xFFF7B500))
                }
                Text(
                    text = "VISA",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontStyle = FontStyle.Italic,
                    letterSpacing = 0.8.sp,
                    color = ink,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
        CardNetwork.MASTERCARD -> {
            Canvas(modifier.size(width = 34.dp, height = 22.dp)) {
                val r = size.height * 0.44f
                val cy = size.height * 0.50f
                val c1 = Offset(size.width * 0.34f, cy)
                val c2 = Offset(size.width * 0.66f, cy)
                drawCircle(Color(0xFFEB001B), radius = r, center = c1)
                drawCircle(Color(0xFFF79E1B), radius = r, center = c2)
                val leftClip = Path().apply {
                    addOval(Rect(c1.x - r, c1.y - r, c1.x + r, c1.y + r))
                }
                clipPath(leftClip) {
                    drawCircle(Color(0xFFFF5F00), radius = r, center = c2)
                }
            }
        }
        CardNetwork.GPN -> {
            Row(
                modifier = modifier,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Canvas(Modifier.size(width = 19.dp, height = 20.dp)) {
                    val w = size.width
                    val h = size.height
                    val shield = Path().apply {
                        moveTo(w * 0.50f, h * 0.04f)
                        lineTo(w * 0.94f, h * 0.24f)
                        lineTo(w * 0.84f, h * 0.72f)
                        lineTo(w * 0.50f, h * 0.96f)
                        lineTo(w * 0.16f, h * 0.72f)
                        lineTo(w * 0.06f, h * 0.24f)
                        close()
                    }
                    drawPath(shield, Color.White.copy(alpha = 0.92f))
                    val redWing = Path().apply {
                        moveTo(w * 0.22f, h * 0.30f)
                        lineTo(w * 0.50f, h * 0.18f)
                        lineTo(w * 0.78f, h * 0.30f)
                        lineTo(w * 0.50f, h * 0.46f)
                        close()
                    }
                    drawPath(redWing, Color(0xFFD9232E))
                    val blueWing = Path().apply {
                        moveTo(w * 0.24f, h * 0.52f)
                        lineTo(w * 0.50f, h * 0.64f)
                        lineTo(w * 0.76f, h * 0.52f)
                        lineTo(w * 0.50f, h * 0.80f)
                        close()
                    }
                    drawPath(blueWing, Color(0xFF005BAC))
                }
                Text(
                    text = "GPN",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.7.sp,
                    color = ink,
                    maxLines = 1,
                    softWrap = false
                )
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
    val sheen = rememberCardSheenState()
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
            CardLiveSheenLayer(theme = theme, sheen = sheen, modifier = Modifier.matchParentSize())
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
private fun EmvChipVector(
    gold: Boolean,
    sweepPhase: Float = -1f,
    modifier: Modifier = Modifier
) {
    val base = if (gold) Color(0xFFE7C766) else Color(0xFFD5DCE2)
    val dark = if (gold) Color(0xFFB5902E) else Color(0xFF94A3B8)
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val radius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
        drawRoundRect(
            brush = Brush.linearGradient(listOf(base, dark)),
            cornerRadius = radius
        )
        val localSweep = (sweepPhase - 0.02f) / 0.36f
        if (localSweep in -0.45f..1.45f) {
            val chipClip = Path().apply {
                addRoundRect(RoundRect(0f, 0f, w, h, radius))
            }
            clipPath(chipClip) {
                val cx = w * localSweep
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.34f),
                            Color.Transparent
                        ),
                        start = Offset(cx - w * 0.35f, 0f),
                        end = Offset(cx + w * 0.45f, h)
                    )
                )
            }
        }
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.28f),
            cornerRadius = radius,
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
