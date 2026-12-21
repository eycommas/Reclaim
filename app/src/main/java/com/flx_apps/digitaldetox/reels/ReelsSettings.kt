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
 * The reels feature's settings, the same for every group: how reels are limited, the lock's
 * choice, the counter on screen. Which groups limit reels is set in each group
 * ([RuleGroup.limitsReels]).
 */
object ReelsSettings {
    private var storedCounting: Boolean by DataStoreProperty(booleanPreferencesKey("reels_counting"), true)
    private var storedLockOnlyReels: Boolean by DataStoreProperty(booleanPreferencesKey("reels_lockOnlyReels"), false)
    private var storedAllowDmReels: Boolean by DataStoreProperty(booleanPreferencesKey("reels_allowDmReels"), true)
    private var storedShowCounter: Boolean by DataStoreProperty(booleanPreferencesKey("reels_showCounter"), false)

    private var storedBlockAll: Boolean by DataStoreProperty(booleanPreferencesKey("reels_blockAll"), false)
    private var storedDailyLimit: Int by DataStoreProperty(intPreferencesKey("reels_dailyLimit"), 20)
    private var storedCounter: String by DataStoreProperty(stringPreferencesKey("reels_counterConfig"), "")

    private val _counting = MutableStateFlow(storedCounting)
    private val _blockAll = MutableStateFlow(storedBlockAll)
    private val _dailyLimit = MutableStateFlow(storedDailyLimit)
    private val _counter = MutableStateFlow(ReelCounterOverlayConfig.decode(storedCounter))

    /**
     * What "Limit reels" does in the groups that have it on: false allows [dailyLimit] reels a day
     * across the group's apps, true closes every reel, however few.
     */
    val blockAll: StateFlow<Boolean> = _blockAll.asStateFlow()

    /** How many reels a day the apps of a group with "Limit reels" on may show together. */
    val dailyLimit: StateFlow<Int> = _dailyLimit.asStateFlow()

    /** How the counter on screen looks and where it sits, Curbox's options. */
    val counter: StateFlow<ReelCounterOverlayConfig> = _counter.asStateFlow()

    fun setBlockAll(on: Boolean) { storedBlockAll = on; _blockAll.value = on; groupsChanged() }
    fun setDailyLimit(limit: Int) {
        val v = limit.coerceIn(1, MAX_DAILY_LIMIT)
        storedDailyLimit = v; _dailyLimit.value = v; groupsChanged()
    }

    const val MAX_DAILY_LIMIT = 9999

    /** The groups' sentences and locks read these settings, so they are told of a change. */
    private fun groupsChanged() {
        runCatching { com.flx_apps.digitaldetox.rules.RuleGroups.onChanged() }
    }

    /** Whether reel screens need recognising at all: to count them, or to close them. */
    val detecting: Boolean get() = counting.value || blockAll.value || lockOnlyReels.value
    fun setCounter(config: ReelCounterOverlayConfig) {
        storedCounter = config.encode(); _counter.value = config
    }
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

    fun setCounting(on: Boolean) { storedCounting = on; _counting.value = on; groupsChanged() }
    fun setLockOnlyReels(on: Boolean) { storedLockOnlyReels = on; _lockOnlyReels.value = on; groupsChanged() }
    fun setAllowDmReels(on: Boolean) { storedAllowDmReels = on; _allowDmReels.value = on }
    fun setShowCounter(on: Boolean) { storedShowCounter = on; _showCounter.value = on }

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
