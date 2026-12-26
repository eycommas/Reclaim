package com.flx_apps.digitaldetox.ui.screens.feature.break_doom_scrolling

import com.flx_apps.digitaldetox.rules.ScrollBreakSettings
import com.flx_apps.digitaldetox.rules.RuleGroup
import androidx.lifecycle.ViewModel
import com.flx_apps.digitaldetox.features.BreakDoomScrollingFeature
import com.flx_apps.digitaldetox.features.DoomScrollingSensitivity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.TimeUnit
import javax.inject.Inject

@HiltViewModel
class BreakDoomScrollingFeatureSettingsViewModel @Inject constructor() : ViewModel() {
    /** The group whose breaks are set here, or null for the shared settings, see [bind]. */
    private var group: RuleGroup? = null
    private val settings: ScrollBreakSettings get() = group?.scrollBreak ?: BreakDoomScrollingFeature

    /** Shows and changes the settings of [group], or the ones new groups start out with. */
    fun bind(group: RuleGroup?) {
        this.group = group
        _cooldownTime.value = TimeUnit.MILLISECONDS.toMinutes(settings.cooldownTime).toInt()
        _detectionSensitivity.value = settings.detectionSensitivity
    }

    private val _cooldownTime: MutableStateFlow<Int> = MutableStateFlow(
        TimeUnit.MILLISECONDS.toMinutes(BreakDoomScrollingFeature.cooldownTime).toInt()
    )
    val cooldownTime: StateFlow<Int> = _cooldownTime

    private val _showCooldownTimeNumberPickerDialog: MutableStateFlow<Boolean> =
        MutableStateFlow(false)
    val showCooldownTimeNumberPickerDialog: StateFlow<Boolean> =
        _showCooldownTimeNumberPickerDialog

    /**
     * Shows/hides the cooldown time number picker dialog.
     */
    fun setCooldownTimeNumberPickerDialogVisible(visible: Boolean) {
        _showCooldownTimeNumberPickerDialog.value = visible
    }

    /**
     * Sets how long an app stays locked after a doom-scrolling incident.
     * @param timeInMinutes the time in minutes
     */
    fun setCooldownTime(timeInMinutes: Int) {
        _cooldownTime.value = timeInMinutes
        settings.cooldownTime = TimeUnit.MINUTES.toMillis(timeInMinutes.toLong())
    }

    private val _detectionSensitivity: MutableStateFlow<DoomScrollingSensitivity> =
        MutableStateFlow(BreakDoomScrollingFeature.detectionSensitivity)
    val detectionSensitivity: StateFlow<DoomScrollingSensitivity> = _detectionSensitivity

    /**
     * Sets how easily the scroll-intensity trigger fires.
     */
    fun setDetectionSensitivity(sensitivity: DoomScrollingSensitivity) {
        _detectionSensitivity.value = sensitivity
        settings.detectionSensitivity = sensitivity
    }
}