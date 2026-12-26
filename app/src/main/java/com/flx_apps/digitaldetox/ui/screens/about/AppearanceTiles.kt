package com.flx_apps.digitaldetox.ui.screens.about

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.flx_apps.digitaldetox.R
import com.flx_apps.digitaldetox.ui.theme.AppearanceSettings
import com.flx_apps.digitaldetox.ui.theme.AppearanceSettings.AppIcon
import com.flx_apps.digitaldetox.ui.theme.AppearanceSettings.ColorPalette
import com.flx_apps.digitaldetox.ui.theme.ReclaimSchemes
import com.flx_apps.digitaldetox.ui.theme.isAppInDarkTheme
import com.flx_apps.digitaldetox.ui.theme.previewRes

/** The scheme a palette puts on, for its swatch; null for the wallpaper's. */
@Composable
private fun ColorPalette.scheme(): ColorScheme? {
    val dark = isAppInDarkTheme()
    return when (this) {
        ColorPalette.AUTO -> null
        ColorPalette.RECLAIM -> if (dark) ReclaimSchemes.reclaimDark else ReclaimSchemes.reclaimLight
        ColorPalette.SUNSET -> if (dark) ReclaimSchemes.sunsetDark else ReclaimSchemes.sunsetLight
        ColorPalette.FOREST -> if (dark) ReclaimSchemes.forestDark else ReclaimSchemes.forestLight
        ColorPalette.GRAPE -> if (dark) ReclaimSchemes.grapeDark else ReclaimSchemes.grapeLight
        ColorPalette.MIDNIGHT -> if (dark) ReclaimSchemes.midnightDark else ReclaimSchemes.midnightLight
        ColorPalette.GRAPHITE -> if (dark) ReclaimSchemes.graphiteDark else ReclaimSchemes.graphiteLight
    }
}

@get:StringRes
private val ColorPalette.labelRes: Int
    get() = when (this) {
        ColorPalette.AUTO -> R.string.appearance_palette_auto
        ColorPalette.RECLAIM -> R.string.appearance_palette_reclaim
        ColorPalette.SUNSET -> R.string.appearance_palette_sunset
        ColorPalette.FOREST -> R.string.appearance_palette_forest
        ColorPalette.GRAPE -> R.string.appearance_palette_grape
        ColorPalette.MIDNIGHT -> R.string.appearance_palette_midnight
        ColorPalette.GRAPHITE -> R.string.appearance_palette_graphite
    }

@get:StringRes
private val AppIcon.labelRes: Int
    get() = when (this) {
        AppIcon.RECLAIM -> R.string.appearance_palette_reclaim
        AppIcon.SUNSET -> R.string.appearance_palette_sunset
        AppIcon.FOREST -> R.string.appearance_palette_forest
        AppIcon.GRAPE -> R.string.appearance_palette_grape
        AppIcon.MIDNIGHT -> R.string.appearance_palette_midnight
        AppIcon.GRAPHITE -> R.string.appearance_palette_graphite
    }

/** One choice in a row of a few: a picture, with a ring around the picked one. */
@Composable
private fun RowScope.Choice(
    label: String,
    selected: Boolean,
    shape: Shape,
    onClick: () -> Unit,
    picture: @Composable () -> Unit,
) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .clip(shape)
                .border(3.dp, if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent, shape)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .semantics { contentDescription = label }
        ) { picture() }
    }
}

/** The app's colors: the wallpaper's, or one of Reclaim's palettes. */
@Composable
internal fun PaletteTile() {
    val current by AppearanceSettings.palette.collectAsState()
    ChoiceRow(
        title = stringResource(id = R.string.appearance_palette), picked = stringResource(id = current.labelRes)
    ) {
        Row(modifier = Modifier.selectableGroup()) {
            ColorPalette.entries.forEach { palette ->
                Choice(
                    label = stringResource(palette.labelRes),
                    selected = palette == current,
                    shape = CircleShape,
                    onClick = { AppearanceSettings.setPalette(palette) },
                ) {
                    val scheme = palette.scheme()
                    if (scheme == null) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape)
                        ) {
                            Icon(
                                Icons.Default.Wallpaper, contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp)
                            )
                        }
                    } else {
                        // the main color on one half, the two that go with it on the other
                        Row(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                        ) {
                            Swatch(scheme.primary)
                            Column(modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .background(scheme.tertiary)
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .background(scheme.secondaryContainer)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.Swatch(color: Color) = Box(
    modifier = Modifier
        .weight(1f)
        .fillMaxHeight()
        .background(color)
)

/** True black behind the dark theme, for OLED screens. */
@Composable
internal fun PureBlackTile() {
    val pureBlack by AppearanceSettings.pureBlack.collectAsState()
    SwitchTile(
        title = stringResource(id = R.string.appearance_pureBlack),
        subtitle = stringResource(id = R.string.appearance_pureBlack_subtitle),
        checked = pureBlack,
        onCheckedChange = AppearanceSettings::setPureBlack
    )
}

/** The launcher icon, one per palette. */
@Composable
internal fun AppIconTile() {
    val context = LocalContext.current
    val current by AppearanceSettings.appIcon.collectAsState()
    ChoiceRow(
        title = stringResource(id = R.string.appearance_appIcon), picked = stringResource(id = current.labelRes)
    ) {
        Row(modifier = Modifier.selectableGroup()) {
            AppIcon.entries.forEach { icon ->
                Choice(
                    label = stringResource(icon.labelRes),
                    selected = icon == current,
                    shape = RoundedCornerShape(16.dp),
                    onClick = { if (icon != current) AppearanceSettings.setAppIcon(context, icon) },
                ) {
                    Image(
                        painter = painterResource(icon.previewRes),
                        contentDescription = null,
                        modifier = Modifier.size(38.dp)
                    )
                }
            }
        }
        Text(
            text = stringResource(id = R.string.appearance_appIcon_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}
