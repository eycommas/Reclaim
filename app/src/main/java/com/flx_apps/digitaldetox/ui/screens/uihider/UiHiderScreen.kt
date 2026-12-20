package com.flx_apps.digitaldetox.ui.screens.uihider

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
import androidx.compose.material.icons.filled.Info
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
 * The UI hider: a switch for all of it, Curbox's ready-made rules, and the user's own scripts.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UiHiderScreen(navViewModel: NavViewModel = NavViewModel.navViewModel()) {
    val config by UiHiderSettings.config.collectAsState()
    var editing by remember { mutableStateOf<UiHiderScript?>(null) }
    val context = LocalContext.current
    val needsService = stringResource(R.string.uiHider_picker_needsService)
    val pickerStarted = stringResource(R.string.uiHider_picker_started)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.uiHider_title)) },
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
                    stringResource(R.string.uiHider_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
                SettingsGroup {
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.uiHider_howToTurnOn)) },
                        supportingContent = { Text(stringResource(R.string.uiHider_howToTurnOn_subtitle)) },
                        leadingContent = { Icon(Icons.Default.Info, null) },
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
                    DEFAULT_UIHIDER_SCRIPTS.forEach { preset ->
                        val on = preset.id in config.enabledPresetIds
                        ListItem(
                            headlineContent = { Text(preset.title()) },
                            supportingContent = { Text(preset.packageName) },
                            leadingContent = {
                                IconButton(onClick = {
                                    editing = preset.copy(
                                        id = "user_" + UUID.randomUUID(), isEnabled = true,
                                        label = ""
                                    )
                                }) {
                                    Icon(Icons.Default.ContentCopy, stringResource(R.string.uiHider_copyPreset))
                                }
                            },
                            trailingContent = {
                                Switch(
                                    checked = on,
                                    onCheckedChange = { UiHiderSettings.setPresetEnabled(preset.id, it) }
                                )
                            },
                            modifier = Modifier.clickable { UiHiderSettings.setPresetEnabled(preset.id, !on) }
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
                                    checked = script.isEnabled,
                                    onCheckedChange = { UiHiderSettings.setScriptEnabled(script.id, it) }
                                )
                            },
                            modifier = Modifier.clickable { editing = script }
                        )
                    }
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.uiHider_newScript)) },
                        leadingContent = { Icon(Icons.Default.Add, null) },
                        modifier = Modifier.clickable {
                            editing = UiHiderScript(id = "user_" + UUID.randomUUID(), source = NEW_SCRIPT_TEMPLATE)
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
            onSave = { UiHiderSettings.saveScript(it); editing = null },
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
