package com.flx_apps.digitaldetox.rules

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.flx_apps.digitaldetox.data.DataStoreProperty
import com.flx_apps.digitaldetox.data.DataStorePropertyTransformer
import com.flx_apps.digitaldetox.features.BreakDoomScrollingFeature
import com.flx_apps.digitaldetox.features.DoomScrollingSensitivity
import com.flx_apps.digitaldetox.features.GrayscaleAppsFeature
import com.flx_apps.digitaldetox.features.ScreenFilterMode

/**
 * How gray looks: which filters run and how strongly. Every group has its own
 * ([RuleGroup.grayLook]); [GrayscaleAppsFeature] keeps one for what no group covers, which is what
 * a brake turns gray, and for new groups to start from.
 */
interface GrayLook {
    /** Whether the system color filter is switched to grayscale. Needs WRITE_SECURE_SETTINGS. */
    var systemGrayscale: Boolean

    /** Whether the system's extra dim goes on with it. */
    var extraDim: Boolean

    /** Whether the screen filter overlay is used instead of, or on top of, the system filter. */
    var screenFilterMode: ScreenFilterMode

    /** How strong the screen filter is, in percent: both the gray wash and the blur. */
    var screenFilterIntensity: Int

    /** Whether the screen filter also blurs what is behind it. */
    var screenFilterBlur: Boolean

    /** Whether the screen filter washes the color out of what is behind it. */
    var screenFilterShade: Boolean

    /** Whether windows that are not full screen (the keyboard, the volume panel) change nothing. */
    var ignoreNonFullScreenApps: Boolean
}

/** How scrolling is judged and what a break costs, see [BreakDoomScrollingFeature]. */
interface ScrollBreakSettings {
    /** How long an app, or the feed in it, stays locked after a break. */
    var cooldownTime: Long

    /** How easily the scroll-intensity trigger fires. */
    var detectionSensitivity: DoomScrollingSensitivity
}

/** A group's own [GrayLook]. What it never set is what was set for every group before 3.10. */
internal class GroupGrayLook(id: GroupId) : GrayLook {
    override var systemGrayscale: Boolean by DataStoreProperty(
        booleanPreferencesKey("${id}_gray_system"), GrayscaleAppsFeature.systemGrayscale
    )
    override var extraDim: Boolean by DataStoreProperty(
        booleanPreferencesKey("${id}_gray_extraDim"), GrayscaleAppsFeature.extraDim
    )
    override var screenFilterMode: ScreenFilterMode by DataStoreProperty(
        stringPreferencesKey("${id}_gray_filterMode"),
        GrayscaleAppsFeature.screenFilterMode,
        dataTransformer = DataStorePropertyTransformer.EnumStorePropertyTransformer(
            ScreenFilterMode::class.java
        )
    )
    override var screenFilterIntensity: Int by DataStoreProperty(
        intPreferencesKey("${id}_gray_filterIntensity"), GrayscaleAppsFeature.screenFilterIntensity
    )
    override var screenFilterBlur: Boolean by DataStoreProperty(
        booleanPreferencesKey("${id}_gray_filterBlur"), GrayscaleAppsFeature.screenFilterBlur
    )
    override var screenFilterShade: Boolean by DataStoreProperty(
        booleanPreferencesKey("${id}_gray_filterShade"), GrayscaleAppsFeature.screenFilterShade
    )
    override var ignoreNonFullScreenApps: Boolean by DataStoreProperty(
        booleanPreferencesKey("${id}_gray_ignoreNonFullScreen"),
        GrayscaleAppsFeature.ignoreNonFullScreenApps
    )
}

/** A group's own [ScrollBreakSettings], see [GroupGrayLook]. */
internal class GroupScrollBreakSettings(id: GroupId) : ScrollBreakSettings {
    override var cooldownTime: Long by DataStoreProperty(
        longPreferencesKey("${id}_scroll_cooldownTime"), BreakDoomScrollingFeature.cooldownTime
    )
    override var detectionSensitivity: DoomScrollingSensitivity by DataStoreProperty(
        stringPreferencesKey("${id}_scroll_sensitivity"),
        BreakDoomScrollingFeature.detectionSensitivity,
        dataTransformer = DataStorePropertyTransformer.EnumStorePropertyTransformer(
            DoomScrollingSensitivity::class.java
        )
    )
}
