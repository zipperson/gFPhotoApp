package com.frame.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// --- Siyot palette, taken from the logo ---------------------------------------
//
// The logo is a warm, toasted-brown camera on cream. The app uses it in two
// settings:
//  - Light surfaces (style picker, gallery, sheets, menus): cream background,
//    espresso text, brown as the action colour.
//  - Over the live camera: a dark espresso glass, with a light amber as the
//    action colour so it stays readable on any scene.

/** Page background. */
val SiyotCream = Color(0xFFF9F2DF)

/** Cards, chips and quiet fills on cream. */
val SiyotSand = Color(0xFFEBD8B7)

/** Borders and secondary accents on cream. */
val SiyotCaramel = Color(0xFFB4713D)

/** The action colour on light surfaces: buttons, links, selection. */
val SiyotBrown = Color(0xFF7B4422)

/** Text on light surfaces, and the base of the camera glass. */
val SiyotEspresso = Color(0xFF3E2110)

// Semantic colours over the camera preview. Each means one thing everywhere:
//   amber (FrameAccent) = act on this     white = reference (grid, level)
//   green (FrameGreen)  = done / ready    teal  (FrameAi) = AI suggestion

/** Action colour over the preview: the logo's highlight, lightened for contrast. */
val FrameAccent = Color(0xFFF0B46A)
val FrameWhite = Color(0xFFFFFFFF)
val FrameBlack = Color(0xFF000000)
val FrameGreen = Color(0xFF8BC47A)
val FrameAi = Color(0xFF7CCFC8)

/**
 * One light, warm scheme from the logo. The camera screen draws its own dark
 * glass over the preview, so the viewfinder stays dark whatever this says.
 */
private val SiyotColorScheme = lightColorScheme(
    primary = SiyotBrown,
    onPrimary = SiyotCream,
    primaryContainer = SiyotSand,
    onPrimaryContainer = SiyotEspresso,
    secondary = SiyotCaramel,
    onSecondary = SiyotCream,
    background = SiyotCream,
    onBackground = SiyotEspresso,
    surface = SiyotCream,
    onSurface = SiyotEspresso,
    surfaceVariant = SiyotSand,
    onSurfaceVariant = SiyotEspresso,
    surfaceContainerLowest = SiyotCream,
    surfaceContainerLow = SiyotCream,
    surfaceContainer = SiyotCream,
    surfaceContainerHigh = SiyotCream,
    surfaceContainerHighest = SiyotSand,
    outline = SiyotCaramel,
    outlineVariant = SiyotSand,
)

@Composable
fun FrameTheme(
    @Suppress("UNUSED_PARAMETER") darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = SiyotColorScheme,
        typography = FrameTypography,
        content = content,
    )
}
