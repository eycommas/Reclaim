package com.flx_apps.digitaldetox.features

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.flx_apps.digitaldetox.OneMinuteInMs
import com.flx_apps.digitaldetox.R
import com.flx_apps.digitaldetox.data.DataStore
import com.flx_apps.digitaldetox.data.DataStoreProperty
import com.flx_apps.digitaldetox.data.loadValue
import com.flx_apps.digitaldetox.feature_types.Feature
import com.flx_apps.digitaldetox.feature_types.FeatureTexts
import com.flx_apps.digitaldetox.feature_types.LockableFeature
import com.flx_apps.digitaldetox.feature_types.PausableFeature
import com.flx_apps.digitaldetox.features.PauseButtonFeature.hardwareKey
import com.flx_apps.digitaldetox.rules.GroupId
import com.flx_apps.digitaldetox.rules.RuleGroups
import com.flx_apps.digitaldetox.rules.Rules
import com.flx_apps.digitaldetox.system_integration.DetoxDroidAccessibilityService
import com.flx_apps.digitaldetox.system_integration.PauseInteractionService
import com.flx_apps.digitaldetox.system_integration.PauseTileService
import com.flx_apps.digitaldetox.system_integration.ScreenTimeSurfaces
import com.flx_apps.digitaldetox.ui.screens.feature.pause_button.PauseButtonFeatureSettingsSection
import com.flx_apps.digitaldetox.util.TrustedClock
import timber.log.Timber
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.concurrent.TimeUnit

/**
 * The [PauseButtonFeature] can be used to pause DetoxDroid for a defined amount of time. A pause
 * suspends groups: every one but those in [pauseExemptGroupIds], and Do Not Disturb, which belongs
 * to no group, unless [pausesDoNotDisturb] is off. A suspended group covers nothing until the pause
 * is over (see [Rules.resolve]); a feature that has no other group left to work for is told to
 * stop through [Feature.onPause], see [isFeaturePaused].
 *
 * The user can pause DetoxDroid:
 *
 * - by long-pressing the hardware key defined in [hardwareKey] for 2 seconds (see
 * [DetoxDroidAccessibilityService.onKeyEvent],
 *
 * - by clicking the pause button in the quick settings tile (see [PauseTileService]), or
 *
 * - by setting DetoxDroid as default assistant app (see [PauseInteractionService]).
 */
object PauseButtonFeature : Feature(), LockableFeature {
    override val texts: FeatureTexts = FeatureTexts(
        title = R.string.feature_pause,
        subtitle = R.string.feature_pause_subtitle,
        description = R.string.feature_pause_description,
    )
    override val iconRes: Int = R.drawable.ic_pause
    override val settingsContent: @Composable () -> Unit = {
        PauseButtonFeatureSettingsSection()
    }

    /**
     * The duration of the pause in milliseconds.
     */
    var pauseDuration: Long by DataStoreProperty(
        longPreferencesKey("${id}_pauseDuration"), TimeUnit.MINUTES.toMillis(3)
    )

    /**
     * The minimum time that has to pass between two pauses in milliseconds.
     * If the user pauses the app before this time has passed, the pause will be ignored.
     * This is useful to prevent the user from pausing the app and immediately unpausing it again
     * (and thereby tricking themselves).
     */
    var timeBetweenPausesDuration: Long by DataStoreProperty(
        longPreferencesKey("${id}_timeBetweenPausesDuration"), TimeUnit.MINUTES.toMillis(0)
    )

    /**
     * The hardware key that can be used to pause DetoxDroid by long-pressing it for 2 seconds.
     */
    var hardwareKey: Int by DataStoreProperty(
        intPreferencesKey("${id}_hardwareKey"), KeyEvent.KEYCODE_UNKNOWN
    )

    /**
     * The groups that keep running through a pause. The exceptions are stored rather than the
     * groups a pause affects, so without any choice a pause suspends all of them, and a group made
     * later is suspended as well.
     */
    var pauseExemptGroupIds: Set<GroupId> by DataStoreProperty(
        stringSetPreferencesKey("${id}_exemptGroupIds"), setOf()
    )

    /**
     * Whether a pause also lifts Do Not Disturb. It has a schedule of its own and belongs to no
     * group. Starts out as it was chosen when a pause affected features instead of groups.
     */
    var pausesDoNotDisturb: Boolean by DataStoreProperty(
        booleanPreferencesKey("${id}_pausesDoNotDisturb"),
        DataStore.loadValue<Set<String>>(stringSetPreferencesKey("${id}_exemptFeatureIds"))
            ?.contains(DoNotDisturbFeatureId) != true
    )

    /** Whether a running pause suspends the group with [groupId]. */
    fun isGroupPaused(groupId: GroupId): Boolean = isPausing() && groupId !in pauseExemptGroupIds

    /**
     * Whether a running pause leaves [feature] without anything to do: Do Not Disturb by the
     * user's choice, a step feature once every switched-on group that uses it is suspended. While
     * one still needs it, the feature runs and the groups' answers leave the suspended ones out.
     * Consulted by the accessibility service before dispatching events to a feature.
     */
    fun isFeaturePaused(feature: Feature): Boolean {
        if (!isPausing() || feature !is PausableFeature) return false
        if (feature.id == DoNotDisturbFeatureId) return pausesDoNotDisturb
        return RuleGroups.enabled().none { it.usesFeature(feature) && !isGroupPaused(it.id) }
    }

    /** The features the running pause has told to stop, and that are to be started again. */
    private val suspendedFeatures = mutableSetOf<Feature>()

    /** Starts [features], or leaves the ones a running pause suspends for its end. */
    fun startUnlessPaused(context: Context, features: Collection<Feature>) = features.forEach {
        if (isFeaturePaused(it)) {
            suspendedFeatures += it
        } else {
            suspendedFeatures -= it
            it.onStart(context)
        }
    }

    /**
     * Stops the running features the pause leaves without work and starts the ones that have some
     * again: when a pause begins or ends, and when the groups change under one.
     */
    fun syncSuspendedFeatures(context: Context) {
        val active = FeaturesProvider.activeFeatures
        suspendedFeatures.filter { it !in active || !isFeaturePaused(it) }.forEach {
            suspendedFeatures -= it
            if (it in active) it.onStart(context)
        }
        active.filter { it != this && isFeaturePaused(it) && it !in suspendedFeatures }.forEach {
            suspendedFeatures += it
            it.onPause(context)
        }
    }

    /**
     * When the running pause ends, in [SystemClock.elapsedRealtime], 0 without one. No date or
     * time setting moves it, and a pause does not outlive the process that started it.
     */
    private var pauseEndsAtElapsed = 0L

    /**
     * When the last pause ended, or is going to, on [TrustedClock]. Kept across restarts, so the
     * time between pauses holds after a reboot, and written when a pause starts already, so a
     * process that dies in the middle of one does not skip it either.
     */
    private var lastPauseEndsAt: Long by DataStoreProperty(
        longPreferencesKey("${id}_lastPauseEndsAt"), 0L
    )

    /** How much of the running pause is left, 0 without one. */
    private fun remainingMs(): Long =
        (pauseEndsAtElapsed - SystemClock.elapsedRealtime()).coerceAtLeast(0L)

    /** When the running pause ends on the clock the user reads, 0 without one. */
    val pauseUntil: Long
        get() = if (isPausing()) System.currentTimeMillis() + remainingMs() else 0L

    /** The end of the running pause as a time of day, e.g. "21:30". */
    fun endsAtText(): String =
        Instant.ofEpochMilli(pauseUntil).atZone(ZoneId.systemDefault()).toLocalTime()
            .format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))

    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

    /**
     * Fires when the pause expires on its own, so features restart and the notification/tile stop
     * claiming a pause is still running (previously the stale "Resume" action would silently start
     * a new pause).
     */
    private val autoResumeRunnable: Runnable = object : Runnable {
        override fun run() {
            kotlin.runCatching {
                // the handler's clock stands still in deep sleep, so it never fires early, but
                // come back for the rest in case it ever does
                if (isPausing()) mainHandler.postDelayed(this, remainingMs() + 250)
                else resume()
            }.onFailure { Timber.e(it, "Could not end the pause") }
        }
    }

    /**
     * Called when the feature itself is deactivated or paused as a feature (NOT when the user
     * presses the pause button — that is [beginPause]). A running pause must not survive the
     * feature being switched off, otherwise DetoxDroid would stay paused with no way to resume.
     */
    override fun onPause(context: Context) {
        if (isPausing()) resume() else mainHandler.removeCallbacks(autoResumeRunnable)
    }

    /**
     * Starts a user-initiated pause, which lasts until [pauseUntil].
     */
    private fun beginPause(context: Context) {
        pauseEndsAtElapsed = SystemClock.elapsedRealtime() + pauseDuration
        lastPauseEndsAt = TrustedClock.now() + pauseDuration
        mainHandler.removeCallbacks(autoResumeRunnable)
        mainHandler.postDelayed(autoResumeRunnable, pauseDuration + 250)
        Toast.makeText(
            context, context.getString(
                R.string.app_quickSettingsTile_paused,
                TimeUnit.MILLISECONDS.toMinutes(pauseDuration)
            ), Toast.LENGTH_SHORT
        ).show()

        // Update the foreground notification to reflect paused state
        DetoxDroidAccessibilityService.instance?.updateForegroundNotification()
    }

    fun togglePause(context: Context) {
        if (!isActivated) return
        if (isPausing()) {
            resume()
            return
        }
        if (EmergencyBrakeFeature.isBraking()) {
            // a pause would undo the brake with one tap, which is the tap it was pulled against
            Toast.makeText(
                context,
                context.getString(R.string.feature_brake_noPause, EmergencyBrakeFeature.endsAtText()),
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        val timeSincePauseEnd = TrustedClock.now() - lastPauseEndsAt
        if (timeBetweenPausesDuration > 0 && timeSincePauseEnd < timeBetweenPausesDuration) {
            // ignore pause and tell the user how long they have to wait (rounded up)
            val minutesUntilNextPause =
                (timeBetweenPausesDuration - timeSincePauseEnd + OneMinuteInMs - 1) / OneMinuteInMs
            Toast.makeText(
                context,
                context.getString(R.string.app_quickSettingsTile_noPause, minutesUntilNextPause),
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        pauseFeatures(context)
    }

    fun pauseFeatures(context: Context, stop: Boolean = false) {
        if (!isActivated && !stop) return
        if (stop) {
            // a full stop suspends everything, whatever a pause would leave running
            FeaturesProvider.featureList.forEach {
                if (it != this && it.isActive()) it.onPause(context)
            }
            suspendedFeatures.clear()
            // a stopped DetoxDroid sees no app switches that could end a budget's session later
            Rules.onNothingInFront()
            DetoxDroidAccessibilityService.updateState()
            return
        }
        beginPause(context)
        DetoxDroidAccessibilityService.updateState()
        Rules.onPauseChanged()
        syncSuspendedFeatures(context)
        applyToRunningFeatures(context)
    }

    /** The user changed what the running pause suspends. */
    fun onAffectedChanged(context: Context) {
        if (!isPausing() || DetoxDroidAccessibilityService.instance == null) return
        Rules.onPauseChanged()
        syncSuspendedFeatures(context)
        applyToRunningFeatures(context)
    }

    /**
     * The features that go on through a pause judge the app in front and the locked apps again:
     * the groups that count have changed, and no window event says so.
     */
    private fun applyToRunningFeatures(context: Context) {
        Rules.reevaluateForeground()
        DisableAppsFeature.onLocksChanged(context)
        // the cards say which groups are paused
        RuleGroups.onNumbersChanged()
        ScreenTimeSurfaces.invalidate(context)
    }

    fun resume() {
        // the "minimum time between pauses" counts from the actual end of the pause, an early
        // one included
        if (isPausing()) lastPauseEndsAt = TrustedClock.now()
        pauseEndsAtElapsed = 0L
        mainHandler.removeCallbacks(autoResumeRunnable)
        val service = DetoxDroidAccessibilityService.instance
        if (service == null) {
            suspendedFeatures.clear()
            DetoxDroidAccessibilityService.updateState()
            return
        }
        DetoxDroidAccessibilityService.updateState()
        Rules.onPauseChanged()
        // restart what the pause suspended; everything else kept running
        syncSuspendedFeatures(service)
        // Update the foreground notification to reflect resumed state
        service.updateForegroundNotification()
        // the app in front counts again, and the features judge it as if it had just come up
        applyToRunningFeatures(service)
    }

    fun isPausing(): Boolean = SystemClock.elapsedRealtime() < pauseEndsAtElapsed
}