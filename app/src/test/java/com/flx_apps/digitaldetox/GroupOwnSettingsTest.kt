package com.flx_apps.digitaldetox

import com.flx_apps.digitaldetox.features.DisableAppsFeature
import com.flx_apps.digitaldetox.features.DisableAppsMode
import com.flx_apps.digitaldetox.features.DoomScrollingSensitivity
import com.flx_apps.digitaldetox.rules.BudgetPeriod
import com.flx_apps.digitaldetox.rules.BudgetWindow
import com.flx_apps.digitaldetox.rules.GroupBudgets
import com.flx_apps.digitaldetox.rules.RuleGroup
import com.flx_apps.digitaldetox.rules.RuleGroups
import com.flx_apps.digitaldetox.rules.Rules
import com.flx_apps.digitaldetox.util.RulesClock
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Each group carries its own settings for the steps, and where several cover an app the strictest
 * holds. A new group's budget starts from what its apps were used today.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GroupOwnSettingsTest {
    private val feed = "com.example.feed"
    private val video = "com.example.video"
    private val minute = 60_000L

    @Before
    fun setUp() {
        DetoxDroidApplication.appContext = RuntimeEnvironment.getApplication()
        DisableAppsFeature.operationMode = DisableAppsMode.BLOCK
    }

    @After
    fun tearDown() {
        GroupBudgets.stopAll()
        RuleGroups.all.toList().forEach { RuleGroups.delete(it.id) }
        DisableAppsFeature.operationMode = DisableAppsMode.BLOCK
    }

    private fun group(vararg apps: String, configure: RuleGroup.() -> Unit) = RuleGroups.create {
        appExceptions = apps.toSet()
        configure()
    }

    @Test
    fun eachAppIsHeldBackTheWayItsGroupSays() {
        group(feed) { locks = true; lockMode = DisableAppsMode.HIDE }
        group(video) { locks = true; lockMode = DisableAppsMode.BLOCK }
        assertEquals(
            mapOf(feed to DisableAppsMode.HIDE, video to DisableAppsMode.BLOCK), Rules.lockedModes()
        )
    }

    @Test
    fun theStrictestModeWinsWhereGroupsOverlap() {
        group(feed) { locks = true; lockMode = DisableAppsMode.SUSPEND }
        group(feed, video) { locks = true; lockMode = DisableAppsMode.BLOCK }
        assertEquals(DisableAppsMode.SUSPEND, Rules.lockedModes()[feed])
        assertEquals(DisableAppsMode.BLOCK, Rules.lockedModes()[video])
    }

    @Test
    fun aGroupKeepsItsSettingsWhenTheDefaultsChange() {
        val old = group(feed) { locks = true }
        DisableAppsFeature.operationMode = DisableAppsMode.HIDE
        val new = group(video) { locks = true }
        assertEquals(DisableAppsMode.BLOCK, old.lockMode)
        assertEquals(DisableAppsMode.HIDE, new.lockMode)
    }

    @Test
    fun scrollBreaksTakeTheStrictestOfTheCoveringGroups() {
        group(feed) {
            scrollBreakAfterMs = 5 * minute
            scrollBreak.cooldownTime = 30 * minute
            scrollBreak.detectionSensitivity = DoomScrollingSensitivity.RELAXED
        }
        group(feed, video) {
            scrollBreakAfterMs = 3 * minute
            scrollBreak.cooldownTime = 10 * minute
            scrollBreak.detectionSensitivity = DoomScrollingSensitivity.STRICT
        }
        val both = Rules.scrollBreak(feed)!!
        assertEquals(3 * minute, both.afterMs)
        assertEquals(30 * minute, both.cooldownMs)
        assertEquals(DoomScrollingSensitivity.STRICT, both.sensitivity)
        assertEquals(10 * minute, Rules.scrollBreak(video)!!.cooldownMs)
    }

    private fun windowOf(group: RuleGroup) =
        BudgetWindow.startOf(group.scheduleRules, group.budgetPeriod, RulesClock.now())

    @Test
    fun aNewGroupTakesOverTodaysUseOnce() {
        val group = group(feed) { budgetMs = 30 * minute; locks = true }
        assertTrue(GroupBudgets.needsSeeding(group))
        assertEquals(true, GroupBudgets.seed(group, 45 * minute, windowOf(group)))
        assertFalse(GroupBudgets.needsSeeding(group))
        assertTrue(GroupBudgets.isExhausted(group))
        assertTrue(feed in Rules.lockedApps())
    }

    @Test
    fun theRecordNeverLowersWhatTheGroupCounted() {
        val group = group(feed) { budgetMs = 60 * minute }
        GroupBudgets.seed(group, 40 * minute, windowOf(group))
        group.appExceptions = setOf(video)
        assertTrue(GroupBudgets.needsSeeding(group))
        assertEquals(false, GroupBudgets.seed(group, 5 * minute, windowOf(group)))
        assertEquals(40 * minute, GroupBudgets.usedMs(group))
    }

    @Test
    fun aRecordOfAnotherWindowIsNotTaken() {
        val group = group(feed) { budgetMs = 60 * minute }
        assertNull(GroupBudgets.seed(group, 40 * minute, windowOf(group).minusDays(1)))
        assertTrue(GroupBudgets.needsSeeding(group))
        group.budgetPeriod = BudgetPeriod.HOUR
        assertTrue(GroupBudgets.needsSeeding(group))
    }

    @Test
    fun aGroupWithoutABudgetHasNothingToSeed() {
        assertFalse(GroupBudgets.needsSeeding(group(feed) { locks = true }))
    }
}
