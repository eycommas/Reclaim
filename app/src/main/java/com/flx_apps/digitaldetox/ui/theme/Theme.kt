package com.flx_apps.digitaldetox.ui.theme

import android.graphics.Color
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = Purple80, secondary = PurpleGrey80, tertiary = Pink80
)

private val LightColorScheme = lightColorScheme(
    primary = Purple40, secondary = PurpleGrey40, tertiary = Pink40
)

/**
 * The dark scheme on true black: the background and the lowest surfaces turn off the pixels of an
 * OLED screen, the containers above them step up in small, neutral greys so cards still stand out.
 */
private fun ColorScheme.pureBlack(): ColorScheme = copy(
    background = ComposeColor.Black,
    surface = ComposeColor.Black,
    surfaceDim = ComposeColor.Black,
    surfaceContainerLowest = ComposeColor.Black,
    surfaceContainerLow = ComposeColor(0xFF0B0B0B),
    surfaceContainer = ComposeColor(0xFF121212),
    surfaceContainerHigh = ComposeColor(0xFF1A1A1A),
    surfaceContainerHighest = ComposeColor(0xFF222222),
    surfaceBright = ComposeColor(0xFF2A2A2A),
    surfaceVariant = ComposeColor(0xFF1C1C1C),
    inverseOnSurface = ComposeColor.Black,
)

/** Everything is round: cards, sheets and dialogs share the generous corners of the tiles. */
private val DetoxDroidShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/**
 * Whether the app is in its dark theme: the user's choice, or the system's when they have not made
 * one.
 */
@Composable
fun isAppInDarkTheme(): Boolean {
    val mode by AppearanceSettings.themeMode.collectAsState()
    return when (mode) {
        AppearanceSettings.ThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppearanceSettings.ThemeMode.LIGHT -> false
        AppearanceSettings.ThemeMode.DARK -> true
    }
}

/**
 * The app's theme. Activities draw edge to edge (see `enableEdgeToEdge`), and the screens' app bars
 * reach under the status bar; the system bar icons follow [darkTheme] rather than the system's
 * night mode, since the two differ once the user picks a theme ([AppearanceSettings]).
 * @param syncSystemBars whether to set the system bar styles of the hosting activity. Screens that
 * style their bars themselves pass false.
 */
@Composable
fun DetoxDroidTheme(
    darkTheme: Boolean = isAppInDarkTheme(),
    // Dynamic color is available on Android 12+
    dynamicColor: Boolean = true,
    syncSystemBars: Boolean = true,
    content: @Composable () -> Unit
) {
    if (syncSystemBars) SystemBarsFollowTheme(darkTheme)
    val palette by AppearanceSettings.palette.collectAsState()
    val pureBlack by AppearanceSettings.pureBlack.collectAsState()
    val context = LocalContext.current
    val base = when (palette) {
        AppearanceSettings.ColorPalette.AUTO ->
            if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                if (darkTheme) ReclaimSchemes.reclaimDark else ReclaimSchemes.reclaimLight
            }
        AppearanceSettings.ColorPalette.RECLAIM ->
            if (darkTheme) ReclaimSchemes.reclaimDark else ReclaimSchemes.reclaimLight
        AppearanceSettings.ColorPalette.SUNSET ->
            if (darkTheme) ReclaimSchemes.sunsetDark else ReclaimSchemes.sunsetLight
        AppearanceSettings.ColorPalette.FOREST ->
            if (darkTheme) ReclaimSchemes.forestDark else ReclaimSchemes.forestLight
        AppearanceSettings.ColorPalette.GRAPE ->
            if (darkTheme) ReclaimSchemes.grapeDark else ReclaimSchemes.grapeLight
        AppearanceSettings.ColorPalette.MIDNIGHT ->
            if (darkTheme) ReclaimSchemes.midnightDark else ReclaimSchemes.midnightLight
        AppearanceSettings.ColorPalette.GRAPHITE ->
            if (darkTheme) ReclaimSchemes.graphiteDark else ReclaimSchemes.graphiteLight
    }
    val scheme = if (darkTheme && pureBlack) base.pureBlack() else base
    val colors = remember(scheme, darkTheme) { reclaimColorsOf(scheme, darkTheme) }

    CompositionLocalProvider(LocalReclaimColors provides colors) {
        MaterialTheme(
            colorScheme = remember(scheme, colors) { scheme.onPage(colors, darkTheme) },
            typography = Typography,
            shapes = DetoxDroidShapes,
            content = content
        )
    }
}

/**
 * Re-applies the edge-to-edge setup of the hosting activity, if any, with the theme's own notion
 * of dark, so status bar icons stay readable on a dark app in a light system and the other way
 * round. The scrims are the defaults of `enableEdgeToEdge`, which keeps them private.
 */
@Composable
private fun SystemBarsFollowTheme(darkTheme: Boolean) {
    val activity = LocalActivity.current as? ComponentActivity ?: return
    LaunchedEffect(activity, darkTheme) {
        activity.enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
            navigationBarStyle = SystemBarStyle.auto(LightScrim, DarkScrim) { darkTheme }
        )
    }
}

private val LightScrim = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
private val DarkScrim = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
