package com.flx_apps.digitaldetox.ui.theme

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.flx_apps.digitaldetox.data.DataStoreProperty
import com.flx_apps.digitaldetox.data.DataStorePropertyTransformer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import timber.log.Timber

/**
 * App-level look and feel. Follows the system unless the user says otherwise.
 */
object AppearanceSettings {
    enum class ThemeMode { SYSTEM, LIGHT, DARK }

    /**
     * The app's colors. [AUTO] takes them from the wallpaper (Android 12+, Reclaim's own colors
     * below that); the others are Reclaim's palettes, one per launcher icon, see [ReclaimSchemes].
     */
    enum class ColorPalette { AUTO, RECLAIM, SUNSET, FOREST, GRAPE, MIDNIGHT, GRAPHITE }

    /**
     * The launcher icon. Each is an activity alias of MainActivity in the manifest, named
     * `Launcher<Name>`; exactly one of them is enabled.
     */
    enum class AppIcon(val aliasName: String) {
        RECLAIM("LauncherReclaim"), SUNSET("LauncherSunset"), FOREST("LauncherForest"),
        GRAPE("LauncherGrape"), MIDNIGHT("LauncherMidnight"), GRAPHITE("LauncherGraphite"),
    }

    private var persistedThemeMode: ThemeMode by DataStoreProperty(
        stringPreferencesKey("appearance_themeMode"),
        ThemeMode.SYSTEM,
        dataTransformer = DataStorePropertyTransformer.EnumStorePropertyTransformer(
            ThemeMode::class.java
        )
    )

    private var persistedPalette: ColorPalette by DataStoreProperty(
        stringPreferencesKey("appearance_colorPalette"),
        ColorPalette.RECLAIM,
        dataTransformer = DataStorePropertyTransformer.EnumStorePropertyTransformer(
            ColorPalette::class.java
        )
    )

    private var persistedPureBlack: Boolean by DataStoreProperty(
        booleanPreferencesKey("appearance_pureBlack"), false
    )

    private var persistedAppIcon: AppIcon by DataStoreProperty(
        stringPreferencesKey("appearance_appIcon"),
        AppIcon.RECLAIM,
        dataTransformer = DataStorePropertyTransformer.EnumStorePropertyTransformer(
            AppIcon::class.java
        )
    )

    private val _themeMode = MutableStateFlow(persistedThemeMode)
    private val _palette = MutableStateFlow(persistedPalette)
    private val _pureBlack = MutableStateFlow(persistedPureBlack)
    private val _appIcon = MutableStateFlow(persistedAppIcon)

    /** Observed by the theme, so a change applies to every open screen without a restart. */
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()
    val palette: StateFlow<ColorPalette> = _palette.asStateFlow()
    val pureBlack: StateFlow<Boolean> = _pureBlack.asStateFlow()
    val appIcon: StateFlow<AppIcon> = _appIcon.asStateFlow()

    /** Touches the object, so its stored choice is read here and not in the first composition. */
    fun preload() = Unit

    fun setThemeMode(mode: ThemeMode) {
        persistedThemeMode = mode
        _themeMode.value = mode
    }

    fun setPalette(palette: ColorPalette) {
        persistedPalette = palette
        _palette.value = palette
    }

    fun setPureBlack(pureBlack: Boolean) {
        persistedPureBlack = pureBlack
        _pureBlack.value = pureBlack
    }

    /**
     * Switches the launcher icon: enables [icon]'s alias first and disables every other one after,
     * so there is never a moment without a launcher entry. The launcher picks the change up on its
     * own, which can take a few seconds.
     */
    fun setAppIcon(context: Context, icon: AppIcon) {
        val pm = context.packageManager
        val pkg = context.packageName
        val base = MainActivityPackage
        runCatching {
            pm.setComponentEnabledSetting(
                ComponentName(pkg, "$base.${icon.aliasName}"),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP
            )
            AppIcon.entries.filter { it != icon }.forEach {
                pm.setComponentEnabledSetting(
                    ComponentName(pkg, "$base.${it.aliasName}"),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP
                )
            }
            persistedAppIcon = icon
            _appIcon.value = icon
        }.onFailure { Timber.w(it, "Could not switch the launcher icon to %s", icon) }
    }

    /** The package the aliases' names live in: the code's, not the application id. */
    private val MainActivityPackage = com.flx_apps.digitaldetox.MainActivity::class.java.`package`!!.name
}
