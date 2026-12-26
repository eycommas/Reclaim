package com.flx_apps.digitaldetox.ui.screens.uihider

import com.flx_apps.digitaldetox.ui.screens.rule_groups.GroupTexts
import com.flx_apps.digitaldetox.ui.screens.feature.commitment_password.SettingsLockBannerIfNeeded
import com.flx_apps.digitaldetox.rules.RuleGroups
import com.flx_apps.digitaldetox.rules.GroupId
import com.flx_apps.digitaldetox.features.FeaturesProvider
import com.flx_apps.digitaldetox.features.EmergencyBrakeFeature
import com.flx_apps.digitaldetox.features.CommitmentPasswordFeature
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.AdsClick
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import android.widget.Toast
import com.flx_apps.digitaldetox.system_integration.DetoxDroidAccessibilityService
import com.flx_apps.digitaldetox.uihider.NodePicker
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flx_apps.digitaldetox.R
import com.flx_apps.digitaldetox.ui.theme.pageAppBarColors
import com.flx_apps.digitaldetox.ui.screens.nav_host.NavViewModel
import com.flx_apps.digitaldetox.ui.widgets.SectionHeader
import com.flx_apps.digitaldetox.ui.widgets.SettingsGroup
import com.flx_apps.digitaldetox.uihider.DEFAULT_UIHIDER_SCRIPTS
import com.flx_apps.digitaldetox.uihider.UiHiderScript
import com.flx_apps.digitaldetox.uihider.UiHiderSettings
import com.flx_apps.digitaldetox.uihider.script.Parser
import com.flx_apps.digitaldetox.uihider.script.ScriptError
import java.util.UUID

/** The translated name of a preset, or its own label for anything else. */
@Composable
private fun UiHiderScript.title(): String = when (id) {
    "ig_feed" -> stringResource(R.string.uiHider_preset_igFeed)
    "ig_explore" -> stringResource(R.string.uiHider_preset_igExplore)
    "yt_video_thingies" -> stringResource(R.string.uiHider_preset_ytWatch)
    "yt_video_everything_except_results" -> stringResource(R.string.uiHider_preset_ytFeed)
    "x_feed_but_allow_following" -> stringResource(R.string.uiHider_preset_xForYou)
    "snapchat_stories" -> stringResource(R.string.uiHider_preset_snapStories)
    "pinterest_home_feed" -> stringResource(R.string.uiHider_preset_pinterestFeed)
    else -> label.ifBlank { packageName }
}

/**
 * The UI hider for one group: whether it runs for the group's apps at all, which of Curbox's
 * ready-made rules do, and which of the user's own. Those are shared: a rule written for one group
 * is on the list of every other, and is switched on per group.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UiHiderScreen(groupId: GroupId, navViewModel: NavViewModel = NavViewModel.navViewModel()) {
    val group = remember(groupId) { RuleGroups.get(groupId) }
    if (group == null) {
        LaunchedEffect(Unit) { navViewModel.onBackPress() }
        return
    }
    val config by UiHiderSettings.config.collectAsState()
    var hidesParts by remember(group) { mutableStateOf(group.hidesParts) }
    var rules by remember(group) { mutableStateOf(group.uiHiderRules) }
    fun setRule(id: String, on: Boolean) {
        rules = if (on) rules + id else rules - id
        group.uiHiderRules = rules
        RuleGroups.onChanged()
    }
    val lockToken by CommitmentPasswordFeature.stateToken.collectAsState()
    val brakeToken by EmergencyBrakeFeature.stateToken.collectAsState()
    val enabled = remember(lockToken, brakeToken) { !FeaturesProvider.areSettingsLocked(groupId) }
    // a rule is shared, so rewriting it here must not loosen a locked group that uses it
    val lockedRules = remember(lockToken, brakeToken) {
        RuleGroups.all.filter { FeaturesProvider.areSettingsLocked(it.id) }
            .flatMapTo(mutableSetOf()) { it.uiHiderRules }
    }
    val presets = remember(group) {
        DEFAULT_UIHIDER_SCRIPTS.filter { group.appliesTo(it.packageName) }
    }
    var editing by remember { mutableStateOf<UiHiderScript?>(null) }
    val context = LocalContext.current
    val needsService = stringResource(R.string.uiHider_picker_needsService)
    val pickerStarted = stringResource(R.string.uiHider_picker_started)

    Scaffold(
        topBar = {
            TopAppBar(colors = pageAppBarColors(), 
                title = {
                    Column {
                        Text(stringResource(R.string.uiHider_title))
                        Text(
                            GroupTexts.name(context, group),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
                SettingsLockBannerIfNeeded(featureId = groupId)
                Text(
                    stringResource(R.string.uiHider_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
                SettingsGroup {
                    val setHidesParts = { on: Boolean ->
                        hidesParts = on
                        group.hidesParts = on
                        RuleGroups.onChanged()
                    }
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.uiHider_step)) },
                        supportingContent = { Text(stringResource(R.string.uiHider_groupSwitch_subtitle)) },
                        trailingContent = {
                            Switch(checked = hidesParts, enabled = enabled, onCheckedChange = setHidesParts)
                        },
                        modifier = Modifier.clickable(enabled = enabled) { setHidesParts(!hidesParts) }
                    )
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.uiHider_picker_start)) },
                        supportingContent = { Text(stringResource(R.string.uiHider_picker_start_subtitle)) },
                        leadingContent = { Icon(Icons.Default.AdsClick, null) },
                        modifier = Modifier.clickable {
                            val service = DetoxDroidAccessibilityService.instance
                            if (service == null) {
                                Toast.makeText(context, needsService, Toast.LENGTH_LONG).show()
                            } else {
                                NodePicker.start(service)
                                Toast.makeText(context, pickerStarted, Toast.LENGTH_LONG).show()
                            }
                        }
                    )
                }
                SectionHeader(stringResource(R.string.uiHider_presets))
            }
            item {
                SettingsGroup {
                    if (presets.isEmpty()) {
                        ListItem(headlineContent = {
                            Text(
                                stringResource(R.string.uiHider_presets_none),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        })
                    }
                    presets.forEach { preset ->
                        val on = preset.id in rules
                        ListItem(
                            headlineContent = { Text(preset.title()) },
                            supportingContent = { Text(preset.packageName) },
                            leadingContent = {
                                IconButton(enabled = enabled, onClick = {
                                    editing = preset.copy(
                                        id = "user_" + UUID.randomUUID(), isEnabled = false,
                                        label = ""
                                    )
                                }) {
                                    Icon(Icons.Default.ContentCopy, stringResource(R.string.uiHider_copyPreset))
                                }
                            },
                            trailingContent = {
                                Switch(
                                    checked = on, enabled = enabled,
                                    onCheckedChange = { setRule(preset.id, it) }
                                )
                            },
                            modifier = Modifier.clickable(enabled = enabled) { setRule(preset.id, !on) }
                        )
                    }
                }
                SectionHeader(stringResource(R.string.uiHider_yourScripts))
            }
            item {
                SettingsGroup {
                    if (config.scripts.isEmpty()) {
                        ListItem(headlineContent = {
                            Text(
                                stringResource(R.string.uiHider_yourScripts_empty),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        })
                    }
                    config.scripts.forEach { script ->
                        ListItem(
                            headlineContent = { Text(script.title()) },
                            supportingContent = { Text(script.packageName) },
                            trailingContent = {
                                Switch(
                                    checked = script.id in rules, enabled = enabled,
                                    onCheckedChange = { setRule(script.id, it) }
                                )
                            },
                            modifier = Modifier.clickable(enabled = script.id !in lockedRules) { editing = script }
                        )
                    }
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.uiHider_newScript)) },
                        leadingContent = { Icon(Icons.Default.Add, null) },
                        modifier = Modifier.clickable(enabled = enabled) {
                            editing = UiHiderScript(
                                id = "user_" + UUID.randomUUID(), source = NEW_SCRIPT_TEMPLATE,
                                isEnabled = false
                            )
                        }
                    )
                }
                Text(
                    stringResource(R.string.uiHider_credit),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)
                )
            }
        }
    }

    editing?.let { script ->
        ScriptEditor(
            script = script,
            isExisting = config.scripts.any { it.id == script.id },
            onDismiss = { editing = null },
            onSave = {
                // a new rule goes on in the group it was written in
                val isNew = config.scripts.none { known -> known.id == it.id }
                UiHiderSettings.saveScript(it)
                if (isNew) setRule(it.id, true)
                editing = null
            },
            onDelete = { UiHiderSettings.deleteScript(script.id); editing = null },
        )
    }
}

/**
 * A few lines that hide the view the picker selected: `id:`, `desc:` and `path:` selectors map to
 * the arguments of `find()` of the same names.
 */
private fun snippetFor(selector: String): String {
    val (kind, value) = selector.split(":", limit = 2).let { (it.getOrNull(0) ?: "") to (it.getOrNull(1) ?: "") }
    val arg = when (kind) {
        "id" -> "id"
        "desc" -> "desc"
        "text" -> "text"
        else -> "path"
    }
    val escaped = value.replace("\\", "\\\\").replace("\"", "\\\"")
    return """
        picked = find($arg="$escaped")
        if picked != null and picked.visible { hide(picked) }
    """.trimIndent()
}

private val NEW_SCRIPT_TEMPLATE = """
    # Runs while the app is in front. Find views, then cover them:
    # feed = find(id="com.example.app:id/feed")
    # if feed != null and feed.visible { hide(feed) }
""".trimIndent()

@Composable
private fun ScriptEditor(
    script: UiHiderScript,
    isExisting: Boolean,
    onDismiss: () -> Unit,
    onSave: (UiHiderScript) -> Unit,
    onDelete: () -> Unit,
) {
    var label by remember(script.id) { mutableStateOf(script.label) }
    var pkg by remember(script.id) { mutableStateOf(script.packageName) }
    var source by remember(script.id) { mutableStateOf(script.source) }
    var error by remember(script.id) { mutableStateOf<String?>(null) }
    val needsPackage = stringResource(R.string.uiHider_editor_needsPackage)
    val picked by NodePicker.lastSelector.collectAsState()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (isExisting) R.string.uiHider_editor_edit else R.string.uiHider_newScript)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = label, onValueChange = { label = it },
                    label = { Text(stringResource(R.string.uiHider_editor_name)) },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = pkg, onValueChange = { pkg = it.trim() },
                    label = { Text(stringResource(R.string.uiHider_editor_package)) },
                    placeholder = { Text("com.instagram.android") },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                picked?.let { selector ->
                    Spacer(Modifier.height(8.dp))
                    androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.uiHider_picker_lastPicked, selector),
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            source = source.trimEnd() + "\n\n" + snippetFor(selector) + "\n"
                            error = null
                        }) { Text(stringResource(R.string.uiHider_picker_insert)) }
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = source, onValueChange = { source = it; error = null },
                    label = { Text(stringResource(R.string.uiHider_editor_script)) },
                    textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                    minLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let {
                    Text(
                        it, color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (pkg.isBlank()) {
                    error = needsPackage
                    return@TextButton
                }
                val problem = try {
                    Parser.parse(source); null
                } catch (e: ScriptError) {
                    e.message ?: e.toString()
                }
                if (problem != null) {
                    error = problem
                } else {
                    onSave(script.copy(label = label.trim(), packageName = pkg, source = source))
                }
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically) {
                if (isExisting) {
                    TextButton(onClick = onDelete) {
                        Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
            }
        }
    )
}
