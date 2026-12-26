package com.flx_apps.digitaldetox

import com.flx_apps.digitaldetox.data.ConfigBackup
import com.flx_apps.digitaldetox.data.DailyAppUsage
import com.flx_apps.digitaldetox.data.DailyDeviceStats
import com.flx_apps.digitaldetox.data.DailyGrayscaleStats
import com.flx_apps.digitaldetox.data.DailyWebsiteUsage
import com.flx_apps.digitaldetox.data.UsageBackup
import com.flx_apps.digitaldetox.updates.UpdateChecker
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/** The usage history survives the way through a settings file, and versions compare as numbers. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UsageBackupTest {
    private val day = LocalDate.of(2026, 12, 24)
    private val app = DailyAppUsage(
        rowId = DailyAppUsage.createRowId(day, "com.example.feed"), date = day,
        packageName = "com.example.feed", totalTimeMs = 3_600_000L, sessionCount = 4,
        launchCount = 9, scrollCount = 120, scrollDistancePx = 90_000, breakCount = 1, blockCount = 2
    )
    private val device = DailyDeviceStats(day, 31, IntArray(24) { it }, IntArray(24) { 24 - it })

    @Test
    fun usageComesBackOutOfTheFileAsItWentIn() {
        val usage = UsageBackup(
            apps = listOf(app), device = listOf(device),
            grayscale = listOf(DailyGrayscaleStats(day, 60_000L)),
            websites = listOf(
                DailyWebsiteUsage(DailyWebsiteUsage.createRowId(day, "x.com"), day, "x.com", 5L, 1)
            ),
            reels = JSONObject("""{"2026-12-25":{"com.instagram.android":[12,34000]}}""")
        )
        val file = ConfigBackup.read(ConfigBackup.serialize(mapOf("A_b" to 1), usage = usage.toJson()))
        assertEquals(1, file.values["A_b"])
        val restored = file.usage!!
        assertEquals(listOf(app), restored.apps)
        assertEquals(listOf(device), restored.device)
        assertEquals(usage.grayscale, restored.grayscale)
        assertEquals(usage.websites, restored.websites)
        assertEquals(12, restored.reels!!.getJSONObject("2026-12-25").getJSONArray("com.instagram.android").getInt(0))
        assertEquals(2, restored.dayCount)
    }

    @Test
    fun aFileSavedWithoutUsageHasNone() {
        assertNull(ConfigBackup.read(ConfigBackup.serialize(mapOf("A_b" to 1))).usage)
    }

    @Test
    fun aBrokenRowCostsOnlyItself() {
        val json = UsageBackup(apps = listOf(app)).toJson()
        json.getJSONArray("apps").put("nonsense")
        assertEquals(listOf(app), UsageBackup.fromJson(json).apps)
    }

    @Test
    fun versionsCompareNumberByNumber() {
        assertEquals("3.10.0", UpdateChecker.versionOf("v3.10.0-build-58"))
        assertNull(UpdateChecker.versionOf("nightly"))
        assertTrue(UpdateChecker.isNewer("3.10.0", "3.9.3"))
        assertTrue(UpdateChecker.isNewer("4.0", "3.10.1"))
        assertFalse(UpdateChecker.isNewer("3.10.0", "3.10.0"))
        assertFalse(UpdateChecker.isNewer("3.10", "3.10.0"))
        assertFalse(UpdateChecker.isNewer("3.9.9", "3.10.0"))
    }
}
