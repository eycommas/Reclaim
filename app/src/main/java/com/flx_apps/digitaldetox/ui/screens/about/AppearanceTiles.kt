package com.flx_apps.digitaldetox.ui.screens.about

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.flx_apps.digitaldetox.R
import com.flx_apps.digitaldetox.ui.theme.AppearanceSettings
import com.flx_apps.digitaldetox.ui.theme.AppearanceSettings.AppIcon
import com.flx_apps.digitaldetox.ui.theme.AppearanceSettings.ColorPalette

/** The colors of each palette's swatch: the icon's gradient, light to dark corner. */
private val ColorPalette.swatch: List<Color>
    get() = when (this) {
        ColorPalette.AUTO -> emptyList()
        ColorPalette.RECLAIM -> listOf(Color(0xFF6143F5), Color(0xFF1277CF), Color(0xFF21DA98))
        ColorPalette.SUNSET -> listOf(Color(0xFF7B2FF7), Color(0xFFF5487F), Color(0xFFFFB347))
        ColorPalette.FOREST -> listOf(Color(0xFF0B3D2E), Color(0xFF1F7A4D), Color(0xFF8BD17C))
        ColorPalette.GRAPE -> listOf(Color(0xFF3A1C71), Color(0xFFA43BC2), Color(0xFFFF6F91))
        ColorPalette.MIDNIGHT -> listOf(Color(0xFF0F1A3D), Color(0xFF1E3A8A), Color(0xFF38BDF8))
        ColorPalette.GRAPHITE -> listOf(Color(0xFF2B2E35), Color(0xFF4B515C), Color(0xFF9AA1AD))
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

@get:DrawableRes
private val AppIcon.previewRes: Int
    get() = when (this) {
        AppIcon.RECLAIM -> R.drawable.icon_preview_reclaim
        AppIcon.SUNSET -> R.drawable.icon_preview_sunset
        AppIcon.FOREST -> R.drawable.icon_preview_forest
        AppIcon.GRAPE -> R.drawable.icon_preview_grape
        AppIcon.MIDNIGHT -> R.drawable.icon_preview_midnight
        AppIcon.GRAPHITE -> R.drawable.icon_preview_graphite
    }

/** One choice in a row: a picture with a ring when picked, its name below. */
@Composable
private fun Choice(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    picture: @Composable () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(68.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(52.dp)
                .border(
                    width = 2.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    shape = CircleShape
                )
                .padding(4.dp)
        ) {
            picture()
            if (selected) {
                Icon(
                    Icons.Default.Check, contentDescription = null, tint = Color.White,
                    modifier = Modifier
                        .size(18.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                        .padding(2.dp)
                        .align(Alignment.BottomEnd)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

/** The app's colors: the wallpaper's, or one of Reclaim's palettes. */
@Composable
internal fun PaletteTile() {
    val current by AppearanceSettings.palette.collectAsState()
    ListItem(
        headlineContent = { Text(stringResource(id = R.string.appearance_palette)) },
        leadingContent = { Icon(Icons.Default.ColorLens, contentDescription = null) },
        supportingContent = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .padding(top = 8.dp)
                    .horizontalScroll(rememberScrollState())
            ) {
                ColorPalette.entries.forEach { palette ->
                    Choice(
                        label = stringResource(palette.labelRes),
                        selected = palette == current,
                        onClick = { AppearanceSettings.setPalette(palette) },
                    ) {
                        val swatch = palette.swatch
                        if (swatch.isEmpty()) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Icon(Icons.Default.Wallpaper, contentDescription = null)
                            }
                        } else {
                            Box(
                                Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(swatch))
                            )
                        }
                    }
                }
            }
        }
    )
}

/** True black behind the dark theme, for OLED screens. */
@Composable
internal fun PureBlackTile() {
    val pureBlack by AppearanceSettings.pureBlack.collectAsState()
    ListItem(
        headlineContent = { Text(stringResource(id = R.string.appearance_pureBlack)) },
        supportingContent = { Text(stringResource(id = R.string.appearance_pureBlack_subtitle)) },
        leadingContent = { Icon(Icons.Default.Contrast, contentDescription = null) },
        trailingContent = {
            Switch(checked = pureBlack, onCheckedChange = AppearanceSettings::setPureBlack)
        },
        modifier = Modifier.clickable { AppearanceSettings.setPureBlack(!pureBlack) }
    )
}

/** The launcher icon, one per palette. */
@Composable
internal fun AppIconTile() {
    val context = LocalContext.current
    val current by AppearanceSettings.appIcon.collectAsState()
    ListItem(
        headlineContent = { Text(stringResource(id = R.string.appearance_appIcon)) },
        leadingContent = { Icon(Icons.Default.Apps, contentDescription = null) },
        supportingContent = {
            Column {
                Text(stringResource(id = R.string.appearance_appIcon_subtitle))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .horizontalScroll(rememberScrollState())
                ) {
                    AppIcon.entries.forEach { icon ->
                        Choice(
                            label = stringResource(icon.labelRes),
                            selected = icon == current,
                            onClick = {
                                if (icon != current) AppearanceSettings.setAppIcon(context, icon)
                            },
                        ) {
                            Image(
                                painter = painterResource(icon.previewRes),
                                contentDescription = null,
                                modifier = Modifier.size(44.dp)
                            )
                        }
                    }
                }
            }
        }
    )
}
