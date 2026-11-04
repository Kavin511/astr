package com.astroveda.app.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import com.astroveda.app.data.AstroSettings

/**
 * Vedic-astrology app theme.
 *
 * Identity: white-dominant surfaces, amber-gold accents. Yellow is applied
 * proportionally — as `primary` (CTA fill, FABs, selection) and as
 * `primaryContainer` (soft honey highlights). It is deliberately NOT the
 * background, so screens read as clean white with confident brand touches.
 *
 * Dynamic color is disabled: the brand palette is load-bearing and
 * wallpaper-derived schemes routinely undermine it.
 *
 * Keep the composable name [MyApplicationTheme] — MainActivity depends on it.
 */

private val DarkColorScheme =
    darkColorScheme(
        // Amber remains primary in dark, brightened for surface contrast.
        primary = Amber80,
        onPrimary = Amber10,
        primaryContainer = Amber20,
        onPrimaryContainer = Amber90,
        // Secondary = neutral chrome so UI structure doesn't compete with amber.
        secondary = OnInk80,
        onSecondary = Ink10,
        secondaryContainer = Ink25,
        onSecondaryContainer = OnInk95,
        tertiary = Saffron80,
        onTertiary = Saffron20,
        tertiaryContainer = Saffron20,
        onTertiaryContainer = Saffron90,
        background = Ink10,
        onBackground = OnInk95,
        surface = Ink15,
        onSurface = OnInk95,
        surfaceVariant = Ink20,
        onSurfaceVariant = OnInk80,
        // Full container stack so Card/Surface defaults use the ink neutrals
        // rather than Material's baseline (purple-tinted) fallback.
        surfaceContainerLowest = Ink10,
        surfaceContainerLow = Ink15,
        surfaceContainer = Ink20,
        surfaceContainerHigh = Ink25,
        surfaceContainerHighest = Ink30,
        outline = OnInk60,
        outlineVariant = Ink30,
        error = VedicError80,
        onError = Ink10,
        errorContainer = VedicErrorContainerDark,
        onErrorContainer = VedicError80,
    )

private val LightColorScheme =
    lightColorScheme(
        // Amber is the CTA color; dark ink sits on it for accessible contrast.
        primary = Amber40,
        onPrimary = Amber10,
        primaryContainer = Amber90,
        onPrimaryContainer = Amber20,
        // Secondary = neutral graphite for chrome (icons, non-CTA buttons).
        secondary = OnSnow10,
        onSecondary = White,
        secondaryContainer = Snow94,
        onSecondaryContainer = OnSnow10,
        tertiary = Saffron40,
        onTertiary = White,
        tertiaryContainer = Saffron90,
        onTertiaryContainer = Saffron20,
        // White-dominant surface stack — background is pure-ish white.
        background = White,
        onBackground = OnSnow10,
        surface = White,
        onSurface = OnSnow10,
        surfaceVariant = Snow97,
        onSurfaceVariant = OnSnow30,
        // Full container stack so Card/Surface defaults land on the warm-white
        // neutrals instead of Material's baseline purple (#E6E0E9) fallback —
        // which was tinting the birth-details / Match cards lavender.
        surfaceContainerLowest = White,
        surfaceContainerLow = Snow99,
        surfaceContainer = Snow97,
        surfaceContainerHigh = Snow94,
        surfaceContainerHighest = Snow90,
        outline = OnSnow50,
        outlineVariant = Snow90,
        error = VedicError40,
        onError = White,
        errorContainer = VedicErrorContainerLight,
        onErrorContainer = VedicError40,
    )

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val typography = if (AstroSettings.language == AstroSettings.Language.ENGLISH) Typography else SystemFontTypography
    MaterialTheme(colorScheme = colorScheme, typography = typography, content = content)
}
