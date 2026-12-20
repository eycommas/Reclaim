package com.flx_apps.digitaldetox.ui.theme

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import com.flx_apps.digitaldetox.R
import com.flx_apps.digitaldetox.ui.theme.AppearanceSettings.AppIcon

/** The full icon, rounded, as the app shows it on its own screens and in the icon picker. */
@get:DrawableRes
val AppIcon.previewRes: Int
    get() = when (this) {
        AppIcon.RECLAIM -> R.drawable.icon_preview_reclaim
        AppIcon.SUNSET -> R.drawable.icon_preview_sunset
        AppIcon.FOREST -> R.drawable.icon_preview_forest
        AppIcon.GRAPE -> R.drawable.icon_preview_grape
        AppIcon.MIDNIGHT -> R.drawable.icon_preview_midnight
        AppIcon.GRAPHITE -> R.drawable.icon_preview_graphite
    }

/** The icon the user picked for the launcher, so the app's own screens show the same one. */
@Composable
fun appIconPainter(): Painter {
    val icon by AppearanceSettings.appIcon.collectAsState()
    return painterResource(icon.previewRes)
}
