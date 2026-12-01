package com.iyonzkasir.core

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
    BIRU("biru", "Biru", "🟦", 0xFF1D63DC, 0xFF1348A8, 0xFFEBF2FE, 0xFF122133),
    UNGU("ungu", "Ungu", "🟪", 0xFF7535B8, 0xFF54208C, 0xFFF3EBFC, 0xFF26142E),
    MERAH("merah", "Merah", "🟥", 0xFFC93030, 0xFF9C1F1F, 0xFFFDECEC, 0xFF301414),
    PINK("pink", "Pink", "🌸", 0xFFD62B6B, 0xFFA31A4E, 0xFFFDECF2, 0xFF2E141F),
    TEAL("teal", "Teal", "🟢", 0xFF0E7C71, 0xFF075950, 0xFFE6F4F2, 0xFF102724),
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
    val lg = 18.dp
    val xl = 24.dp

    val card = RoundedCornerShape(md)
    val cardLg = RoundedCornerShape(lg)
    val pill = RoundedCornerShape(999.dp)
}

object AppEl {
    val none = 0.dp
    val card = 0.dp
    val raised = 2.dp
}

val CATEGORY_COLORS = listOf(
    "#E85D22", "#DC2626", "#7535B8", "#1D63DC",
    "#0284C7", "#0E7C71", "#1F7A4C", "#C8870A",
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
            background = Color(0xFF111110),
            surface = Color(0xFF1B1A18),
            surfaceVariant = Color(0xFF262421),
            onBackground = Color(0xFFF3F2EE),
            onSurface = Color(0xFFF3F2EE),
            onSurfaceVariant = Color(0xFFA09C92),
            outline = Color(0xFF2F2D29)
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            secondary = secondary,
            background = Color(0xFFF7F6F2),
            surface = Color(0xFFFFFFFF),
            surfaceVariant = Color(0xFFEFEDE7),
            onBackground = Color(0xFF191815),
            onSurface = Color(0xFF191815),
            onSurfaceVariant = Color(0xFF6E6A61),
            outline = Color(0xFFE6E3DC)
        )
    }

    CompositionLocalProvider(LocalIsDarkMode provides isDark) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

// ═══════ CLEAN REUSABLE COMPONENTS ═══════
@Composable
fun CleanCard(
    modifier: Modifier = Modifier,
    shape: Shape = AppRd.card,
    containerColor: Color = AppColors.card,
    borderColor: Color = AppColors.border,
    borderWidth: Dp = 1.dp,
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
            shadowElevation = 0.dp,
            content = { Column(content = content) }
        )
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = containerColor,
            border = border,
            shadowElevation = 0.dp,
            content = { Column(content = content) }
        )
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
