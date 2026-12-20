package com.flx_apps.digitaldetox.system_integration

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import com.flx_apps.digitaldetox.util.PrivilegedShell
import com.flx_apps.digitaldetox.util.ShizukuUtils
import com.flx_apps.digitaldetox.util.hasWriteSecureSettings
import timber.log.Timber

/**
 * "Force enable": puts the accessibility service back whenever something other than the user
 * takes it off the enabled list, a vendor's battery manager, a security app or the system after a
 * crash.
 *
 * [ForceStopRecovery] only repairs what a force stop did, and only while the service's own record
 * says it was running; [com.flx_apps.digitaldetox.workers.ServiceWatchdogWorker] only repairs a
 * service that is still listed but not bound. Anything that unlists it cleanly looks to both like
 * the user switching it off. So the guard keeps its own record of what the user wants, [wantsRunning]:
 * set by every start through [AccessibilityServiceController.activate], cleared only by the in-app
 * stop. While the guard is on and the user wants the service, being unlisted is always repaired.
 *
 * The repair writes the secure setting, which needs WRITE_SECURE_SETTINGS. Switching the guard on
 * grants it through Shizuku (or root) once, and the permission then stays until an uninstall, so
 * later repairs need no Shizuku. Where it is missing anyway, the repair goes through Shizuku's shell.
 *
 * What no app can get around: a force stop keeps every piece of the app from running, observer,
 * watchdog and boot receiver alike, until something launches it again. The guard repairs at the
 * first start after that, and the in-app stop always wins: it clears [wantsRunning] first.
 */
object AccessibilityGuard {
    private const val PREFS = "accessibility_guard"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_WANTS_RUNNING = "wants_running"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Whether the guard is switched on. */
    fun isEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_ENABLED, false)

    /** Whether the user last started the service rather than stopping it in the app. */
    fun wantsRunning(context: Context): Boolean = prefs(context).getBoolean(KEY_WANTS_RUNNING, false)

    fun setWantsRunning(context: Context, wants: Boolean) =
        prefs(context).edit().putBoolean(KEY_WANTS_RUNNING, wants).apply()

    /** Whether the guard could repair anything right now, without asking the user first. */
    fun canRepair(context: Context): Boolean =
        context.hasWriteSecureSettings() || ShizukuUtils.canExecuteCommandsSilently()

    /**
     * Switches the guard on or off. Switching it on grants WRITE_SECURE_SETTINGS through Shizuku or
     * root where it is missing, takes a service that is running now as one the user wants, and
     * repairs right away. [onDone] learns, on the main thread, whether the guard is on afterwards:
     * false when there was neither the permission nor a way to grant it.
     */
    fun setEnabled(context: Context, enabled: Boolean, onDone: (Boolean) -> Unit) {
        val app = context.applicationContext
        if (!enabled) {
            prefs(app).edit().putBoolean(KEY_ENABLED, false).apply()
            onDone(false)
            return
        }
        val switchOn = {
            prefs(app).edit().putBoolean(KEY_ENABLED, true).apply()
            if (AccessibilityServiceController.isEnabledInSettings(app)) setWantsRunning(app, true)
            ensure(app)
            com.flx_apps.digitaldetox.workers.ServiceReliabilityScheduler.schedule(app)
        }
        if (app.hasWriteSecureSettings()) {
            switchOn()
            onDone(true)
            return
        }
        if (!ShizukuUtils.canExecuteCommandsSilently()) {
            onDone(false)
            return
        }
        Thread {
            PrivilegedShell.grantWriteSecureSettings(app) { granted ->
                Timber.i("AccessibilityGuard: WRITE_SECURE_SETTINGS granted=%b", granted)
                // Shizuku can still repair without the permission, so the guard goes on either way
                switchOn()
                onDone(true)
            }
        }.start()
    }

    /**
     * Puts the service back on the enabled list if the guard is on, the user wants it running and
     * it is not listed. Safe to call from anywhere, as often as wanted.
     */
    fun ensure(context: Context) {
        val app = context.applicationContext
        if (!isEnabled(app) || !wantsRunning(app)) return
        if (AccessibilityServiceController.isEnabledInSettings(app)) return
        Timber.w("AccessibilityGuard: the service was switched off behind the user's back, repairing")
        if (app.hasWriteSecureSettings()) {
            runCatching { AccessibilityServiceController.activate(app) }
                .onFailure { Timber.w(it, "AccessibilityGuard: repair failed") }
            return
        }
        if (!ShizukuUtils.canExecuteCommandsSilently()) {
            Timber.w("AccessibilityGuard: neither WRITE_SECURE_SETTINGS nor Shizuku, cannot repair")
            return
        }
        val component = AccessibilityServiceController.AccessibilityServiceComponent
        val current = Settings.Secure.getString(
            app.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ).orEmpty().split(':').filter { it.isNotBlank() }
        val list = (current + component).distinct().joinToString(":")
        // the list holds component names only: letters, digits, '.', '_', '$', '/' and ':'
        if (!list.matches(Regex("[A-Za-z0-9._$/:]+"))) return
        ShizukuUtils.executeCommand(
            "settings put secure enabled_accessibility_services '$list'\n" +
                    "settings put secure accessibility_enabled 1"
        ) { success, output -> Timber.i("AccessibilityGuard: shell repair %b %s", success, output) }
    }

    private var observer: ContentObserver? = null

    /**
     * Repairs the moment the enabled list changes, for as long as the process lives. Started once
     * per process; the watchdog covers the time the process is gone.
     */
    fun startWatching(context: Context) {
        if (observer != null) return
        val app = context.applicationContext
        val handler = Handler(Looper.getMainLooper())
        observer = object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) {
                // a moment's delay: the in-app stop clears wantsRunning before it unlists, and the
                // system's own toggle writes the list more than once
                handler.removeCallbacksAndMessages(null)
                handler.postDelayed({ ensure(app) }, 1_500)
            }
        }.also {
            app.contentResolver.registerContentObserver(
                Settings.Secure.getUriFor(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES), false, it
            )
        }
    }
}
