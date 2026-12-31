package com.wakr.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.wakr.app.data.WakrMotion
import com.wakr.app.data.WakrStyle

internal val LocalOriginalGlow = androidx.compose.runtime.compositionLocalOf { false }
internal val LocalClockActive = androidx.compose.runtime.compositionLocalOf { true }
internal val LocalWakrMotion = staticCompositionLocalOf { WakrMotion.EXPRESSIVE }

// Keep the generated colour families intact. These two app styles also drive follow-app widgets.
private fun buildWakrScheme(dark: Boolean, mono: Boolean): ColorScheme {
    val base = if (dark) Palette.EMBER.dark else Palette.EMBER.light
    val primary = if (mono) {
        if (dark) Color(0xFFE7E7E7) else Color(0xFF252525)
    } else if (dark) Color(0xFFFFAA65) else Color(0xFF944300)
    val onPrimary = if (!dark) Color.White else if (mono) Color(0xFF161616) else Color(0xFF181512)
    val accentSurface = if (mono) {
        if (dark) Color(0xFF383838) else Color(0xFFE1E1E1)
    } else if (dark) Color(0xFF39291F) else Color(0xFFFFE0C5)
    val ink = if (dark) { if (mono) Color(0xFFF3F3F3) else Color(0xFFFFF2DE) } else Color(0xFF191919)
    val soft = if (!dark) Color(0xFF545454) else if (mono) Color(0xFFC7C7C7) else Color(0xFFCAC6C2)
    val ground = if (dark) Color(0xFF101010) else Color(0xFFFAFAFA)
    val card = if (dark) Color(0xFF232323) else Color(0xFFF0F0F0)
    val raised = if (dark) Color(0xFF313131) else Color(0xFFE6E6E6)
    val faint = if (dark) Color(0xFF1A1A1A) else Color(0xFFF5F5F5)
    val tertiary = if (mono) primary else if (dark) Color(0xFFFFD693) else Color(0xFF744900)
    return base.copy(
        primary = primary, onPrimary = onPrimary, primaryContainer = accentSurface, onPrimaryContainer = ink,
        inversePrimary = if (dark) Color(0xFF494949) else Color(0xFFEEEEEE),
        secondary = soft, onSecondary = ground, secondaryContainer = raised, onSecondaryContainer = ink,
        tertiary = tertiary, onTertiary = onPrimary, tertiaryContainer = accentSurface, onTertiaryContainer = ink,
        surface = ground, onSurface = ink, background = ground, onBackground = ink,
        surfaceVariant = raised, onSurfaceVariant = soft, surfaceTint = primary,
        surfaceBright = if (dark) raised else Color.White, surfaceDim = if (dark) ground else raised,
        surfaceContainerLowest = if (dark) Color(0xFF080808) else Color.White,
        surfaceContainerLow = faint, surfaceContainer = card, surfaceContainerHigh = card,
        surfaceContainerHighest = raised, inverseSurface = ink, inverseOnSurface = ground,
        outline = if (dark) Color(0xFF888888) else Color(0xFF747474),
        outlineVariant = if (dark) Color(0xFF414141) else Color(0xFFCCCCCC),
    )
}

private val firstLightDark by lazy { buildWakrScheme(true, false) }
private val firstLightDay by lazy { buildWakrScheme(false, false) }
private val monoDark by lazy { buildWakrScheme(true, true) }
private val monoDay by lazy { buildWakrScheme(false, true) }

internal fun wakrScheme(style: WakrStyle, dark: Boolean): ColorScheme = when (style) {
    WakrStyle.FIRST_LIGHT -> if (dark) firstLightDark else firstLightDay
    WakrStyle.MONOCHROME -> if (dark) monoDark else monoDay
    WakrStyle.PALETTE -> error("Use the selected Material palette")
}
