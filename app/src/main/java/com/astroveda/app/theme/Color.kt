package com.astroveda.app.theme

import androidx.compose.ui.graphics.Color

/**
 * "Parchment White & Amber" — a Vedic-astrology palette.
 *
 * Identity is a clean, white-dominant canvas with confident amber-gold accents.
 * Yellow is used *proportionally* — CTAs, selected states, small highlights,
 * and brand touches — never as a large surface fill. Text on yellow is always
 * dark ink to keep contrast comfortable (WCAG AA at normal weight).
 *
 * Dark mode keeps the same amber accent (it pops on ink) over a near-black
 * surface stack. Amber shifts slightly warmer in dark to feel like lamp-light.
 */

// -- Primary: Amber / Gold -------------------------------------------------
// Anchor at #F5B800 — a rich golden amber that reads as ceremonial without
// tipping into caution-yellow. Tuned so onPrimary = dark ink passes contrast.
val Amber40 = Color(0xFFF5B800) // light primary — CTA fill
val Amber30 = Color(0xFFC99400) // pressed / on-container ink
val Amber20 = Color(0xFF8A6500) // deep amber — onSecondaryContainer text
val Amber10 = Color(0xFF3E2D00) // near-brown ink for onPrimary in dark
val Amber80 = Color(0xFFFFD24A) // dark primary — brighter for dark surfaces
val Amber90 = Color(0xFFFFE9A8) // light primary container (soft honey fill)
val Amber95 = Color(0xFFFFF4D1) // subtle highlight background

// -- Tertiary: Warm Saffron (used sparingly for emphasis) ------------------
val Saffron40 = Color(0xFFB35A00)
val Saffron80 = Color(0xFFFFB877)
val Saffron90 = Color(0xFFFFDCC2)
val Saffron20 = Color(0xFF4A2400)

// -- Neutrals: white-weighted light stack, ink-weighted dark stack ---------
val White = Color(0xFFFFFFFF)
val Snow99 = Color(0xFFFDFDFC) // background — barely warm white
val Snow97 = Color(0xFFF7F6F3) // surface variant (cards / chips)
val Snow94 = Color(0xFFEEECE6) // surfaceContainerHigh — dividers, hover
val Snow90 = Color(0xFFE3E1DA) // outlineVariant

val Ink10 = Color(0xFF111111) // dark background
val Ink15 = Color(0xFF171717) // dark surface
val Ink20 = Color(0xFF1E1E1E) // dark surface variant
val Ink25 = Color(0xFF262626) // surfaceContainerHigh (dark)
val Ink30 = Color(0xFF2E2E2E)

val OnSnow10 = Color(0xFF161616) // primary text on light — near-black
val OnSnow30 = Color(0xFF3A3A3A) // secondary text on light — darkened for legibility
val OnSnow50 = Color(0xFF5A5A5A) // tertiary text / outline

val OnInk95 = Color(0xFFF2F2F0)
val OnInk80 = Color(0xFFCFCFCB)
val OnInk60 = Color(0xFF9C9C97)

// -- Error -----------------------------------------------------------------
val VedicError40 = Color(0xFFB3261E)
val VedicError80 = Color(0xFFF2B8B5)
val VedicErrorContainerLight = Color(0xFFF9DEDC)
val VedicErrorContainerDark = Color(0xFF601410)

// -- Chart-specific accents (used by NorthIndianChart) ---------------------
// Not part of the Material color scheme; exposed so the chart geometry can
// stay on-brand regardless of container surface.
val ChartLineLight = Color(0xFF1A1A1A) // near-black diagram strokes on white
val ChartLineDark = Color(0xFFF2F2F0)  // near-white strokes on ink
val ChartAccent = Color(0xFFF5B800)    // amber — rashi numerals / lagna marker
val ChartPlanetLight = Color(0xFF8A6500) // deep amber — planet glyphs on light
val ChartPlanetDark = Color(0xFFFFD24A)  // bright amber — planet glyphs on dark
