package com.flx_apps.digitaldetox.system_integration

import android.content.pm.ApplicationInfo
import com.flx_apps.digitaldetox.DetoxDroidApplication

/**
 * Suspends and releases apps through the package manager's shell interface, over Shizuku.
 *
 * A suspended app is greyed out in the launcher and cannot be started: the system shows a dialog
 * instead. Unlike deactivating an app it needs no device owner, which most phones cannot give,
 * and unlike a blocking overlay the user never gets into the app at all. The package manager
 * refuses the launcher and the dialer by itself. See [ShellAppHolder] for why the record matters.
 *
 * Its exit code does not say whether an app was suspended: a refused one still exits with 0 and
 * prints "new suspended state: false".
 */
object AppSuspender : ShellAppHolder(
    recordKey = "AppSuspender_suspendedApps",
    holdCommand = "pm suspend",
    releaseCommand = "pm unsuspend",
) {
    val hasSuspendedApps: Boolean get() = hasHeldApps

    fun suspend(packageNames: Collection<String>) = hold(packageNames)

    override fun neverHeld(): Set<String> = ALWAYS_SPARED

    override fun isInstalledAndNotHeld(packageName: String): Boolean = runCatching {
        val info = DetoxDroidApplication.appContext.packageManager.getApplicationInfo(packageName, 0)
        info.flags and ApplicationInfo.FLAG_SUSPENDED == 0
    }.getOrDefault(false)
}
