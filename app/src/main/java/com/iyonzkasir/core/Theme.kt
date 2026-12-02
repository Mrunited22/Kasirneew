package com.iyonzkasir.core

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// ═══════ BRAND COLOR PRESETS ═══════
enum class BrandPreset(
    val id: String,
    val label: String,
    val emoji: String,
    val primaryHex: Long,
    val darkHex: Long,
    val lightBgHex: Long,
    val darkBgHex: Long
) {
    ORANGE("orange", "Orange", "🟧", 0xFFE85D22, 0xFFC84A16, 0xFFFFEFE8, 0xFF2D1B12),
    HIJAU("hijau", "Hijau", "🟩", 0xFF1F7A4C, 0xFF145936, 0xFFE8F5EE, 0xFF14281C),
    BIRU("biru", "Biru", "🟦", 0xFF2F6FE4, 0xFF1E4FB3, 0xFFE9F0FD, 0xFF132036),
    UNGU("ungu", "Ungu", "🟪", 0xFF7535B8, 0xFF54208C, 0xFFF3EBFC, 0xFF26142E),
    MERAH("merah", "Merah", "🟥", 0xFFC93030, 0xFF9C1F1F, 0xFFFDECEC, 0xFF301414),
    PINK("pink", "Pink", "🌸", 0xFFD62B6B, 0xFFA31A4E, 0xFFFDECF2, 0xFF2E141F),
    TEAL("teal", "Teal", "🟢", 0xFF0E8A7D, 0xFF075E54, 0xFFE6F6F4, 0xFF102724),
    GOLD("gold", "Gold", "🟨", 0xFFC8870A, 0xFF9C6604, 0xFFFCF4E1, 0xFF2E240E);

    companion object {
        fun fromId(id: String) = entries.firstOrNull { it.id == id } ?: ORANGE
    }
}

enum class DisplayThemeMode(val id: String, val label: String) {
    SYSTEM("system", "Ikut Sistem HP"),
    LIGHT("light", "Terang"),
    DARK("dark", "Gelap");

    companion object {
        fun fromId(id: String) = entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}

// ═══════ THEME STATE ═══════
object AppThemeState {
    var mode by mutableStateOf(DisplayThemeMode.SYSTEM)
        private set
    var preset by mutableStateOf(BrandPreset.ORANGE)
        private set

    fun updateMode(newMode: DisplayThemeMode) { mode = newMode }
    fun updatePreset(newPreset: BrandPreset) { preset = newPreset }
}

val LocalIsDarkMode = compositionLocalOf { false }

// ═══════ PALET SQUIRCLE TERKURASI ═══════
object SquircleColors {
    val teal = Color(0xFF20C1AF)
    val blue = Color(0xFF517FE8)
    val indigo = Color(0xFF757AE8)
    val amber = Color(0xFFF29938)
    val gold = Color(0xFFF3B700)
    val emerald = Color(0xFF1E9B63)
    val coral = Color(0xFFE85D22)
    val plum = Color(0xFF8B5CF6)
}

// ═══════ SEMANTIC & ADAPTIVE COLORS ═══════
object AppColors {
    val brand: Color get() = Color(AppThemeState.preset.primaryHex)
    val brandDark: Color get() = Color(AppThemeState.preset.darkHex)

    val brandSoft: Color
        @Composable get() = if (LocalIsDarkMode.current)
            Color(AppThemeState.preset.darkBgHex)
        else
            Color(AppThemeState.preset.lightBgHex)

    val success = Color(0xFF1D8F4E)
    val warning = Color(0xFFD97706)
    val danger = Color(0xFFDC2626)
    val info = Color(0xFF2563EB)

    val canvas: Color
        @Composable get() = MaterialTheme.colorScheme.background

    val card: Color
        @Composable get() = MaterialTheme.colorScheme.surface

    val cardAlt: Color
        @Composable get() = MaterialTheme.colorScheme.surfaceVariant

    val border: Color
        @Composable get() = MaterialTheme.colorScheme.outline

    val ink: Color
        @Composable get() = MaterialTheme.colorScheme.onSurface

    val inkMuted: Color
        @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
}

// ═══════ SPACING, RADIUS, ELEVATION ═══════
object AppSp {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
    val xxxl = 32.dp
}

object AppRd {
    val xs = 6.dp
    val sm = 10.dp
    val md = 14.dp
    val lg = 20.dp
    val xl = 24.dp

    val card = RoundedCornerShape(md)
    val cardLg = RoundedCornerShape(lg)
    val pill = RoundedCornerShape(999.dp)
}

object AppEl {
    val none = 0.dp
    val card = 1.dp
    val raised = 4.dp
}

val CATEGORY_COLORS = listOf(
    "#E85D22", "#DC2626", "#7535B8", "#2F6FE4",
    "#0284C7", "#0E8A7D", "#1F7A4C", "#C8870A",
    "#EA580C", "#78716C", "#475569", "#D62B6B"
)

fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

// ═══════ APP THEME COMPOSABLE ═══════
@Composable
fun IyonzAppTheme(content: @Composable () -> Unit) {
    val isDark = when (AppThemeState.mode) {
        DisplayThemeMode.SYSTEM -> isSystemInDarkTheme()
        DisplayThemeMode.LIGHT -> false
        DisplayThemeMode.DARK -> true
    }

    val preset = AppThemeState.preset
    val primary = Color(preset.primaryHex)
    val secondary = Color(preset.darkHex)

    val scheme = if (isDark) {
        darkColorScheme(
            primary = primary,
            onPrimary = Color.White,
            secondary = secondary,
            background = Color(0xFF111214),
            surface = Color(0xFF1B1C20),
            surfaceVariant = Color(0xFF25272C),
            onBackground = Color(0xFFF3F4F6),
            onSurface = Color(0xFFF3F4F6),
            onSurfaceVariant = Color(0xFF9CA3AF),
            outline = Color(0xFF2C2E35)
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            secondary = secondary,
            background = Color(0xFFF5F6FA),
            surface = Color(0xFFFFFFFF),
            surfaceVariant = Color(0xFFEDEFF5),
            onBackground = Color(0xFF17191E),
            onSurface = Color(0xFF17191E),
            onSurfaceVariant = Color(0xFF6B7280),
            outline = Color(0xFFE4E7EF)
        )
    }

    CompositionLocalProvider(LocalIsDarkMode provides isDark) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

// ═══════ KOMPONEN KARTU & TEKSTUR ═══════
@Composable
fun CleanCard(
    modifier: Modifier = Modifier,
    shape: Shape = AppRd.card,
    containerColor: Color = AppColors.card,
    borderColor: Color = AppColors.border,
    borderWidth: Dp = 1.dp,
    shadowElevation: Dp = 0.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val border = BorderStroke(borderWidth, borderColor)
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = containerColor,
            border = border,
            shadowElevation = shadowElevation,
            content = { Column(content = content) }
        )
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = containerColor,
            border = border,
            shadowElevation = shadowElevation,
            content = { Column(content = content) }
        )
    }
}

/**
 * Header atmosferik bertekstur lembut di bagian paling atas Beranda (terinspirasi style Pusaka),
 * dengan siluet minimalis yang menyesuaikan mode usaha dan memudar halus ke canvas.
 */
@Composable
fun TexturedHeaderBackground(
    mode: BusinessMode,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkMode.current
    val brand = AppColors.brand
    val canvas = AppColors.canvas
    val washTop = if (isDark) brand.copy(alpha = 0.22f) else brand.copy(alpha = 0.16f)
    val motifColor = if (isDark) Color.White.copy(alpha = 0.05f) else brand.copy(alpha = 0.10f)
    val motifStroke = if (isDark) Color.White.copy(alpha = 0.07f) else brand.copy(alpha = 0.14f)

    Canvas(modifier = modifier.fillMaxWidth()) {
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(washTop, washTop.copy(alpha = washTop.alpha * 0.45f), canvas),
                startY = 0f,
                endY = size.height
            )
        )

        // Lengkung lembut latar
        drawCircle(
            color = motifColor,
            radius = size.height * 0.65f,
            center = Offset(size.width * 0.12f, size.height * 0.18f)
        )
        drawCircle(
            color = motifColor,
            radius = size.height * 0.50f,
            center = Offset(size.width * 0.92f, size.height * 0.10f)
        )

        // Siluet arsitektur toko / ikon mode usaha samar di tepi atas
        val baseY = size.height * 0.62f
        val barHeights = when {
            mode.isCulinary -> listOf(0.28f, 0.44f, 0.22f, 0.52f, 0.34f, 0.46f, 0.24f, 0.38f)
            mode == BusinessMode.GROCERY -> listOf(0.32f, 0.32f, 0.48f, 0.48f, 0.28f, 0.42f, 0.36f, 0.26f)
            mode == BusinessMode.SERVICE -> listOf(0.24f, 0.40f, 0.36f, 0.46f, 0.28f, 0.40f, 0.32f, 0.22f)
            else -> listOf(0.30f, 0.42f, 0.26f, 0.50f, 0.36f, 0.38f, 0.28f, 0.34f)
        }
        val step = size.width / barHeights.size
        barHeights.forEachIndexed { idx, ratio ->
            val w = step * 0.72f
            val h = size.height * ratio
            val x = idx * step + step * 0.14f
            drawRoundRect(
                color = motifColor,
                topLeft = Offset(x, baseY - h),
                size = Size(w, h),
                cornerRadius = CornerRadius(14f, 14f)
            )
        }

        // Garis gelombang halus pemanis
        val wave = Path().apply {
            moveTo(0f, size.height * 0.52f)
            cubicTo(
                size.width * 0.3f, size.height * 0.38f,
                size.width * 0.65f, size.height * 0.68f,
                size.width, size.height * 0.46f
            )
        }
        drawPath(wave, color = motifStroke, style = Stroke(width = 2.5f))
    }
}

/**
 * Kartu Hero dengan tekstur grid titik halus & lengkung konsentris di tepi (Pusaka-style).
 */
@Composable
fun TexturedHeroCard(
    modifier: Modifier = Modifier,
    shape: Shape = AppRd.cardLg,
    accentColor: Color = AppColors.brand,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = LocalIsDarkMode.current
    val bg = AppColors.card
    val gridColor = if (isDark) Color.White.copy(alpha = 0.045f) else accentColor.copy(alpha = 0.07f)
    val arcColor = if (isDark) accentColor.copy(alpha = 0.12f) else accentColor.copy(alpha = 0.09f)

    val cardBody: @Composable () -> Unit = {
        Box(modifier = Modifier.fillMaxWidth()) {
            Canvas(modifier = Modifier.matchParentSize()) {
                // Grid plus / titik tipis teratur
                val spacing = 22.dp.toPx()
                val cols = (size.width / spacing).toInt()
                val rows = (size.height / spacing).toInt()
                for (r in 1..rows) {
                    for (c in 1..cols) {
                        val cx = c * spacing
                        val cy = r * spacing
                        drawCircle(color = gridColor, radius = 1.5f, center = Offset(cx, cy))
                    }
                }
                // Lengkung konsentris lembut di kanan bawah & kiri atas
                val centerR = Offset(size.width * 0.94f, size.height * 0.85f)
                listOf(44.dp.toPx(), 72.dp.toPx(), 100.dp.toPx()).forEach { rad ->
                    drawCircle(
                        color = arcColor,
                        radius = rad,
                        center = centerR,
                        style = Stroke(width = 12.dp.toPx())
                    )
                }
                drawCircle(
                    color = arcColor.copy(alpha = arcColor.alpha * 0.6f),
                    radius = 56.dp.toPx(),
                    center = Offset(size.width * 0.04f, size.height * 0.12f),
                    style = Stroke(width = 10.dp.toPx())
                )
            }
            Column(modifier = Modifier.fillMaxWidth(), content = content)
        }
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = bg,
            border = BorderStroke(1.dp, AppColors.border),
            shadowElevation = 3.dp,
            content = cardBody
        )
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = bg,
            border = BorderStroke(1.dp, AppColors.border),
            shadowElevation = 3.dp,
            content = cardBody
        )
    }
}

/**
 * Kartu strip horizontal dengan aksen lengkung gelombang halus di kanan.
 */
@Composable
fun TexturedStripCard(
    modifier: Modifier = Modifier,
    accentColor: Color = AppColors.brand,
    content: @Composable RowScope.() -> Unit
) {
    val isDark = LocalIsDarkMode.current
    val arcColor = if (isDark) accentColor.copy(alpha = 0.14f) else accentColor.copy(alpha = 0.10f)

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = AppColors.card,
        border = BorderStroke(1.dp, AppColors.border),
        shadowElevation = 2.dp
    ) {
        Box(Modifier.fillMaxWidth()) {
            Canvas(Modifier.matchParentSize()) {
                val center = Offset(size.width * 0.88f, size.height * 0.5f)
                listOf(28.dp.toPx(), 48.dp.toPx(), 68.dp.toPx()).forEach { r ->
                    drawCircle(color = arcColor, radius = r, center = center, style = Stroke(width = 8.dp.toPx()))
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = AppSp.lg, vertical = AppSp.md),
                verticalAlignment = Alignment.CenterVertically,
                content = content
            )
        }
    }
}

/**
 * Tile menu squircle berwarna terkurasi (gaya grid ikon Pusaka).
 */
@Composable
fun SquircleMenuTile(
    label: String,
    icon: ImageVector,
    tileColor: Color,
    badgeText: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Surface(
                onClick = onClick,
                modifier = Modifier.size(56.dp),
                shape = RoundedCornerShape(18.dp),
                color = tileColor,
                shadowElevation = 2.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.16f),
                            radius = size.width * 0.45f,
                            center = Offset(size.width * 0.2f, size.height * 0.15f)
                        )
                    }
                    Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(26.dp))
                }
            }
            if (!badgeText.isNullOrBlank()) {
                Surface(
                    color = AppColors.danger,
                    shape = AppRd.pill,
                    border = BorderStroke(1.5.dp, AppColors.card),
                    modifier = Modifier.offset(x = 6.dp, y = (-4).dp)
                ) {
                    Text(
                        badgeText,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = AppColors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Pemisah tab pill menyatu (Segmented Pill Switcher).
 */
@Composable
fun SegmentedPillTabs(
    items: List<Pair<String, ImageVector>>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = AppRd.pill,
        color = AppColors.cardAlt,
        border = BorderStroke(1.dp, AppColors.border)
    ) {
        Row(Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            items.forEachIndexed { idx, (label, icon) ->
                val selected = idx == selectedIndex
                Surface(
                    onClick = { onSelect(idx) },
                    modifier = Modifier.weight(1f),
                    shape = AppRd.pill,
                    color = if (selected) AppColors.card else Color.Transparent,
                    shadowElevation = if (selected) 2.dp else 0.dp
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 9.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            icon,
                            null,
                            modifier = Modifier.size(16.dp),
                            tint = if (selected) AppColors.brand else AppColors.inkMuted
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) AppColors.ink else AppColors.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CleanFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = AppRd.pill,
        color = if (selected) AppColors.ink else AppColors.card,
        border = if (selected) null else BorderStroke(1.dp, AppColors.border)
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) AppColors.card else AppColors.inkMuted,
            maxLines = 1
        )
    }
}

@Composable
fun EmptyPlaceholder(
    icon: ImageVector,
    title: String,
    subtitle: String = "",
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxSize().padding(AppSp.xxxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            modifier = Modifier.size(72.dp),
            shape = RoundedCornerShape(20.dp),
            color = AppColors.cardAlt,
            border = BorderStroke(1.dp, AppColors.border)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, null, Modifier.size(32.dp), tint = AppColors.inkMuted)
            }
        }
        Spacer(Modifier.height(AppSp.lg))
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = AppColors.ink,
            textAlign = TextAlign.Center
        )
        if (subtitle.isNotBlank()) {
            Spacer(Modifier.height(AppSp.xs))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = AppColors.inkMuted,
                textAlign = TextAlign.Center
            )
        }
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(AppSp.xl))
            Button(
                onClick = onAction,
                colors = ButtonDefaults.buttonColors(containerColor = AppColors.brand),
                shape = AppRd.card
            ) {
                Text(actionLabel, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
