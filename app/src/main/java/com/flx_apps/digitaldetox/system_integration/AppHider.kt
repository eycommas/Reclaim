package com.flx_apps.digitaldetox.system_integration

import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.provider.Telephony
import android.telecom.TelecomManager
import com.flx_apps.digitaldetox.DetoxDroidApplication

/**
 * Hides and shows apps through the package manager's shell interface, over Shizuku, the way
 * Amarok and Hail do it: `pm disable-user` takes an app out of the launcher altogether and stops
 * it, `pm enable` brings it back with its data intact. Like [DetoxDroidDeviceAdminReceiver]'s
 * hiding, but without device owner.
 *
 * It is harsher than suspending: the launcher drops the app's icon and widgets, and nothing can
 * start it, so the package manager does not keep the user from disabling what the phone needs to
 * be usable. That is done here, see [neverHeld]. See [ShellAppHolder] for why the record matters.
 *
 * An app the user had disabled themselves is never in the record, because it is not a target in
 * the first place, so showing everything again never turns on something they switched off.
 */
object AppHider : ShellAppHolder(
    recordKey = "AppHider_hiddenApps",
    holdCommand = "pm disable-user",
    releaseCommand = "pm enable",
) {
    override fun isInstalledAndNotHeld(packageName: String): Boolean = runCatching {
        when (DetoxDroidApplication.appContext.packageManager
            .getApplicationEnabledSetting(packageName)) {
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT,
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true

            else -> false
        }
    }.getOrDefault(false)

    /**
     * Besides [ShellAppHolder.ALWAYS_SPARED]: every home screen app, the keyboard in use, the
     * phone app and the messages app. Without a launcher or a keyboard the phone could not be
     * used to bring anything back, and a call or a code by SMS must always get through.
     */
    override fun neverHeld(): Set<String> {
        val context = DetoxDroidApplication.appContext
        val pm = context.packageManager
        val spared = ALWAYS_SPARED.toMutableSet()
        pm.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
            PackageManager.MATCH_ALL
        ).forEach { spared += it.activityInfo.packageName }
        Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
            ?.substringBefore('/')?.let { spared += it }
        runCatching {
            context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage
        }.getOrNull()?.let { spared += it }
        runCatching { Telephony.Sms.getDefaultSmsPackage(context) }.getOrNull()
            ?.let { spared += it }
        return spared
    }
}
