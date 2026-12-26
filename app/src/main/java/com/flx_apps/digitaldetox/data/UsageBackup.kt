package com.flx_apps.digitaldetox.data

import com.flx_apps.digitaldetox.reels.ReelsStore
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * The usage history in the shape a settings file carries it in, when the user asks for that: screen
 * time, launches, scrolling, breaks and blocks per app and day, unlocks, gray time, the time on
 * websites where it is counted, and the reels. Rows are plain arrays, since there are thousands.
 *
 * Restoring adds to what is there. Where both have a day, the larger number of each stays: a day
 * the phone recorded in part (the day of a reinstall) is completed, and restoring the same file
 * twice changes nothing.
 */
class UsageBackup(
    val apps: List<DailyAppUsage> = emptyList(),
    val device: List<DailyDeviceStats> = emptyList(),
    val grayscale: List<DailyGrayscaleStats> = emptyList(),
    val selfMeasured: List<SelfMeasuredAppUsage> = emptyList(),
    val websites: List<DailyWebsiteUsage> = emptyList(),
    /** As [ReelsStore] writes its file, or null without any. */
    val reels: JSONObject? = null,
) {
    /** How many days have anything in them, for the user to see before restoring. */
    val dayCount: Int
        get() = buildSet {
            apps.forEach { add(it.date) }
            device.forEach { add(it.date) }
            selfMeasured.forEach { add(it.date) }
            websites.forEach { add(it.date) }
            reels?.keys()?.forEach { key -> dateOrNull(key)?.let { add(it) } }
        }.size

    fun toJson(): JSONObject = JSONObject()
        .put("apps", rows(apps) {
            listOf(
                it.date, it.packageName, it.totalTimeMs, it.sessionCount, it.launchCount,
                it.scrollCount, it.scrollDistancePx, it.breakCount, it.blockCount
            )
        })
        .put("device", rows(device) {
            listOf(it.date, it.unlockCount, ints(it.unlockHourBuckets), ints(it.launchHourBuckets))
        })
        .put("grayscale", rows(grayscale) { listOf(it.date, it.grayscaleTimeMs) })
        .put("selfMeasured", rows(selfMeasured) {
            listOf(it.date, it.packageName, it.foregroundTimeMs, it.launchCount)
        })
        .put("websites", rows(websites) { listOf(it.date, it.site, it.timeMs, it.visitCount) })
        .apply { reels?.let { put("reels", it) } }

    companion object {
        /** Reads what [toJson] wrote. A row that makes no sense is left out, not the whole file. */
        fun fromJson(json: JSONObject): UsageBackup = UsageBackup(
            apps = read(json, "apps") { row, date ->
                val pkg = row.getString(1)
                DailyAppUsage(
                    rowId = DailyAppUsage.createRowId(date, pkg), date = date, packageName = pkg,
                    totalTimeMs = row.getLong(2), sessionCount = row.getInt(3),
                    launchCount = row.getInt(4), scrollCount = row.getInt(5),
                    scrollDistancePx = row.getInt(6), breakCount = row.getInt(7),
                    blockCount = row.getInt(8)
                )
            },
            device = read(json, "device") { row, date ->
                DailyDeviceStats(date, row.getInt(1), hours(row, 2), hours(row, 3))
            },
            grayscale = read(json, "grayscale") { row, date ->
                DailyGrayscaleStats(date, row.getLong(1))
            },
            selfMeasured = read(json, "selfMeasured") { row, date ->
                val pkg = row.getString(1)
                SelfMeasuredAppUsage(
                    rowId = SelfMeasuredAppUsage.createRowId(date, pkg), date = date,
                    packageName = pkg, foregroundTimeMs = row.getLong(2), launchCount = row.getInt(3)
                )
            },
            websites = read(json, "websites") { row, date ->
                val site = row.getString(1)
                DailyWebsiteUsage(
                    rowId = DailyWebsiteUsage.createRowId(date, site), date = date, site = site,
                    timeMs = row.getLong(2), visitCount = row.getInt(3)
                )
            },
            reels = json.optJSONObject("reels"),
        )

        private fun <T> rows(items: List<T>, columns: (T) -> List<Any>): JSONArray =
            JSONArray().apply {
                items.forEach { item ->
                    put(JSONArray().apply {
                        columns(item).forEach { put(if (it is LocalDate) it.toString() else it) }
                    })
                }
            }

        private fun <T> read(
            json: JSONObject, name: String, item: (JSONArray, LocalDate) -> T
        ): List<T> {
            val rows = json.optJSONArray(name) ?: return emptyList()
            return (0 until rows.length()).mapNotNull { index ->
                runCatching {
                    val row = rows.getJSONArray(index)
                    item(row, LocalDate.parse(row.getString(0)))
                }.getOrNull()
            }
        }

        private fun ints(values: IntArray) = JSONArray().apply { values.forEach { put(it) } }

        private fun hours(row: JSONArray, index: Int): IntArray {
            val hours = row.getJSONArray(index)
            return IntArray(24) { hours.optInt(it) }
        }

        private fun dateOrNull(text: String): LocalDate? =
            runCatching { LocalDate.parse(text) }.getOrNull()
    }
}
