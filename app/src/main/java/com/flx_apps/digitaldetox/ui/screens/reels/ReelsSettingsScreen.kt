package com.flx_apps.digitaldetox.ui.screens.reels

import com.flx_apps.digitaldetox.ui.screens.feature.commitment_password.SettingsLockBannerIfNeeded
import com.flx_apps.digitaldetox.features.FeaturesProvider
import com.flx_apps.digitaldetox.features.EmergencyBrakeFeature
import com.flx_apps.digitaldetox.features.CommitmentPasswordFeature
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
import com.flx_apps.digitaldetox.ui.theme.pageAppBarColors
import com.flx_apps.digitaldetox.reels.ReelsSettings
import com.flx_apps.digitaldetox.reels.ReelsStore
import com.flx_apps.digitaldetox.rules.GroupId
import com.flx_apps.digitaldetox.rules.RuleGroup
import com.flx_apps.digitaldetox.rules.RuleGroups
import com.flx_apps.digitaldetox.ui.screens.rule_groups.GroupTexts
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
 * The reels settings, opened from a group: how that group limits reels (every one, or past a
 * daily number it picks) and what its lock does to an app with reels; then what holds for every
 * group: counting, Instagram's direct messages, and the counter on screen with Curbox's look
 * options. Without [groupId] only the shared part shows.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReelsSettingsScreen(
    groupId: GroupId? = null,
    navViewModel: NavViewModel = NavViewModel.navViewModel()
) {
    val counting by ReelsSettings.counting.collectAsState()
    val allowDm by ReelsSettings.allowDmReels.collectAsState()
    val showCounter by ReelsSettings.showCounter.collectAsState()
    val counterConfig by ReelsSettings.counter.collectAsState()
    val context = LocalContext.current
    ReelsStore.init(context)
    val group = remember(groupId) { groupId?.let { RuleGroups.get(it) } }

    // the group's own choices, written through to it as they change
    var limitsReels by remember(group) { mutableStateOf(group?.limitsReels ?: false) }
    var blockAll by remember(group) { mutableStateOf(group?.reelsBlockAll ?: false) }
    var dailyLimit by remember(group) { mutableStateOf(group?.reelLimit ?: 20) }
    var lockOnlyReels by remember(group) { mutableStateOf(group?.lockOnlyReels ?: false) }
    fun changeGroup(block: RuleGroup.() -> Unit) {
        group ?: return
        group.block()
        ReelsSettings.groupsChanged()
    }

    // locked along with the group: counting off, or a looser limit, would undo what it holds back
    val lockToken by CommitmentPasswordFeature.stateToken.collectAsState()
    val brakeToken by EmergencyBrakeFeature.stateToken.collectAsState()
    val lockId = groupId ?: RuleGroups.LOCK_ID
    val enabled = remember(lockToken, brakeToken) { !FeaturesProvider.areSettingsLocked(lockId) }
    // what holds for every group is locked as soon as any of them is
    val sharedEnabled = remember(lockToken, brakeToken) {
        !FeaturesProvider.areSettingsLocked(RuleGroups.LOCK_ID)
    }

    val today = if (group != null) {
        ReelsStore.countToday(ReelsSettings.reelAppsCoveredBy(group))
    } else {
        ReelsStore.countToday()
    }

    Scaffold(
        topBar = {
            TopAppBar(colors = pageAppBarColors(), 
                title = {
                    Column {
                        Text(stringResource(R.string.reels_title))
                        if (group != null) {
                            Text(
                                GroupTexts.name(context, group),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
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
                SettingsLockBannerIfNeeded(featureId = lockId)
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
                            Text(
                                when {
                                    !counting -> stringResource(R.string.reels_counting_subtitle_off)
                                    group != null -> stringResource(R.string.reels_counting_subtitle_group, today)
                                    else -> stringResource(R.string.reels_counting_subtitle, today)
                                }
                            )
                        },
                        trailingContent = { Switch(checked = counting, enabled = sharedEnabled, onCheckedChange = ReelsSettings::setCounting) },
                        modifier = Modifier.clickable(enabled = sharedEnabled) { ReelsSettings.setCounting(!counting) }
                    )
                }

                if (group != null) {
                    SectionHeader(stringResource(R.string.reels_thisGroup, GroupTexts.name(context, group)))
                    SettingsGroup {
                        ListItem(
                            headlineContent = { Text(stringResource(R.string.reels_step)) },
                            supportingContent = { Text(stringResource(R.string.reels_limitSwitch_subtitle)) },
                            trailingContent = {
                                Switch(checked = limitsReels, enabled = enabled, onCheckedChange = {
                                    limitsReels = it; changeGroup { this.limitsReels = it }
                                })
                            },
                            modifier = Modifier.clickable(enabled = enabled) {
                                limitsReels = !limitsReels
                                val on = limitsReels
                                changeGroup { this.limitsReels = on }
                            }
                        )
                        if (limitsReels) {
                            // a daily number needs counting, so without it only blocking is offered
                            if (counting) {
                                ListItem(
                                    headlineContent = { Text(stringResource(R.string.reels_mode_daily)) },
                                    supportingContent = { Text(stringResource(R.string.reels_mode_daily_subtitle)) },
                                    leadingContent = { RadioButton(selected = !blockAll, enabled = enabled, onClick = null) },
                                    modifier = Modifier.selectable(selected = !blockAll, enabled = enabled) {
                                        blockAll = false; changeGroup { reelsBlockAll = false }
                                    }
                                )
                                if (!blockAll) {
                                    DailyLimitField(limit = dailyLimit, enabled = enabled, onLimit = { limit ->
                                        dailyLimit = limit; changeGroup { reelLimit = limit }
                                    })
                                }
                            }
                            ListItem(
                                headlineContent = { Text(stringResource(R.string.reels_mode_block)) },
                                supportingContent = { Text(stringResource(R.string.reels_mode_block_subtitle)) },
                                leadingContent = { RadioButton(selected = blockAll, enabled = enabled, onClick = null) },
                                modifier = Modifier.selectable(selected = blockAll, enabled = enabled) {
                                    blockAll = true; changeGroup { reelsBlockAll = true }
                                }
                            )
                            if (!counting && !blockAll) {
                                Text(
                                    stringResource(R.string.reels_limit_needsCounting),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }

                    SectionHeader(stringResource(R.string.reels_whenLocked))
                    SettingsGroup {
                        ListItem(
                            headlineContent = { Text(stringResource(R.string.reels_whenLocked_wholeApp)) },
                            supportingContent = { Text(stringResource(R.string.reels_whenLocked_wholeApp_subtitle)) },
                            leadingContent = { RadioButton(selected = !lockOnlyReels, enabled = enabled, onClick = null) },
                            modifier = Modifier.selectable(selected = !lockOnlyReels, enabled = enabled) {
                                lockOnlyReels = false; changeGroup { this.lockOnlyReels = false }
                            }
                        )
                        ListItem(
                            headlineContent = { Text(stringResource(R.string.reels_whenLocked_onlyReels)) },
                            supportingContent = { Text(stringResource(R.string.reels_whenLocked_onlyReels_subtitle)) },
                            leadingContent = { RadioButton(selected = lockOnlyReels, enabled = enabled, onClick = null) },
                            modifier = Modifier.selectable(selected = lockOnlyReels, enabled = enabled) {
                                lockOnlyReels = true; changeGroup { this.lockOnlyReels = true }
                            }
                        )
                    }
                }

                SectionHeader(stringResource(R.string.reels_allGroups))
                SettingsGroup {
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.reels_allowDm)) },
                        supportingContent = { Text(stringResource(R.string.reels_allowDm_subtitle)) },
                        trailingContent = { Switch(checked = allowDm, enabled = sharedEnabled, onCheckedChange = ReelsSettings::setAllowDmReels) },
                        modifier = Modifier.clickable(enabled = sharedEnabled) { ReelsSettings.setAllowDmReels(!allowDm) }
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
private fun DailyLimitField(limit: Int, enabled: Boolean, onLimit: (Int) -> Unit) {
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
                    ?.let(onLimit)
            },
            enabled = enabled,
            label = { Text(stringResource(R.string.reels_dailyLimit_label)) },
            singleLine = true,
            isError = !valid,
            supportingText = {
                if (!valid) Text(stringResource(R.string.reels_dailyLimit_invalid, ReelsSettings.MAX_DAILY_LIMIT))
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
