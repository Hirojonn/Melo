package com.hiro.melomelo

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Melo design system (single source of truth for presentation tokens).
 *
 * - Color: brand Paper/Ink/Lime plus semantic tokens; light and dark
 *   [MeloPalette] schemes built from them. The Now Playing accent is
 *   derived from album art separately (cached, off-main-thread).
 * - Type: DmSans for UI text, Bricolage Grotesque ExtraBold for display.
 * - Spacing: 8dp grid ([MeloSpacing]); radii ([MeloRadius]) and
 *   elevations ([MeloElevation]) are flat — no stacked shadows (G99 budget).
 */

internal val Paper = Color(0xFFF6F6F2)
internal val Ink = Color(0xFF111111)
internal val Lime = Color(0xFFD4FF3F)
internal val LimeDeep = Color(0xFFB9EC1F)
internal val Muted = Color(0xFF5E5E57)
internal val Rule = Color(0xFFDADAD3)
internal val Coral = Color(0xFFFF5A3C)
internal val Blue = Color(0xFF3D5AFE)
internal val ErrorColor = Color(0xFF9B2E1E)

internal data class MeloPalette(
    val background: Color,
    val surface: Color,
    val foreground: Color,
    val muted: Color,
    val rule: Color,
    val navSurface: Color,
)

internal val LightPalette = MeloPalette(
    background = Paper,
    surface = Color.White,
    foreground = Ink,
    muted = Muted,
    rule = Rule,
    navSurface = Ink,
)

internal val DarkPalette = MeloPalette(
    background = Color(0xFF0F0F0D),
    surface = Color(0xFF1C1C19),
    foreground = Color(0xFFF4F4EC),
    muted = Color(0xFFACACA2),
    rule = Color(0xFF2E2E29),
    navSurface = Color(0xFF1F1F1A),
)

internal val LocalMeloPalette = staticCompositionLocalOf { LightPalette }

internal val DmSans = FontFamily(
    Font(R.font.dm_sans_400, FontWeight.Normal),
    Font(R.font.dm_sans_500, FontWeight.Medium),
    Font(R.font.dm_sans_600, FontWeight.SemiBold),
    Font(R.font.dm_sans_700, FontWeight.Bold),
)

internal val BricolageGrotesque = FontFamily(
    Font(R.font.bricolage_grotesque_800, FontWeight.ExtraBold),
)

/** Type scale (Material 3-ish, in sp). */
internal object MeloType {
    val DisplayLarge = TextStyle(
        fontFamily = BricolageGrotesque,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 40.sp,
        lineHeight = 44.sp,
        letterSpacing = (-0.4).sp,
    )
    val Headline = TextStyle(
        fontFamily = DmSans,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 28.sp,
        lineHeight = 35.sp,
        letterSpacing = (-0.3).sp,
    )
    val Title = TextStyle(
        fontFamily = DmSans,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    )
    val Body = TextStyle(
        fontFamily = DmSans,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 21.sp,
    )
    val BodyMedium = TextStyle(
        fontFamily = DmSans,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 19.sp,
    )
    val Label = TextStyle(
        fontFamily = DmSans,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.8.sp,
    )
}

internal val MeloBodyTextStyle = TextStyle(fontFamily = DmSans)

internal val LocalReduceMotion = staticCompositionLocalOf { false }

/** 8dp spacing grid. */
internal object MeloSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}

/** Corner radii scale. */
internal object MeloRadius {
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val pill = 999.dp
}

/** Elevation levels (flat by design; borders/surfaces carry hierarchy). */
internal object MeloElevation {
    val level0 = 0.dp
    val level1 = 2.dp
    val level2 = 6.dp
    val level3 = 12.dp
}
