package com.flx_apps.digitaldetox.ui.screens.main

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.ui.graphics.vector.ImageVector
import com.flx_apps.digitaldetox.R

/** The four pages behind the bar at the bottom of the app. */
enum class MainTab(@StringRes val label: Int, val icon: ImageVector) {
    TODAY(R.string.tab_today, Icons.Outlined.Schedule),
    GROUPS(R.string.tab_groups, Icons.Outlined.GridView),
    STATS(R.string.tab_stats, Icons.Outlined.BarChart),
    SETTINGS(R.string.tab_settings, Icons.Outlined.Tune),
}
