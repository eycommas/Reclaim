package com.flx_apps.digitaldetox

import com.flx_apps.digitaldetox.feature_types.Feature
import com.flx_apps.digitaldetox.feature_types.PausableFeature
import com.flx_apps.digitaldetox.features.BreakDoomScrollingFeature
import com.flx_apps.digitaldetox.features.CommitmentPasswordFeature
import com.flx_apps.digitaldetox.features.DisableAppsFeature
import com.flx_apps.digitaldetox.features.DoNotDisturbFeature
import com.flx_apps.digitaldetox.features.GrayscaleAppsFeature
import com.flx_apps.digitaldetox.features.PauseButtonFeature
import com.flx_apps.digitaldetox.rules.RuleGroup
import com.flx_apps.digitaldetox.rules.RuleGroups
import com.flx_apps.digitaldetox.rules.Rules
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Verifies what a pause affects: the groups it suspends, the ones it leaves alone, and which
 * features have nothing left to do for its duration ([PauseButtonFeature.isFeaturePaused]).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PausableFeatureTest {

    private val context get() = RuntimeEnvironment.getApplication()

    @Before
    fun setUp() {
        DetoxDroidApplication.appContext = RuntimeEnvironment.getApplication()
        PauseButtonFeature.isActivated = true
        PauseButtonFeature.pauseExemptGroupIds = emptySet()
        PauseButtonFeature.pausesDoNotDisturb = true
    }

    @After
    fun tearDown() {
        PauseButtonFeature.resume()
        PauseButtonFeature.pauseExemptGroupIds = emptySet()
        PauseButtonFeature.pausesDoNotDisturb = true
        RuleGroups.all.toList().forEach { RuleGroups.delete(it.id) }
        PauseButtonFeature.isActivated = false
    }

    private fun group(app: String, configure: RuleGroup.() -> Unit) = RuleGroups.create {
        name = app
        appExceptions = setOf(app)
        configure()
    }

    @Test
    fun onlyEnforcementFeaturesArePausable() {
        assertTrue((GrayscaleAppsFeature as Feature) is PausableFeature)
        assertTrue((DoNotDisturbFeature as Feature) is PausableFeature)
        assertTrue((BreakDoomScrollingFeature as Feature) is PausableFeature)
        assertTrue((DisableAppsFeature as Feature) is PausableFeature)
        // Meta-features are intentionally not pausable.
        assertFalse((PauseButtonFeature as Feature) is PausableFeature)
        assertFalse((CommitmentPasswordFeature as Feature) is PausableFeature)
    }

    @Test
    fun noFeatureIsPausedWhileNotPausing() {
        // No pause is running.
        assertFalse(PauseButtonFeature.isPausing())
        assertFalse(PauseButtonFeature.isFeaturePaused(GrayscaleAppsFeature))
    }

    @Test
    fun byDefaultAPauseAffectsEveryPausableFeature() {
        PauseButtonFeature.pauseFeatures(context)
        assertTrue(PauseButtonFeature.isPausing())

        assertTrue(PauseButtonFeature.isFeaturePaused(GrayscaleAppsFeature))
        assertTrue(PauseButtonFeature.isFeaturePaused(DoNotDisturbFeature))
        assertTrue(PauseButtonFeature.isFeaturePaused(BreakDoomScrollingFeature))
        assertTrue(PauseButtonFeature.isFeaturePaused(DisableAppsFeature))
        // Non-pausable features are never reported as paused.
        assertFalse(PauseButtonFeature.isFeaturePaused(CommitmentPasswordFeature))
    }

    @Test
    fun doNotDisturbCanBeLeftOutOfAPause() {
        PauseButtonFeature.pausesDoNotDisturb = false
        PauseButtonFeature.pauseFeatures(context)
        assertFalse(PauseButtonFeature.isFeaturePaused(DoNotDisturbFeature))
        assertTrue(PauseButtonFeature.isFeaturePaused(GrayscaleAppsFeature))
    }

    @Test
    fun aPauseSuspendsTheChosenGroupsAndLeavesTheOthersRunning() {
        val paused = group("com.example.feed") { locks = true }
        val running = group("com.example.video") { locks = true; grayAfterMs = 0L }
        PauseButtonFeature.pauseExemptGroupIds = setOf(running.id)
        assertEquals(setOf("com.example.feed", "com.example.video"), Rules.lockedApps())

        PauseButtonFeature.pauseFeatures(context)
        assertTrue(paused.isPaused)
        assertFalse(running.isPaused)
        assertEquals(setOf("com.example.video"), Rules.lockedApps())
        assertEquals(Rules.LockDecision.NotCovered, Rules.lockDecision("com.example.feed"))
        assertTrue(Rules.lockDecision("com.example.video") is Rules.LockDecision.Locked)
        // the lock still has the other group to work for, the scroll break has none
        assertFalse(PauseButtonFeature.isFeaturePaused(DisableAppsFeature))
        assertFalse(PauseButtonFeature.isFeaturePaused(GrayscaleAppsFeature))
        assertTrue(PauseButtonFeature.isFeaturePaused(BreakDoomScrollingFeature))

        PauseButtonFeature.resume()
        assertEquals(setOf("com.example.feed", "com.example.video"), Rules.lockedApps())
    }
}
