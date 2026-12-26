package com.flx_apps.digitaldetox.ui.screens.main

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.flx_apps.digitaldetox.ui.screens.about.SettingsTab
import com.flx_apps.digitaldetox.ui.screens.home.DroidCaughtOverlay
import com.flx_apps.digitaldetox.ui.screens.home.HomeSnackbars
import com.flx_apps.digitaldetox.ui.screens.home.TodayTab
import com.flx_apps.digitaldetox.ui.screens.home.rememberSleepyDroidState
import com.flx_apps.digitaldetox.ui.screens.nav_host.NavViewModel
import com.flx_apps.digitaldetox.ui.screens.rule_groups.GroupsTab
import com.flx_apps.digitaldetox.ui.screens.usage_stats.StatsTab
import com.flx_apps.digitaldetox.ui.theme.reclaim
import com.flx_apps.digitaldetox.ui.widgets.StatusBarStrip

/**
 * The start of the app: its four pages and the bar that switches between them. Which one is open
 * is kept by [NavViewModel], so a link from a widget or another screen can lead to any of them.
 */
@Composable
fun MainScreen(navViewModel: NavViewModel = NavViewModel.navViewModel()) {
    val tab = navViewModel.tab
    val snackbarHostState = remember { SnackbarHostState() }
    val droidState = rememberSleepyDroidState()
    val pages = rememberSaveableStateHolder()
    // back leads to the first page before it leaves the app
    BackHandler(enabled = tab != MainTab.TODAY) { navViewModel.openTab(MainTab.TODAY) }
    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f)) {
                AnimatedContent(
                    targetState = tab,
                    transitionSpec = {
                        fadeIn(tween(180, delayMillis = 60)) togetherWith fadeOut(tween(60))
                    },
                    label = "tab",
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    pages.SaveableStateProvider(page.name) {
                        when (page) {
                            MainTab.TODAY -> TodayTab()
                            MainTab.GROUPS -> Box {
                                GroupsTab()
                                StatusBarStrip()
                            }

                            MainTab.STATS -> Box {
                                StatsTab()
                                StatusBarStrip()
                            }

                            MainTab.SETTINGS -> Box { SettingsTab(droidState) }
                        }
                    }
                }
                SnackbarHost(snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
            }
            TabBar(selected = tab, onSelected = navViewModel::openTab)
        }
        DroidCaughtOverlay(droidState)
    }
    HomeSnackbars(snackbarHostState)
}

@Composable
private fun TabBar(selected: MainTab, onSelected: (MainTab) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.reclaim.tile)
            .navigationBarsPadding()
            .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)
            .selectableGroup()
    ) {
        MainTab.entries.forEach { tab ->
            val on = tab == selected
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier
                    .weight(1f)
                    .selectable(
                        selected = on,
                        role = Role.Tab,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onSelected(tab) }
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(width = 60.dp, height = 32.dp)
                        .background(if (on) colors.secondaryContainer else Color.Transparent, CircleShape)
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = null,
                        tint = if (on) colors.onSecondaryContainer else colors.onSurfaceVariant,
                        modifier = Modifier.size(23.dp)
                    )
                }
                Text(
                    text = stringResource(id = tab.label),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (on) FontWeight.Bold else null,
                    color = if (on) colors.onSurface else colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
