package com.flx_apps.digitaldetox.ui.screens.reels

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.flx_apps.digitaldetox.R
import com.flx_apps.digitaldetox.reels.ReelsSettings
import com.flx_apps.digitaldetox.reels.ReelsStore
import com.flx_apps.digitaldetox.ui.screens.nav_host.NavViewModel
import com.flx_apps.digitaldetox.ui.widgets.SectionHeader
import com.flx_apps.digitaldetox.ui.widgets.SettingsGroup

/** The names of the apps whose reels Reclaim recognises, for the list on the screen. */
private val SUPPORTED_APP_NAMES = linkedMapOf(
    "com.instagram.android" to "Instagram",
    "com.instagram.lite" to "Instagram Lite",
    "com.google.android.youtube" to "YouTube Shorts",
    "com.zhiliaoapp.musically" to "TikTok",
    "com.facebook.katana" to "Facebook",
    "com.snapchat.android" to "Snapchat",
)

/**
 * The reels feature's settings, the same for every group: counting, how a group with "Limit reels"
 * on holds reels back (a daily number, or every one), what a group's lock does to an app with
 * reels, Instagram's direct messages, and the counter on screen with Curbox's look options.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReelsSettingsScreen(navViewModel: NavViewModel = NavViewModel.navViewModel()) {
    val counting by ReelsSettings.counting.collectAsState()
    val lockOnlyReels by ReelsSettings.lockOnlyReels.collectAsState()
    val allowDm by ReelsSettings.allowDmReels.collectAsState()
    val showCounter by ReelsSettings.showCounter.collectAsState()
    val blockAll by ReelsSettings.blockAll.collectAsState()
    val dailyLimit by ReelsSettings.dailyLimit.collectAsState()
    val counterConfig by ReelsSettings.counter.collectAsState()
    val context = LocalContext.current
    ReelsStore.init(context)
    val today = ReelsStore.countToday()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.reels_title)) },
                navigationIcon = {
                    IconButton(onClick = { navViewModel.onBackPress() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back))
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item {
                Text(
                    stringResource(R.string.reels_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
                SettingsGroup {
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.reels_counting)) },
                        supportingContent = {
                            Text(stringResource(R.string.reels_counting_subtitle, today))
                        },
                        trailingContent = { Switch(checked = counting, onCheckedChange = ReelsSettings::setCounting) },
                        modifier = Modifier.clickable { ReelsSettings.setCounting(!counting) }
                    )
                }

                SectionHeader(stringResource(R.string.reels_limitSection))
                Text(
                    stringResource(R.string.reels_limitSection_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp)
                )
                SettingsGroup {
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.reels_mode_daily)) },
                        supportingContent = { Text(stringResource(R.string.reels_mode_daily_subtitle)) },
                        leadingContent = { RadioButton(selected = !blockAll, onClick = null) },
                        modifier = Modifier.selectable(selected = !blockAll) { ReelsSettings.setBlockAll(false) }
                    )
                    if (!blockAll) {
                        DailyLimitField(limit = dailyLimit, counting = counting)
                    }
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.reels_mode_block)) },
                        supportingContent = { Text(stringResource(R.string.reels_mode_block_subtitle)) },
                        leadingContent = { RadioButton(selected = blockAll, onClick = null) },
                        modifier = Modifier.selectable(selected = blockAll) { ReelsSettings.setBlockAll(true) }
                    )
                }

                SectionHeader(stringResource(R.string.reels_whenLocked))
                SettingsGroup {
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.reels_whenLocked_wholeApp)) },
                        supportingContent = { Text(stringResource(R.string.reels_whenLocked_wholeApp_subtitle)) },
                        leadingContent = { RadioButton(selected = !lockOnlyReels, onClick = null) },
                        modifier = Modifier.selectable(selected = !lockOnlyReels) { ReelsSettings.setLockOnlyReels(false) }
                    )
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.reels_whenLocked_onlyReels)) },
                        supportingContent = { Text(stringResource(R.string.reels_whenLocked_onlyReels_subtitle)) },
                        leadingContent = { RadioButton(selected = lockOnlyReels, onClick = null) },
                        modifier = Modifier.selectable(selected = lockOnlyReels) { ReelsSettings.setLockOnlyReels(true) }
                    )
                }

                SectionHeader(stringResource(R.string.reels_exceptions))
                SettingsGroup {
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.reels_allowDm)) },
                        supportingContent = { Text(stringResource(R.string.reels_allowDm_subtitle)) },
                        trailingContent = { Switch(checked = allowDm, onCheckedChange = ReelsSettings::setAllowDmReels) },
                        modifier = Modifier.clickable { ReelsSettings.setAllowDmReels(!allowDm) }
                    )
                }

                SectionHeader(stringResource(R.string.reels_showCounter))
                SettingsGroup {
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.reels_showCounter)) },
                        supportingContent = { Text(stringResource(R.string.reels_showCounter_subtitle)) },
                        trailingContent = {
                            Switch(
                                checked = showCounter && counting, enabled = counting,
                                onCheckedChange = ReelsSettings::setShowCounter
                            )
                        },
                        modifier = Modifier.clickable(enabled = counting) { ReelsSettings.setShowCounter(!showCounter) }
                    )
                    if (showCounter && counting) {
                        CounterLookRows(counterConfig)
                    }
                }

                SectionHeader(stringResource(R.string.reels_supported))
                Text(
                    SUPPORTED_APP_NAMES.values.joinToString(", "),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                Text(
                    stringResource(R.string.reels_credit),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)
                )
            }
        }
    }
}

/** The daily limit, typed as a number; saved as soon as it is a valid one. */
@Composable
private fun DailyLimitField(limit: Int, counting: Boolean) {
    var text by remember { mutableStateOf(limit.toString()) }
    val parsed = text.toIntOrNull()
    val valid = parsed != null && parsed in 1..ReelsSettings.MAX_DAILY_LIMIT
    val focus = LocalFocusManager.current
    Column(modifier = Modifier.padding(start = 72.dp, end = 20.dp, top = 4.dp, bottom = 12.dp)) {
        OutlinedTextField(
            value = text,
            onValueChange = { new ->
                val digits = new.filter { it.isDigit() }.take(4)
                text = digits
                digits.toIntOrNull()?.takeIf { it in 1..ReelsSettings.MAX_DAILY_LIMIT }
                    ?.let(ReelsSettings::setDailyLimit)
            },
            label = { Text(stringResource(R.string.reels_dailyLimit_label)) },
            singleLine = true,
            isError = !valid,
            supportingText = {
                when {
                    !valid -> Text(stringResource(R.string.reels_dailyLimit_invalid, ReelsSettings.MAX_DAILY_LIMIT))
                    !counting -> Text(
                        stringResource(R.string.reels_limit_needsCounting),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
