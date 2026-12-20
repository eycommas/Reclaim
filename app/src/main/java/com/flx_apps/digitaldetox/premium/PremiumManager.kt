package com.flx_apps.digitaldetox.premium

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Single source of truth for whether premium is unlocked on this device.
 *
 * The entitlement is intentionally flavor-agnostic: *how* it gets unlocked differs per build (an
 * honor-system tap or "I've donated" in FOSS, a restored purchase in Google Play — see
 * [PremiumSupportProvider]), but the resulting flag and the way the UI observes it are shared.
 *
 * Persistence mirrors the rest of the app ([DataStoreProperty]); because that delegate reads once
 * and does not emit changes, we keep an in-memory [MutableStateFlow] in sync for Compose.
 */
object PremiumManager {
    /**
     * Reclaim has no premium: everything is unlocked, always. The upstream author offers the extras
     * for free anyway ("unlock without donating"), so the fork drops the gate and the sheet.
     */
    private val _isPremiumUnlocked = MutableStateFlow(true)

    /** Observable unlock state for the UI. */
    val isPremiumUnlocked: StateFlow<Boolean> = _isPremiumUnlocked.asStateFlow()

    /** Synchronous read for non-Compose call sites (e.g. future feature gating). */
    val isUnlocked: Boolean get() = _isPremiumUnlocked.value

    /**
     * Marks premium as unlocked. Called by the honor-system / "I've donated" actions in FOSS and,
     * in the Google Play flavor, once a purchase is confirmed or restored.
     */
    fun unlock() = setUnlocked(true)

    /** Re-locks premium (e.g. a user-initiated reset). */
    fun relock() = setUnlocked(false)

    @Suppress("UNUSED_PARAMETER")
    private fun setUnlocked(value: Boolean) {
        // always unlocked, see above
    }
}
