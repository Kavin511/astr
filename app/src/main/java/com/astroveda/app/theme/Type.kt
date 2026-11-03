package com.astroveda.app.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.astroveda.app.R

/**
 * Brand type system:
 *   - [Serif] = Spectral — a warm, editorial serif used for display + headline
 *     styles (the "Astr" wordmark, screen titles). Gives the app a premium,
 *     celestial character distinct from stock system fonts.
 *   - [Sans] = Poppins — a clean geometric sans for titles, body, labels, and
 *     dense UI (tables, chat) where legibility matters most.
 *
 * Fonts are bundled (res/font, OFL) so rendering is consistent offline with no
 * runtime download.
 */
private val Serif = FontFamily(
    Font(R.font.spectral_semibold, FontWeight.SemiBold),
    Font(R.font.spectral_bold, FontWeight.Bold),
)

private val Sans = FontFamily(
    Font(R.font.poppins_regular, FontWeight.Normal),
    Font(R.font.poppins_medium, FontWeight.Medium),
    Font(R.font.poppins_semibold, FontWeight.SemiBold),
)

val Typography =
    Typography(
        displayLarge =
            TextStyle(
                fontFamily = Serif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 48.sp,
                lineHeight = 56.sp,
                letterSpacing = (-0.5).sp,
            ),
        displayMedium =
            TextStyle(
                fontFamily = Serif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 36.sp,
                lineHeight = 44.sp,
                letterSpacing = (-0.25).sp,
            ),
        displaySmall =
            TextStyle(
                fontFamily = Serif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 28.sp,
                lineHeight = 36.sp,
            ),
        headlineLarge =
            TextStyle(
                fontFamily = Serif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 27.sp,
                lineHeight = 34.sp,
            ),
        headlineMedium =
            TextStyle(
                fontFamily = Serif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 23.sp,
                lineHeight = 30.sp,
            ),
        headlineSmall =
            TextStyle(
                fontFamily = Serif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 20.sp,
                lineHeight = 28.sp,
            ),
        // Titles + body + labels use Poppins for maximum UI legibility.
        titleLarge =
            TextStyle(
                fontFamily = Sans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 19.sp,
                lineHeight = 26.sp,
            ),
        titleMedium =
            TextStyle(
                fontFamily = Sans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 17.sp,
                lineHeight = 24.sp,
            ),
        titleSmall =
            TextStyle(
                fontFamily = Sans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                lineHeight = 22.sp,
                letterSpacing = 0.1.sp,
            ),
        bodyLarge =
            TextStyle(
                fontFamily = Sans,
                fontWeight = FontWeight.Normal,
                fontSize = 16.sp,
                lineHeight = 25.sp,
                letterSpacing = 0.1.sp,
            ),
        bodyMedium =
            TextStyle(
                fontFamily = Sans,
                fontWeight = FontWeight.Normal,
                fontSize = 14.5.sp,
                lineHeight = 21.sp,
                letterSpacing = 0.1.sp,
            ),
        bodySmall =
            TextStyle(
                fontFamily = Sans,
                fontWeight = FontWeight.Normal,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                letterSpacing = 0.1.sp,
            ),
        labelLarge =
            TextStyle(
                fontFamily = Sans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                letterSpacing = 0.1.sp,
            ),
        labelMedium =
            TextStyle(
                fontFamily = Sans,
                fontWeight = FontWeight.Medium,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                letterSpacing = 0.2.sp,
            ),
        labelSmall =
            TextStyle(
                fontFamily = Sans,
                fontWeight = FontWeight.Medium,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                letterSpacing = 0.2.sp,
            ),
    )

/** [Typography] in the system font, used for every app language except English. */
val SystemFontTypography =
    Typography.run {
        copy(
            displayLarge = displayLarge.copy(fontFamily = FontFamily.Default),
            displayMedium = displayMedium.copy(fontFamily = FontFamily.Default),
            displaySmall = displaySmall.copy(fontFamily = FontFamily.Default),
            headlineLarge = headlineLarge.copy(fontFamily = FontFamily.Default),
            headlineMedium = headlineMedium.copy(fontFamily = FontFamily.Default),
            headlineSmall = headlineSmall.copy(fontFamily = FontFamily.Default),
            titleLarge = titleLarge.copy(fontFamily = FontFamily.Default),
            titleMedium = titleMedium.copy(fontFamily = FontFamily.Default),
            titleSmall = titleSmall.copy(fontFamily = FontFamily.Default),
            bodyLarge = bodyLarge.copy(fontFamily = FontFamily.Default),
            bodyMedium = bodyMedium.copy(fontFamily = FontFamily.Default),
            bodySmall = bodySmall.copy(fontFamily = FontFamily.Default),
            labelLarge = labelLarge.copy(fontFamily = FontFamily.Default),
            labelMedium = labelMedium.copy(fontFamily = FontFamily.Default),
            labelSmall = labelSmall.copy(fontFamily = FontFamily.Default),
        )
    }
