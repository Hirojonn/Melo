package com.hiro.melomelo.ui

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hiro.melomelo.R

/**
 * Melo design system (single source of truth for presentation tokens).
 *
 * - Color: brand Paper/Ink/Lime plus semantic tokens in [MeloPalette]. Screens
 *   read [LocalMeloPalette]; they never hardcode a colour. Lime is a fill only:
 *   use [MeloPalette.accentText] for coloured text and small marks.
 *   The Now Playing accent is derived from album art (see ArtworkPalette.kt).
 * - Type: [MeloType]. Bricolage Grotesque for screen titles, DmSans elsewhere.
 * - Surfaces are flat: hierarchy comes from [MeloPalette.surface] and
 *   [MeloPalette.surfaceVariant], not gradients, borders or shadows.
 */

internal val Paper = Color(0xFFF6F6F2)
internal val Ink = Color(0xFF111111)
internal val Lime = Color(0xFFD4FF3F)
internal val Coral = Color(0xFFFF5A3C)
internal val Blue = Color(0xFF3D5AFE)

internal data class MeloPalette(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    /** Controls that sit on a [surface]: chips, tracks, icon wells. */
    val surfaceVariant: Color,
    val foreground: Color,
    val muted: Color,
    val rule: Color,
    val navSurface: Color,
    /** Accent that stays readable as text on [background] and [surface]. */
    val accentText: Color,
    val error: Color,
)

internal val LightPalette = MeloPalette(
    isDark = false,
    background = Paper,
    surface = Color.White,
    surfaceVariant = Color(0xFFEAEAE4),
    foreground = Ink,
    muted = Color(0xFF5E5E57),
    rule = Color(0xFFDADAD3),
    navSurface = Ink,
    accentText = Color(0xFF4C6B00),
    error = Color(0xFF9B2E1E),
)

internal val DarkPalette = MeloPalette(
    isDark = true,
    background = Color(0xFF0F0F0D),
    surface = Color(0xFF1C1C19),
    surfaceVariant = Color(0xFF2B2B27),
    foreground = Color(0xFFF4F4EC),
    muted = Color(0xFFACACA2),
    rule = Color(0xFF2E2E29),
    navSurface = Color(0xFF232320),
    accentText = Lime,
    error = Color(0xFFFF9C88),
)

internal val LocalMeloPalette = staticCompositionLocalOf { LightPalette }

internal val LocalReduceMotion = staticCompositionLocalOf { false }

internal val DmSans = FontFamily(
    Font(R.font.dm_sans_400, FontWeight.Normal),
    Font(R.font.dm_sans_500, FontWeight.Medium),
    Font(R.font.dm_sans_600, FontWeight.SemiBold),
    Font(R.font.dm_sans_700, FontWeight.Bold),
)

internal val BricolageGrotesque = FontFamily(
    Font(R.font.bricolage_grotesque_800, FontWeight.ExtraBold),
)

/** Type scale. Nothing in the app is set smaller than [Caption]. */
internal object MeloType {
    val ScreenTitle = TextStyle(
        fontFamily = BricolageGrotesque,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 34.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.4).sp,
    )
    val Display = TextStyle(
        fontFamily = BricolageGrotesque,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 24.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp,
    )
    val Section = TextStyle(
        fontFamily = DmSans,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 25.sp,
    )
    val RowTitle = TextStyle(
        fontFamily = DmSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
    )
    val Body = TextStyle(
        fontFamily = DmSans,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    )
    val Button = TextStyle(
        fontFamily = DmSans,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
    )
    val Caption = TextStyle(
        fontFamily = DmSans,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    )
}

internal object MeloSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp

    /** Horizontal margin of every screen. */
    val screen = 20.dp

    /** Bottom inset that lets lists scroll clear of the player and tab bar. */
    val bottomBar = 172.dp
}

internal object MeloRadius {
    val sm = 10.dp
    val lg = 18.dp
    val xl = 28.dp
    val pill = 999.dp
}

/** Applies the Melo palette, and mirrors it into Material so its fields, menus and sheets match. */
@Composable
internal fun MeloTheme(dark: Boolean, reduceMotion: Boolean, content: @Composable () -> Unit) {
    val palette = if (dark) DarkPalette else LightPalette
    val scheme = remember(palette) {
        val base = if (dark) darkColorScheme() else lightColorScheme()
        base.copy(
            background = palette.background,
            onBackground = palette.foreground,
            surface = palette.surface,
            onSurface = palette.foreground,
            surfaceVariant = palette.surfaceVariant,
            onSurfaceVariant = palette.muted,
            surfaceContainer = palette.surface,
            surfaceContainerLow = palette.surface,
            surfaceContainerHigh = palette.surface,
            surfaceContainerHighest = palette.surfaceVariant,
            primary = palette.foreground,
            onPrimary = palette.background,
            secondary = Lime,
            onSecondary = Ink,
            outline = palette.muted,
            outlineVariant = palette.rule,
            error = palette.error,
        )
    }
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(
            LocalMeloPalette provides palette,
            LocalReduceMotion provides reduceMotion,
            LocalTextStyle provides TextStyle(fontFamily = DmSans, color = palette.foreground),
            content = content,
        )
    }
}
