package com.flx_apps.digitaldetox.system_integration

import androidx.datastore.preferences.core.booleanPreferencesKey
import com.flx_apps.digitaldetox.data.DataStoreProperty

/**
 * App-level reliability settings. Opt-in and off by default.
 */
object ReliabilitySettings {
    /**
     * When on, the accessibility service runs as a foreground service (ongoing notification) for its
     * whole lifetime, keeping its process at foreground priority so it is less likely to be killed.
     */
    var keepServiceAliveEnabled: Boolean by DataStoreProperty(
        booleanPreferencesKey("reliability_keepServiceAlive"), false
    )

    /**
     * When on, the ongoing notification comes back the moment it is swiped away. Since Android 14
     * the user can dismiss the notification of a foreground service like any other, "ongoing" or
     * not. Implies the notification, and with it the foreground service.
     * @see NotificationDismissedReceiver
     */
    var pinNotification: Boolean by DataStoreProperty(
        booleanPreferencesKey("reliability_pinNotification"), false
    )
}
