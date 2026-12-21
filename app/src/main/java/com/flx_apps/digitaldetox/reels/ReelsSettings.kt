package com.flx_apps.digitaldetox.reels

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.flx_apps.digitaldetox.data.DataStoreProperty
import com.flx_apps.digitaldetox.rules.RuleGroup
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The reels feature's settings that hold for every group: counting, Instagram's direct messages,
 * the counter on screen. How a group limits reels and what its lock does to them is the group's
 * own ([RuleGroup.limitsReels], [RuleGroup.reelsBlockAll], [RuleGroup.reelLimit],
 * [RuleGroup.lockOnlyReels]).
 */
object ReelsSettings {
    private var storedCounting: Boolean by DataStoreProperty(booleanPreferencesKey("reels_counting"), true)
    private var storedAllowDmReels: Boolean by DataStoreProperty(booleanPreferencesKey("reels_allowDmReels"), true)
    private var storedShowCounter: Boolean by DataStoreProperty(booleanPreferencesKey("reels_showCounter"), false)
    private var storedCounter: String by DataStoreProperty(stringPreferencesKey("reels_counterConfig"), "")

    // Before 3.9.3 these were the same for every group; a group now starts from what was set then.
    private val storedLockOnlyReels: Boolean by DataStoreProperty(booleanPreferencesKey("reels_lockOnlyReels"), false)
    private val storedBlockAll: Boolean by DataStoreProperty(booleanPreferencesKey("reels_blockAll"), false)
    private val storedDailyLimit: Int by DataStoreProperty(intPreferencesKey("reels_dailyLimit"), 20)
    val legacyLockOnlyReels: Boolean get() = storedLockOnlyReels
    val legacyBlockAll: Boolean get() = storedBlockAll
    val legacyDailyLimit: Int get() = storedDailyLimit

    const val MAX_DAILY_LIMIT = 9999

    private val _counting = MutableStateFlow(storedCounting)
    private val _allowDmReels = MutableStateFlow(storedAllowDmReels)
    private val _showCounter = MutableStateFlow(storedShowCounter)
    private val _counter = MutableStateFlow(ReelCounterOverlayConfig.decode(storedCounter))

    /** Whether reels are recognised and counted at all. Daily limits need it. */
    val counting: StateFlow<Boolean> = _counting.asStateFlow()

    /** Whether a reel a friend sent in Instagram's direct messages stays open under a limit. */
    val allowDmReels: StateFlow<Boolean> = _allowDmReels.asStateFlow()

    /** Whether today's count is shown on screen while watching reels. */
    val showCounter: StateFlow<Boolean> = _showCounter.asStateFlow()

    /** How the counter on screen looks and where it sits, Curbox's options. */
    val counter: StateFlow<ReelCounterOverlayConfig> = _counter.asStateFlow()

    fun setCounting(on: Boolean) { storedCounting = on; _counting.value = on; groupsChanged() }
    fun setAllowDmReels(on: Boolean) { storedAllowDmReels = on; _allowDmReels.value = on }
    fun setShowCounter(on: Boolean) { storedShowCounter = on; _showCounter.value = on }
    fun setCounter(config: ReelCounterOverlayConfig) {
        storedCounter = config.encode(); _counter.value = config
    }

    /** The groups' sentences and locks read these settings, so they are told of a change. */
    fun groupsChanged() {
        runCatching { com.flx_apps.digitaldetox.rules.RuleGroups.onChanged() }
    }

    /**
     * Whether reel screens need recognising at all: to count them, or for a switched-on group that
     * closes every reel or closes reels when it locks. A daily limit needs counting anyway.
     */
    val detecting: Boolean
        get() = counting.value || runCatching {
            com.flx_apps.digitaldetox.rules.RuleGroups.enabled().any {
                (it.limitsReels && it.reelsBlockAll) || (it.lockOnlyReels && it.locks)
            }
        }.getOrDefault(false)

    /** The apps whose reels Reclaim recognises. */
    val supportedApps: Set<String> get() = ReelAppConfig.reelData.keys

    fun isReelApp(packageName: String): Boolean = packageName in ReelAppConfig.reelData

    /**
     * The apps with reels that [group] covers, installed or not: cheap, no system call, for summing
     * counts on every reel event (an app that is not installed has no counts anyway).
     */
    fun reelAppsCoveredBy(group: RuleGroup): List<String> = supportedApps.filter { group.appliesTo(it) }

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
