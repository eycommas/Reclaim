package com.flx_apps.digitaldetox.reels

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber
import java.io.File
import java.time.LocalDate
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Reels watched and time spent on reel screens, per day and app. Kept in a small JSON file of its
 * own rather than the usage database, so adding it needs no database migration and can never put
 * the screen time history at risk. Days older than [KEEP_DAYS] are dropped.
 */
object ReelsStore {
    private const val FILE = "reels_stats.json"
    private const val KEEP_DAYS = 120L
    private const val SAVE_DELAY_S = 5L

    /** One app on one day. */
    data class Entry(val count: Int, val timeMs: Long)

    private val lock = Any()
    private var file: File? = null
    // date -> package -> [count, timeMs]
    private val days = HashMap<String, HashMap<String, LongArray>>()
    // date -> reels counted in each hour of the day, all apps together; kept from 3.9.1 on
    private val hours = HashMap<String, IntArray>()
    private const val HOURS_KEY = "@hours"
    private val saver = Executors.newSingleThreadScheduledExecutor()
    private var saveScheduled = false

    /** Loads the file once. Safe to call from anywhere, as often as wanted. */
    fun init(context: Context) {
        synchronized(lock) {
            if (file != null) return
            val f = File(context.applicationContext.filesDir, FILE)
            file = f
            if (!f.exists()) return
            runCatching { add(JSONObject(f.readText())) }
                .onFailure { Timber.w(it, "Reels: could not read the stored counts") }
        }
    }

    /** Adds the days of [root], keeping the larger number where a day is here already. */
    private fun add(root: JSONObject) {
        for (date in root.keys()) {
            val apps = root.optJSONObject(date) ?: continue
            val map = days.getOrPut(date) { HashMap() }
            for (pkg in apps.keys()) {
                val a = apps.optJSONArray(pkg) ?: continue
                if (pkg == HOURS_KEY) {
                    val known = hours[date]
                    hours[date] = IntArray(24) { maxOf(a.optInt(it), known?.get(it) ?: 0) }
                    continue
                }
                val known = map[pkg]
                map[pkg] = longArrayOf(
                    maxOf(a.optLong(0), known?.get(0) ?: 0L), maxOf(a.optLong(1), known?.get(1) ?: 0L)
                )
            }
        }
    }

    /** Every day that is kept, the way the file holds them. */
    fun export(context: Context): JSONObject {
        init(context)
        return synchronized(lock) { toJson() }
    }

    /** Takes over the days [export] wrote, and writes them down right away. */
    fun merge(context: Context, exported: JSONObject) {
        init(context)
        synchronized(lock) { add(exported) }
        flush()
    }

    private fun toJson(): JSONObject = JSONObject().apply {
        days.forEach { (date, apps) ->
            put(date, JSONObject().apply {
                apps.forEach { (pkg, v) -> put(pkg, JSONArray().put(v[0]).put(v[1])) }
                hours[date]?.let { h -> put(HOURS_KEY, JSONArray().apply { h.forEach { put(it) } }) }
            })
        }
    }

    private fun today(): String = LocalDate.now().toString()

    fun increment(packageName: String) = change(packageName) {
        it[0]++
        hours.getOrPut(today()) { IntArray(24) }[java.time.LocalTime.now().hour]++
    }

    fun addTime(packageName: String, ms: Long) = change(packageName) { it[1] += ms }

    private fun change(packageName: String, block: (LongArray) -> Unit) {
        synchronized(lock) {
            val entry = days.getOrPut(today()) { HashMap() }.getOrPut(packageName) { LongArray(2) }
            block(entry)
            scheduleSave()
        }
    }

    /** Reels counted today in [packages]. */
    fun countToday(packages: Collection<String>): Int = synchronized(lock) {
        val day = days[today()] ?: return 0
        packages.sumOf { (day[it]?.get(0) ?: 0L).toInt() }
    }

    /** Reels counted today in all apps. */
    fun countToday(): Int = synchronized(lock) {
        days[today()]?.values?.sumOf { it[0].toInt() } ?: 0
    }

    /** Per app, summed over the days from [start] to [end], both included. */
    fun range(start: LocalDate, end: LocalDate): Map<String, Entry> = synchronized(lock) {
        val out = HashMap<String, LongArray>()
        var d = start
        while (!d.isAfter(end)) {
            days[d.toString()]?.forEach { (pkg, v) ->
                val acc = out.getOrPut(pkg) { LongArray(2) }
                acc[0] += v[0]; acc[1] += v[1]
            }
            d = d.plusDays(1)
        }
        out.mapValues { Entry(it.value[0].toInt(), it.value[1]) }
    }

    /** Reels counted in each hour of [date], all apps together; zeros before hours were kept. */
    fun hoursOf(date: LocalDate): IntArray = synchronized(lock) {
        hours[date.toString()]?.copyOf() ?: IntArray(24)
    }

    /** Reels counted on each day from [start] to [end], both included, all apps together. */
    fun countsByDay(start: LocalDate, end: LocalDate): List<Pair<LocalDate, Int>> = synchronized(lock) {
        val out = ArrayList<Pair<LocalDate, Int>>()
        var d = start
        while (!d.isAfter(end)) {
            out += d to (days[d.toString()]?.values?.sumOf { it[0].toInt() } ?: 0)
            d = d.plusDays(1)
        }
        out
    }

    private fun scheduleSave() {
        if (saveScheduled) return
        saveScheduled = true
        saver.schedule({ save() }, SAVE_DELAY_S, TimeUnit.SECONDS)
    }

    /** Writes everything now, for the service going away. */
    fun flush() = save()

    private fun save() {
        val json: String
        val target: File
        synchronized(lock) {
            saveScheduled = false
            target = file ?: return
            val cutoff = LocalDate.now().minusDays(KEEP_DAYS).toString()
            days.keys.filter { it < cutoff }.forEach { days.remove(it) }
            hours.keys.filter { it < cutoff }.forEach { hours.remove(it) }
            json = toJson().toString()
        }
        runCatching {
            val tmp = File(target.parentFile, "$FILE.tmp")
            tmp.writeText(json)
            if (!tmp.renameTo(target)) target.writeText(json)
        }.onFailure { Timber.w(it, "Reels: could not save the counts") }
    }
}
