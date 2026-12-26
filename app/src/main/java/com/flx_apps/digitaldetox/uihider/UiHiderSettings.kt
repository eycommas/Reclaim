package com.flx_apps.digitaldetox.uihider

import androidx.datastore.preferences.core.stringPreferencesKey
import com.flx_apps.digitaldetox.data.DataStoreProperty
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber

/**
 * The UI hider's rules, shared by all groups, as one JSON string in the data store (so a settings
 * file carries it like everything else), with a [StateFlow] the engine and the screen observe.
 */
object UiHiderSettings {
    private var stored: String by DataStoreProperty(stringPreferencesKey("uiHider_config"), "")

    private val _config = MutableStateFlow(decode(stored))
    val config: StateFlow<UiHiderConfig> = _config.asStateFlow()

    fun update(transform: (UiHiderConfig) -> UiHiderConfig) {
        val next = transform(_config.value).normalized()
        stored = encode(next)
        _config.value = next
    }

    /**
     * The rules that were on for every group before 3.10, when each group got its own choice
     * ([com.flx_apps.digitaldetox.rules.RuleGroup.uiHiderRules]). Nothing switches rules on here
     * any more, so this stays what it was.
     */
    val legacyEnabledIds: Set<String>
        get() = with(_config.value) {
            enabledPresetIds.toSet() + scripts.filter { it.isEnabled }.map { it.id }
        }

    /**
     * Adds [script], or replaces the user script with the same id. Which groups run it is up to
     * them, so a new one is saved switched off (see [legacyEnabledIds]).
     */
    fun saveScript(script: UiHiderScript) = update { c ->
        val exists = c.scripts.any { it.id == script.id }
        c.copy(scripts = if (exists) c.scripts.map { if (it.id == script.id) script else it } else c.scripts + script)
    }

    fun deleteScript(id: String) = update { c -> c.copy(scripts = c.scripts.filterNot { it.id == id }) }

    private fun encode(c: UiHiderConfig): String = JSONObject().apply {
        put("isActive", c.isActive)
        put("enabledPresetIds", JSONArray(c.enabledPresetIds))
        put("scripts", JSONArray().apply {
            c.scripts.forEach {
                put(JSONObject().apply {
                    put("id", it.id); put("packageName", it.packageName); put("label", it.label)
                    put("source", it.source); put("isEnabled", it.isEnabled)
                })
            }
        })
    }.toString()

    private fun decode(s: String): UiHiderConfig {
        if (s.isBlank()) return UiHiderConfig()
        return runCatching {
            val o = JSONObject(s)
            val presets = o.optJSONArray("enabledPresetIds") ?: JSONArray()
            val scripts = o.optJSONArray("scripts") ?: JSONArray()
            UiHiderConfig(
                isActive = o.optBoolean("isActive", false),
                enabledPresetIds = (0 until presets.length()).map { presets.getString(it) },
                scripts = (0 until scripts.length()).map { i ->
                    val j = scripts.getJSONObject(i)
                    UiHiderScript(
                        id = j.optString("id"), packageName = j.optString("packageName"),
                        label = j.optString("label"), source = j.optString("source"),
                        isEnabled = j.optBoolean("isEnabled", true)
                    )
                }
            ).normalized()
        }.getOrElse {
            Timber.w(it, "UiHider: could not read the stored configuration")
            UiHiderConfig()
        }
    }
}
