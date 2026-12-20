// Ported from Curbox (https://github.com/curbox-app/curbox-android), GPL-3.0-or-later.
// Copyright the Curbox contributors. Modified for Reclaim: org.json instead of Gson.
package com.flx_apps.digitaldetox.uihider

import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

/**
 * Persistent key/value cache for UIHider scripts. Reads come from an in-memory map (so scripts can
 * cache expensive results and read them back instantly on later runs); writes update memory
 * immediately and are flushed to a JSON file on a short debounce so disk I/O never blocks a run.
 *
 * Values are namespaced per script id and limited to JSON-friendly script values
 * (number, string, boolean, list, null). Survives process restarts.
 */
class ScriptStore(private val file: File) {

    private val lock = Any()
    private val data: HashMap<String, HashMap<String, Any?>> = load()

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var flushJob: Job? = null

    private fun load(): HashMap<String, HashMap<String, Any?>> {
        if (!file.exists()) return HashMap()
        return try {
            val root = JSONObject(file.readText())
            val out = HashMap<String, HashMap<String, Any?>>()
            for (scriptId in root.keys()) {
                val entries = root.getJSONObject(scriptId)
                val map = HashMap<String, Any?>()
                for (key in entries.keys()) map[key] = fromJson(entries.get(key))
                out[scriptId] = map
            }
            out
        } catch (_: Exception) {
            HashMap()
        }
    }

    fun get(scriptId: String, key: String): Any? = synchronized(lock) { data[scriptId]?.get(key) }

    fun has(scriptId: String, key: String): Boolean =
        synchronized(lock) { data[scriptId]?.containsKey(key) == true }

    fun put(scriptId: String, key: String, value: Any?) {
        synchronized(lock) { data.getOrPut(scriptId) { HashMap() }[key] = value }
        scheduleFlush()
    }

    fun remove(scriptId: String, key: String) {
        synchronized(lock) { data[scriptId]?.remove(key) }
        scheduleFlush()
    }

    private fun scheduleFlush() {
        flushJob?.cancel()
        flushJob = scope.launch {
            delay(1000)
            flushNow()
        }
    }

    fun flushNow() {
        val json = synchronized(lock) {
            JSONObject().apply {
                data.forEach { (scriptId, entries) ->
                    put(scriptId, JSONObject().apply { entries.forEach { (k, v) -> put(k, toJson(v)) } })
                }
            }.toString()
        }
        try {
            file.parentFile?.mkdirs()
            file.writeText(json)
        } catch (_: Exception) {}
    }

    /** Flush any pending writes and stop the background scope. Call when the service is destroyed. */
    fun close() {
        flushJob?.cancel()
        flushNow()
        scope.cancel()
    }

    /** Script values out of JSON: numbers come back as Double, as the script language uses them. */
    private fun fromJson(v: Any?): Any? = when (v) {
        null, JSONObject.NULL -> null
        is JSONArray -> (0 until v.length()).map { fromJson(v.get(it)) }
        is Number -> v.toDouble()
        else -> v
    }

    private fun toJson(v: Any?): Any = when (v) {
        null -> JSONObject.NULL
        is List<*> -> JSONArray().apply { v.forEach { put(toJson(it)) } }
        else -> v
    }
}
