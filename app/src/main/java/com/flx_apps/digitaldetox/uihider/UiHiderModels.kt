// Ported from Curbox (https://github.com/curbox-app/curbox-android), GPL-3.0-or-later.
// Copyright the Curbox contributors. Modified for Reclaim.
package com.flx_apps.digitaldetox.uihider

/**
 * A UI hider script, bound to one app. Preset scripts ship in code ([DEFAULT_UIHIDER_SCRIPTS]);
 * the user's own are stored in [UiHiderConfig.scripts].
 */
data class UiHiderScript(
    val id: String = "",
    val packageName: String = "",
    val label: String = "",
    val source: String = "",
    val isEnabled: Boolean = true
)

/**
 * Everything the UI hider stores. Scripts only run while [isActive] is true and the script itself
 * is enabled. Presets are never persisted, only which of them are on ([enabledPresetIds]), so their
 * source always comes from the current version of the app.
 */
data class UiHiderConfig(
    val isActive: Boolean = false,
    val scripts: List<UiHiderScript> = emptyList(),
    val enabledPresetIds: List<String> = emptyList()
)
