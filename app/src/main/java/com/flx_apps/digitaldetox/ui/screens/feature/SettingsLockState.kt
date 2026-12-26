package com.flx_apps.digitaldetox.ui.screens.feature

import com.flx_apps.digitaldetox.rules.RuleGroup
import androidx.compose.runtime.compositionLocalOf

/**
 * Composition local that provides the locked state for the current feature's settings.
 * When true, settings should be displayed in a read-only/disabled state.
 */
val LocalSettingsLocked = compositionLocalOf { false }

/**
 * The group whose settings a feature's screen shows, or null for the ones that hold for the whole
 * phone: what new groups start out with, and what applies outside of any group.
 */
val LocalSettingsGroup = compositionLocalOf<RuleGroup?> { null }
