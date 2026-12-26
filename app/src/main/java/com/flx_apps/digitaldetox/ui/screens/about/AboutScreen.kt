package com.flx_apps.digitaldetox.ui.screens.about

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.flx_apps.digitaldetox.BuildConfig
import com.flx_apps.digitaldetox.R
import com.flx_apps.digitaldetox.features.CommitmentPasswordFeature
import com.flx_apps.digitaldetox.features.EmergencyBrakeFeature
import com.flx_apps.digitaldetox.features.FeaturesProvider
import com.flx_apps.digitaldetox.rules.Step
import com.flx_apps.digitaldetox.system_integration.AccessibilityGuard
import com.flx_apps.digitaldetox.system_integration.DetoxDroidAccessibilityService
import com.flx_apps.digitaldetox.system_integration.DetoxDroidDeviceAdminReceiver
import com.flx_apps.digitaldetox.system_integration.ReliabilitySettings
import com.flx_apps.digitaldetox.ui.screens.home.HomeViewModel
import com.flx_apps.digitaldetox.ui.screens.home.SleepyDroid
import com.flx_apps.digitaldetox.ui.screens.home.SleepyDroidState
import com.flx_apps.digitaldetox.ui.screens.nav_host.NavViewModel
import com.flx_apps.digitaldetox.ui.screens.nav_host.NavigationRoutes
import com.flx_apps.digitaldetox.ui.screens.onboarding.OnboardingState
import com.flx_apps.digitaldetox.ui.theme.AppearanceSettings
import com.flx_apps.digitaldetox.ui.theme.appIconPainter
import com.flx_apps.digitaldetox.ui.theme.reclaim
import com.flx_apps.digitaldetox.ui.widgets.PageBlockShape
import com.flx_apps.digitaldetox.ui.widgets.PageGap
import com.flx_apps.digitaldetox.ui.widgets.PageMargin
import com.flx_apps.digitaldetox.ui.widgets.SegmentSwitch
import com.flx_apps.digitaldetox.ui.widgets.StatusBarIconsOn
import com.flx_apps.digitaldetox.ui.widgets.StatusBarStrip
import com.flx_apps.digitaldetox.ui.widgets.Tile
import com.flx_apps.digitaldetox.ui.widgets.TileHeading
import com.flx_apps.digitaldetox.ui.widgets.Wordmark
import com.flx_apps.digitaldetox.ui.widgets.WordmarkAcross
import com.flx_apps.digitaldetox.ui.widgets.isBlockAtTop
import com.flx_apps.digitaldetox.ui.widgets.labelRes
import com.flx_apps.digitaldetox.updates.UpdateChecker
import com.flx_apps.digitaldetox.util.DebugLog
import java.text.NumberFormat
import kotlinx.coroutines.launch

/**
 * The settings page: Reclaim itself, how it looks, the features that belong to no single group,
 * what keeps it running, backups and the project.
 */
@Composable
internal fun SettingsTab(
    droidState: SleepyDroidState,
    navViewModel: NavViewModel = NavViewModel.navViewModel(),
) {
    val activity = LocalActivity.current
    val versionTaps = remember(activity) { VersionTapCountdown(activity) }
    val listState = rememberLazyListState()
    val margin = Modifier.padding(horizontal = PageMargin)
    val tones = reclaimBlockTones()
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(PageGap),
        modifier = Modifier.fillMaxSize()
    ) {
        item { ReclaimBlock(tones, versionTaps) }
        item { TileHeading(stringResource(id = R.string.settings_section_look), margin) }
        item {
            RowsTile(margin) {
                ThemeTile()
                PureBlackTile()
                PaletteTile()
                AppIconTile()
            }
        }
        item { TileHeading(stringResource(id = R.string.settings_section_features), margin) }
        item {
            RowsTile(margin) {
                // the step features are switched on and off by the groups and reached from them
                FeaturesProvider.featureList
                    .filter { feature -> Step.entries.none { it.feature == feature } }
                    .forEach { feature ->
                        LinkTile(
                            title = stringResource(id = feature.texts.title),
                            subtitle = stringResource(id = feature.texts.subtitle),
                            value = stringResource(id = if (feature.isActivated) R.string.state_on else R.string.state_off),
                            onClick = { navViewModel.openRoute(NavigationRoutes.ManageFeature(featureId = feature.id)) }
                        )
                    }
            }
        }
        item { TileHeading(stringResource(id = R.string.settings_section_reliability), margin) }
        item { RowsTile(margin) { ReliabilityTiles() } }
        item { TileHeading(stringResource(id = R.string.about_section_backup), margin) }
        item { RowsTile(margin) { ConfigBackupTiles() } }
        item { TileHeading(stringResource(id = R.string.settings_section_project), margin) }
        item { RowsTile(margin) { ProjectTiles(navViewModel) } }
        item {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                SleepyDroid(
                    state = droidState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp)
                )
                Wordmark(
                    size = 21f, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp, bottom = 10.dp)
                )
            }
        }
    }
    val behindStatusBar = if (listState.isBlockAtTop()) tones.first else MaterialTheme.reclaim.page
    StatusBarStrip(behindStatusBar)
    StatusBarIconsOn(behindStatusBar)
}

/** A tile that is a list of rows, which bring their own margins. */
@Composable
private fun RowsTile(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    Tile(modifier = modifier, contentPadding = PaddingValues(vertical = 8.dp), content = content)

/** The two strengths of the theme's color that the groups' cards are filled with. */
@Composable
private fun reclaimBlockTones(): Pair<Color, Color> {
    val primary = MaterialTheme.colorScheme.primary
    return MaterialTheme.reclaim.let { it.tint(primary, 0.17f) to it.tint(primary, 0.44f) }
}

/**
 * Reclaim itself, as a card of its own kind from edge to edge: the icon that was picked for the
 * launcher and the name on the lighter tone, what it is for and the version on the stronger one.
 */
@Composable
private fun ReclaimBlock(tones: Pair<Color, Color>, versionTaps: VersionTapCountdown) = Column(
    modifier = Modifier
        .fillMaxWidth()
        .clip(PageBlockShape)
        .background(tones.second)
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .background(tones.first)
            .statusBarsPadding()
            .padding(start = 24.dp, end = 24.dp, top = 22.dp)
    ) {
        val width = (maxWidth * 0.7f).coerceAtMost(300.dp)
        Column {
            Image(painter = appIconPainter(), contentDescription = null, modifier = Modifier.size(68.dp))
            WordmarkAcross(
                width = width,
                modifier = Modifier
                    .padding(top = 10.dp)
                    .semantics { heading() }
            )
        }
    }
    Column(modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 18.dp, bottom = 24.dp)) {
        Text(text = stringResource(id = R.string.about_slogan), style = MaterialTheme.typography.headlineSmall)
        Text(
            text = stringResource(id = R.string.about_version, BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.bodyMedium,
            // a gesture detector rather than clickable: no ripple, and screen readers keep
            // reading it as plain text
            modifier = Modifier
                .padding(top = 10.dp)
                .pointerInput(versionTaps) { detectTapGestures { versionTaps.onTap() } }
        )
    }
}

/** What keeps Reclaim running: its notification, and the service the phone may switch off. */
@Composable
private fun ReliabilityTiles() {
    var keepAlive by remember { mutableStateOf(ReliabilitySettings.keepServiceAliveEnabled) }
    var pinned by remember { mutableStateOf(ReliabilitySettings.pinNotification) }
    // observed so the tiles open up the moment the passphrase is entered on a feature screen or
    // the brake ends, and close again when either comes back
    val commitmentPasswordToken by CommitmentPasswordFeature.stateToken.collectAsState()
    val brakeToken by EmergencyBrakeFeature.stateToken.collectAsState()
    // switching the keep-alive off and swiping Reclaim away is a way to stop it, which the
    // password and the brake both refuse on the first page, so the switch follows their lock
    val braking = remember(brakeToken) { EmergencyBrakeFeature.isBraking() }
    val locked = remember(commitmentPasswordToken, braking) {
        braking || CommitmentPasswordFeature.isFeatureLocked(CommitmentPasswordFeature.id)
    }
    SwitchTile(
        title = stringResource(id = R.string.reliability_keepAlive_title),
        subtitle = stringResource(
            id = when {
                braking -> R.string.settings_lockedByBrake_subtitle
                locked -> R.string.reliability_keepAlive_locked_subtitle
                else -> R.string.reliability_keepAlive_subtitle
            }
        ),
        checked = keepAlive,
        enabled = !locked,
        onCheckedChange = {
            keepAlive = it
            ReliabilitySettings.keepServiceAliveEnabled = it
            DetoxDroidAccessibilityService.instance?.updateForegroundNotification()
        }
    )
    SwitchTile(
        title = stringResource(id = R.string.reliability_pin_title),
        subtitle = stringResource(
            id = when {
                braking -> R.string.settings_lockedByBrake_subtitle
                locked -> R.string.about_backup_restore_locked_subtitle
                else -> R.string.reliability_pin_subtitle
            }
        ),
        checked = pinned,
        enabled = !locked,
        onCheckedChange = {
            pinned = it
            ReliabilitySettings.pinNotification = it
            DetoxDroidAccessibilityService.instance?.updateForegroundNotification()
        }
    )
    ForceAccessibilityTile()
}

/** Updates, the project's page, bug reports with their log, and starting over or leaving. */
@Composable
private fun ProjectTiles(navViewModel: NavViewModel) {
    val uriHandler = LocalUriHandler.current
    val websiteLink = stringResource(id = R.string.about_website_link)
    val reportIssueLink = stringResource(id = R.string.about_reportIssue_link)
    val commitmentPasswordToken by CommitmentPasswordFeature.stateToken.collectAsState()
    val brakeToken by EmergencyBrakeFeature.stateToken.collectAsState()
    val onboardingLocked = remember(commitmentPasswordToken, brakeToken) { OnboardingState.isOnboardingLocked }
    var debugLog by remember { mutableStateOf(DebugLog.isEnabled) }
    UpdateTiles()
    LinkTile(
        title = stringResource(id = R.string.about_website),
        subtitle = stringResource(id = R.string.about_website_subtitle),
        onClick = { uriHandler.openUri(websiteLink) }
    )
    LinkTile(
        title = stringResource(id = R.string.navigation_reportIssue),
        subtitle = stringResource(id = R.string.about_reportIssue_subtitle),
        onClick = { uriHandler.openUri(reportIssueLink) }
    )
    SwitchTile(
        title = stringResource(id = R.string.debugLog_title),
        subtitle = stringResource(id = R.string.about_debugLog_subtitle),
        checked = debugLog,
        onCheckedChange = {
            debugLog = it
            DebugLog.isEnabled = it
        }
    )
    if (debugLog) {
        val entryCount = DebugLog.entries.collectAsState().value.size
        LinkTile(
            title = stringResource(id = R.string.about_debugLog_open),
            subtitle = pluralStringResource(
                id = R.plurals.debugLog_entries, count = entryCount,
                NumberFormat.getIntegerInstance().format(entryCount)
            ),
            onClick = { navViewModel.openRoute(NavigationRoutes.LogViewer) }
        )
    }
    // the wizard rewrites the app lists and budgets of the very features the commitment password
    // protects, so it is out of reach while they are locked
    LinkTile(
        title = stringResource(id = R.string.about_onboarding),
        subtitle = stringResource(
            id = if (onboardingLocked) R.string.about_onboarding_locked_subtitle else R.string.about_onboarding_subtitle
        ),
        enabled = !onboardingLocked,
        onClick = { navViewModel.openRoute(NavigationRoutes.Onboarding) }
    )
    UninstallTile()
}

/**
 * Uninstalls Reclaim. Only shown while it is a device admin, which Android refuses to uninstall;
 * a dialog asks before that is given up.
 */
@Composable
private fun UninstallTile(viewModel: HomeViewModel = viewModel()) {
    if (!DetoxDroidDeviceAdminReceiver.isGranted(LocalContext.current)) return
    var asking by remember { mutableStateOf(false) }
    val commitmentPasswordToken by CommitmentPasswordFeature.stateToken.collectAsState()
    val blocked = remember(commitmentPasswordToken) { CommitmentPasswordFeature.isActivated }
    LaunchedEffect(blocked) { if (blocked) asking = false }
    if (asking) {
        AlertDialog(
            title = { Text(text = stringResource(id = R.string.home_uninstall_dialog_title)) },
            text = { Text(text = stringResource(id = R.string.home_uninstall_dialog_message)) },
            onDismissRequest = { asking = false },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.uninstallDetoxDroid()
                    asking = false
                }) { Text(text = stringResource(id = R.string.home_uninstall)) }
            }
        )
    }
    LinkTile(
        title = stringResource(id = R.string.home_uninstall),
        subtitle = stringResource(
            id = if (blocked) R.string.home_uninstall_blocked_hint else R.string.home_uninstall_hint
        ),
        enabled = !blocked,
        onClick = { asking = true }
    )
}

/**
 * The build number countdown from Android's settings, with a different reward: [TAPS] taps on the
 * version line close the app. The last few taps count down in a toast, as they do there.
 */
private class VersionTapCountdown(private val activity: Activity?) {
    private var taps = 0
    private var toast: Toast? = null

    fun onTap() {
        val activity = activity ?: return
        taps++
        val tapsLeft = TAPS - taps
        val message = when {
            tapsLeft <= 0 -> activity.getString(R.string.about_version_putItDown)
            tapsLeft <= COUNTED_DOWN_TAPS -> activity.resources.getQuantityString(
                R.plurals.about_version_tapsLeft, tapsLeft, tapsLeft
            )

            else -> return
        }
        // one toast replaces the other, instead of a queue that runs on after the last tap
        toast?.cancel()
        toast = Toast.makeText(activity.applicationContext, message, Toast.LENGTH_SHORT).also {
            it.show()
        }
        if (tapsLeft <= 0) {
            taps = 0
            activity.finish()
        }
    }

    private companion object {
        const val TAPS = 7
        const val COUNTED_DOWN_TAPS = 4
    }
}

/** A row that leads somewhere or does something, with an arrow, or [value] before it. */
@Composable
internal fun LinkTile(
    title: String,
    subtitle: String? = null,
    value: String? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) = SettingRow(title = title, subtitle = subtitle, enabled = enabled, onClick = onClick) {
    value?.let {
        Text(
            text = it, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    Icon(
        Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
internal fun SwitchTile(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) = SettingRow(
    title = title, subtitle = subtitle, enabled = enabled,
    modifier = Modifier.toggleable(
        value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange
    )
) { Switch(checked = checked, enabled = enabled, onCheckedChange = null) }

/** The rows of the settings: a bold name, a quiet line below it, and a control at the end. */
@Composable
private fun SettingRow(
    title: String,
    subtitle: String?,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    end: @Composable RowScope.() -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.5f)
            .then(modifier)
            .then(if (onClick != null) Modifier.clickable(enabled = enabled, onClick = onClick) else Modifier)
            .padding(horizontal = 20.dp, vertical = 10.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            subtitle?.let {
                Text(
                    text = it, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        end()
    }
}

/** A setting that takes a row of its own below its name, with what is picked behind it. */
@Composable
internal fun ChoiceRow(title: String, picked: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.alignByBaseline())
            picked?.let {
                Text(
                    text = it, style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.alignByBaseline()
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        content()
    }
}

/**
 * The look for a new version on GitHub: the switch for the daily check, and a row that checks now,
 * or leads to the release page once there is something newer.
 */
@Composable
private fun UpdateTiles() {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val enabled by UpdateChecker.enabled.collectAsState()
    val available by UpdateChecker.available.collectAsState()
    var checking by remember { mutableStateOf(false) }
    val upToDate = stringResource(id = R.string.updates_upToDate)
    val failed = stringResource(id = R.string.updates_failed)
    SwitchTile(
        title = stringResource(id = R.string.updates_title),
        subtitle = stringResource(id = R.string.updates_subtitle),
        checked = enabled,
        onCheckedChange = { UpdateChecker.setEnabled(context, it) }
    )
    val newer = available
    LinkTile(
        title = if (newer != null) {
            stringResource(id = R.string.updates_available, newer)
        } else {
            stringResource(id = R.string.updates_checkNow)
        },
        subtitle = stringResource(
            id = when {
                newer != null -> R.string.updates_available_subtitle
                checking -> R.string.updates_checking
                else -> R.string.updates_checkNow_subtitle
            }
        ),
        enabled = !checking,
        onClick = {
            if (newer != null) {
                uriHandler.openUri(UpdateChecker.RELEASES_PAGE)
            } else {
                checking = true
                scope.launch {
                    val message = when (UpdateChecker.check()) {
                        UpdateChecker.Result.UpToDate -> upToDate
                        UpdateChecker.Result.Failed -> failed
                        // the row itself says so now
                        is UpdateChecker.Result.Available -> null
                    }
                    checking = false
                    message?.let { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
                }
            }
        }
    )
}

/**
 * The app's theme. The choice applies on the spot, every open screen included, see
 * [AppearanceSettings].
 */
@Composable
private fun ThemeTile() {
    val mode by AppearanceSettings.themeMode.collectAsState()
    ChoiceRow(title = stringResource(id = R.string.about_theme)) {
        SegmentSwitch(
            options = AppearanceSettings.ThemeMode.entries,
            selected = mode,
            label = { stringResource(id = it.labelRes) },
            onSelected = AppearanceSettings::setThemeMode,
            track = MaterialTheme.reclaim.onTile,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * "Force enable", see [AccessibilityGuard]: puts the accessibility service back whenever the phone
 * switches it off. Needs Shizuku once, to grant the permission it works with.
 */
@Composable
private fun ForceAccessibilityTile() {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(AccessibilityGuard.isEnabled(context)) }
    val needsShizuku = stringResource(id = R.string.about_forceAccessibility_needsShizuku)
    SwitchTile(
        title = stringResource(id = R.string.about_forceAccessibility),
        subtitle = stringResource(id = R.string.about_forceAccessibility_subtitle),
        checked = enabled,
        onCheckedChange = { want ->
            AccessibilityGuard.setEnabled(context, want) { on ->
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    enabled = on
                    if (want && !on) Toast.makeText(context, needsShizuku, Toast.LENGTH_LONG).show()
                }
            }
        }
    )
}
