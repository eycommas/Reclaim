package com.flx_apps.digitaldetox.reels

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import com.flx_apps.digitaldetox.data.DataStoreProperty
import com.flx_apps.digitaldetox.rules.RuleGroup
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The reels feature's settings, the same for every group. Which groups limit reels, and by how
 * much, is set in each group ([RuleGroup.limitsReels]).
 */
object ReelsSettings {
    private var storedCounting: Boolean by DataStoreProperty(booleanPreferencesKey("reels_counting"), true)
    private var storedLockOnlyReels: Boolean by DataStoreProperty(booleanPreferencesKey("reels_lockOnlyReels"), false)
    private var storedAllowDmReels: Boolean by DataStoreProperty(booleanPreferencesKey("reels_allowDmReels"), true)
    private var storedShowCounter: Boolean by DataStoreProperty(booleanPreferencesKey("reels_showCounter"), false)

    private val _counting = MutableStateFlow(storedCounting)
    private val _lockOnlyReels = MutableStateFlow(storedLockOnlyReels)
    private val _allowDmReels = MutableStateFlow(storedAllowDmReels)
    private val _showCounter = MutableStateFlow(storedShowCounter)

    /** Whether reels are recognised and counted at all. Limits need it. */
    val counting: StateFlow<Boolean> = _counting.asStateFlow()

    /**
     * What a group's lock does to an app with reels: false locks the whole app as for any other,
     * true closes only its reels and leaves the rest of the app usable.
     */
    val lockOnlyReels: StateFlow<Boolean> = _lockOnlyReels.asStateFlow()

    /** Whether a reel a friend sent in Instagram's direct messages stays open under a limit. */
    val allowDmReels: StateFlow<Boolean> = _allowDmReels.asStateFlow()

    /** Whether today's count is shown on screen while watching reels. */
    val showCounter: StateFlow<Boolean> = _showCounter.asStateFlow()

    fun setCounting(on: Boolean) { storedCounting = on; _counting.value = on }
    fun setLockOnlyReels(on: Boolean) { storedLockOnlyReels = on; _lockOnlyReels.value = on }
    fun setAllowDmReels(on: Boolean) { storedAllowDmReels = on; _allowDmReels.value = on }
    fun setShowCounter(on: Boolean) { storedShowCounter = on; _showCounter.value = on }

    /** The apps whose reels Reclaim recognises. */
    val supportedApps: Set<String> get() = ReelAppConfig.reelData.keys

    fun isReelApp(packageName: String): Boolean = packageName in ReelAppConfig.reelData

    /** The installed apps with reels that [group] covers. */
    fun reelAppsOf(context: Context, group: RuleGroup): List<String> {
        val pm = context.packageManager
        return supportedApps.filter { group.appliesTo(it) }.filter {
            runCatching { pm.getApplicationInfo(it, 0); true }.getOrDefault(false)
        }
    }

    /** Whether any installed app of [group] has reels Reclaim recognises. */
    fun hasReelApps(context: Context, group: RuleGroup): Boolean = reelAppsOf(context, group).isNotEmpty()
}
