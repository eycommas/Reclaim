package com.flx_apps.digitaldetox.feature_types

/**
 * Marks a [Feature] whose effect the [com.flx_apps.digitaldetox.features.PauseButtonFeature] can
 * temporarily suspend during a pause.
 *
 * A pause suspends groups rather than features; a feature rests while no group it works for is
 * left (see [com.flx_apps.digitaldetox.features.PauseButtonFeature.isFeaturePaused]).
 * Meta-features such as the pause button itself and the commitment password are intentionally *not*
 * pausable — a pause should never lift the commitment lock, and pausing the pause button is
 * meaningless.
 */
interface PausableFeature
