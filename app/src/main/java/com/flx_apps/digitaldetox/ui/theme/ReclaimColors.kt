package com.flx_apps.digitaldetox.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * What Reclaim's flat look needs beyond a Material scheme. Every screen is a tinted [page] with
 * plain [tile]s on it; a group's card is one color in two strengths, the stronger one as high as
 * what is left of its time.
 */
@Immutable
class ReclaimColors(
    /** What tints are mixed into: the scheme's own background, before the page was tinted. */
    private val base: Color,
    val page: Color,
    val tile: Color,
    /** A chip or a control on a [tile]. */
    val onTile: Color,
    /** The lock, as a surface, on it, and as text. */
    val lock: Color,
    val onLock: Color,
    val lockText: Color,
    /** On a group's bar: the time that is used, and the time the apps are gray. */
    val used: Color,
    val gray: Color,
) {
    /** [color] thinned out over the page's own white or black, [share] of it from 0 to 1. */
    fun tint(color: Color, share: Float): Color = mix(base, color, share)
}

/**
 * [share] of [over] on [under], channel by channel as the screens were designed, rather than
 * through the perceptual space Compose's own lerp takes, which comes out visibly lighter.
 */
internal fun mix(under: Color, over: Color, share: Float) = Color(
    red = under.red + (over.red - under.red) * share,
    green = under.green + (over.green - under.green) * share,
    blue = under.blue + (over.blue - under.blue) * share,
)

internal fun reclaimColorsOf(scheme: ColorScheme, dark: Boolean) = if (dark) ReclaimColors(
    base = scheme.background,
    page = scheme.background,
    tile = scheme.surfaceContainerHigh,
    onTile = scheme.surfaceContainer,
    lock = Color(0xFFFF9DBB),
    onLock = Color(0xFF48061F),
    lockText = Color(0xFFFF8FB0),
    used = scheme.surfaceBright,
    gray = Color(0xFF80838C),
) else ReclaimColors(
    base = scheme.background,
    page = scheme.surfaceContainerHigh,
    tile = scheme.surfaceContainerLowest,
    onTile = scheme.surfaceContainer,
    lock = Color(0xFF8F1040),
    onLock = Color.White,
    lockText = Color(0xFFA8123F),
    used = mix(scheme.surfaceContainerLowest, scheme.outlineVariant, 0.55f),
    gray = Color(0xFF868993),
)

/**
 * The scheme with its surfaces moved to where the look has them: the page takes the tint, and
 * whatever Material puts on a container sits on a [ReclaimColors.tile]. That way the screens that
 * are built from Material's own parts match the ones drawn by hand.
 */
internal fun ColorScheme.onPage(colors: ReclaimColors, dark: Boolean) = copy(
    background = colors.page,
    surface = colors.page,
    surfaceContainerLowest = colors.tile,
    surfaceContainerLow = colors.tile,
    surfaceContainer = colors.tile,
    surfaceContainerHigh = if (dark) surfaceContainerHighest else surfaceContainer,
    surfaceContainerHighest = if (dark) surfaceBright else surfaceContainerHighest,
)

val LocalReclaimColors = staticCompositionLocalOf<ReclaimColors> {
    error("No Reclaim colors: wrap the content in DetoxDroidTheme")
}

val MaterialTheme.reclaim: ReclaimColors
    @Composable @ReadOnlyComposable get() = LocalReclaimColors.current

/** An app bar is part of the page, scrolled or not. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun pageAppBarColors(): TopAppBarColors = TopAppBarDefaults.topAppBarColors(
    containerColor = MaterialTheme.colorScheme.background,
    scrolledContainerColor = MaterialTheme.colorScheme.background,
)
