package com.flx_apps.digitaldetox.system_integration

import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.flx_apps.digitaldetox.MainActivity
import java.lang.ref.WeakReference

/**
 * Whether Reclaim's own screen is the one the user is looking at. For any other app that has to be
 * worked out from window events, which leave gaps: a music bubble, an edge panel or a screenshot
 * preview of a package of its own takes the front for a moment, and when it goes no event says that
 * the screen below is back. For Reclaim's own screen there is nothing to work out, the activity
 * knows, so the service goes by it (see [DetoxDroidAccessibilityService.onOwnScreen]). Without
 * that, a group that grays everything turned Reclaim itself gray until the next app switch, and
 * its budget went on counting.
 *
 * Only [MainActivity] counts. The wait before an app and the like are screens of ours too, but
 * they belong to the app they stand in front of.
 */
object OwnScreen : Application.ActivityLifecycleCallbacks {
    private var resumed = WeakReference<Activity>(null)

    /**
     * True while [MainActivity] is resumed and has the screen to itself. Next to another app, or
     * as a small window over one, it says nothing about which of the two is being used.
     */
    val isInFront: Boolean
        get() = resumed.get()?.let { !it.isInMultiWindowMode && !it.isInPictureInPictureMode } == true

    fun startWatching(app: Application) = app.registerActivityLifecycleCallbacks(this)

    override fun onActivityResumed(activity: Activity) {
        if (activity !is MainActivity) return
        resumed = WeakReference(activity)
        DetoxDroidAccessibilityService.instance?.onOwnScreen()
    }

    override fun onActivityPaused(activity: Activity) {
        if (resumed.get() !== activity) return
        resumed.clear()
        // an app whose window event came before this did was not listened to
        DetoxDroidAccessibilityService.instance?.checkLockedAppInFront()
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivityStarted(activity: Activity) = Unit
    override fun onActivityStopped(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit
}
