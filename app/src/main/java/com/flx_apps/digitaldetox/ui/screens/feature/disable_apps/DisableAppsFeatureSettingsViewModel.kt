package com.flx_apps.digitaldetox.ui.screens.feature.disable_apps

import com.flx_apps.digitaldetox.rules.RuleGroups
import com.flx_apps.digitaldetox.rules.RuleGroup
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.flx_apps.digitaldetox.features.DisableAppsFeature
import com.flx_apps.digitaldetox.features.DisableAppsMode
import com.flx_apps.digitaldetox.system_integration.AppSuspender
import com.flx_apps.digitaldetox.system_integration.DetoxDroidDeviceAdminReceiver
import com.flx_apps.digitaldetox.ui.screens.feature.FeatureViewModelFactory
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import timber.log.Timber
import javax.inject.Inject

/**
 * The view model for the [DisableAppsFeatureSettingsSection].
 */
@HiltViewModel
class DisableAppsFeatureSettingsViewModel @Inject constructor(application: Application) :
    AndroidViewModel(application) {
    companion object : FeatureViewModelFactory()

    /** The group whose lock is set here, or null for the shared setting, see [bind]. */
    private var group: RuleGroup? = null

    private val _operationMode = MutableStateFlow(DisableAppsFeature.operationMode)
    val operationMode = _operationMode.asStateFlow()

    /** Shows and changes the lock mode of [group], or the one new groups start out with. */
    fun bind(group: RuleGroup?) {
        this.group = group
        _operationMode.value = group?.lockMode ?: DisableAppsFeature.operationMode
    }

    /**
     * Changes how the group's lock keeps apps away.
     * @param mode The new operation mode.
     * @return True if the operation mode was changed, false otherwise.
     * @see DisableAppsMode
     */
    fun changeOperationMode(mode: DisableAppsMode): Boolean {
        Timber.d("Changing operation mode to $mode")
        if (mode == _operationMode.value) return true
        val app = getApplication<Application>()
        if (mode == DisableAppsMode.DEACTIVATE && !DetoxDroidDeviceAdminReceiver.isGranted(app)) {
            return false
        }
        if ((mode == DisableAppsMode.SUSPEND || mode == DisableAppsMode.HIDE) &&
            !AppSuspender.isAvailable
        ) {
            // without Shizuku the mode would look selected and quietly do nothing
            return false
        }
        _operationMode.value = mode
        val group = group
        if (group == null) {
            // only what new groups start out with: nothing is locked in this mode yet
            DisableAppsFeature.operationMode = mode
        } else {
            group.lockMode = mode
            // brings what the group holds back in line: handed back in the old mode, then taken
            // away in the new one
            RuleGroups.onChanged()
        }
        return true
    }
}
