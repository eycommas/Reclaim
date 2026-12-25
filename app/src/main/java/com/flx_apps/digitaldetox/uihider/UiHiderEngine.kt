// Ported from Curbox (https://github.com/curbox-app/curbox-android), GPL-3.0-or-later.
// Copyright the Curbox contributors. Modified for Reclaim.
package com.flx_apps.digitaldetox.uihider

import android.accessibilityservice.AccessibilityService
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import com.flx_apps.digitaldetox.rules.RuleGroup
import com.flx_apps.digitaldetox.rules.RuleGroups
import com.flx_apps.digitaldetox.uihider.script.Budget
import com.flx_apps.digitaldetox.uihider.script.Interpreter
import com.flx_apps.digitaldetox.uihider.script.Parser
import com.flx_apps.digitaldetox.uihider.script.ScriptError
import com.flx_apps.digitaldetox.uihider.script.Stmt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import timber.log.Timber
import java.io.File

/**
 * Curbox's UI hider, run by Reclaim's accessibility service. Each script is bound to an app and
 * runs only while that app is in front: it reads the app's view tree and covers parts of the
 * screen, or presses back or home.
 *
 * A rule runs for an app only while a group that covers the app and has "hide parts of apps"
 * switched on counts ([RuleGroup.hidesParts]), and only if the rule itself is on in the UI hider's
 * settings.
 *
 * Two changes from Curbox, both for battery: the service asks for window content events only while
 * an app with an enabled script is in front ([wantsContentEvents]), and a script runs at most every
 * [MIN_RUN_INTERVAL_MS] (Curbox: 80 ms), with fewer settle retries after a window change. Every run
 * is sandboxed by a [Budget] and a try/catch, so a broken script cannot take the service down.
 */
class UiHiderEngine {
    companion object {
        private const val MIN_RUN_INTERVAL_MS = 250L
        private val SETTLE_RETRY_DELAYS_MS = longArrayOf(300L, 1_200L)
    }

    private var service: AccessibilityService? = null
    private var overlay: UiHiderOverlayManager? = null
    private var store: ScriptStore? = null
    private var scope: CoroutineScope? = null
    private var configJob: Job? = null
    private var settleRetryJob: Job? = null

    private var screenMap: Map<String, Any?> = emptyMap()

    @Volatile private var active = false
    @Volatile private var scriptsByPackage: Map<String, List<CompiledScript>> = emptyMap()
    @Volatile private var lastCommands: List<DrawCommand> = emptyList()
    private var lastPackage = ""
    private var lastRunAt = 0L

    private class CompiledScript(val id: String, val program: List<Stmt>)

    private data class EventContext(
        val type: String, val packageName: String, val text: String?, val className: String?
    )

    /** Whether window content events are worth asking for while [packageName] is in front. */
    fun wantsContentEvents(packageName: String?): Boolean =
        active && packageName != null && scriptsFor(packageName).isNotEmpty()

    /** The rules for [packageName] that a group covering it, and counting right now, has on. */
    private fun scriptsFor(packageName: String): List<CompiledScript> {
        val scripts = scriptsByPackage[packageName]
        if (scripts.isNullOrEmpty()) return emptyList()
        val on = runCatching {
            RuleGroups.active().filter { it.hidesParts && it.appliesTo(packageName) }
                .flatMapTo(HashSet()) { it.uiHiderRules }
        }.getOrDefault(emptySet<String>())
        return scripts.filter { it.id in on }
    }

    /**
     * The groups that count have changed while [packageName] stays in front: a pause, a schedule,
     * an edit. What is covered on the screen is brought in line, no event says so.
     */
    fun onGroupsRejudged(packageName: String) {
        if (service == null || !active) return
        val scripts = scriptsFor(packageName)
        if (scripts.isEmpty()) {
            settleRetryJob?.cancel()
            if (lastCommands.isNotEmpty()) clearOverlays()
            return
        }
        scheduleSettleRetries(
            packageName, EventContext("window_state", packageName, text = null, className = null)
        )
    }

    fun setup(service: AccessibilityService) {
        this.service = service
        overlay = UiHiderOverlayManager(service)
        if (store == null) store = ScriptStore(File(service.filesDir, "uihider_store.json"))
        val metrics = service.resources.displayMetrics
        screenMap = mapOf(
            "width" to metrics.widthPixels.toDouble(), "height" to metrics.heightPixels.toDouble()
        )
        scope?.cancel()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default).also { s ->
            configJob = s.launch {
                // the rules themselves, and which of them any group has on
                combine(UiHiderSettings.config, RuleGroups.changes) { config, _ ->
                    config to RuleGroups.all.flatMapTo(HashSet()) { it.uiHiderRules }
                }.distinctUntilChanged().collect { (config, used) -> recompile(config, used) }
            }
        }
    }

    fun shutdown() {
        settleRetryJob?.cancel()
        configJob?.cancel()
        scope?.cancel()
        scope = null
        clearOverlays()
        store?.close()
        store = null
        service = null
    }

    private fun recompile(config: UiHiderConfig, usedIds: Set<String>) {
        val map = HashMap<String, MutableList<CompiledScript>>()
        // the groups are the switch now ([RuleGroup.uiHiderRules]); config.isActive is not used
        run {
            for (script in DEFAULT_UIHIDER_SCRIPTS + config.scripts) {
                if (script.id !in usedIds || script.packageName.isBlank() || script.source.isBlank()) continue
                try {
                    map.getOrPut(script.packageName) { ArrayList() }
                        .add(CompiledScript(script.id.ifEmpty { script.packageName }, Parser.parse(script.source)))
                } catch (e: ScriptError) {
                    Timber.w("UiHider: compile error in '%s': %s", script.label, e.message)
                }
            }
        }
        scriptsByPackage = map
        active = map.isNotEmpty()
        if (!active) {
            settleRetryJob?.cancel()
            clearOverlays()
        }
    }

    /** Called by the service for every event it receives, before anything else looks at it. */
    fun onEvent(event: AccessibilityEvent) {
        val service = service ?: return
        if (!active) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == service.packageName) return
        if (scriptsByPackage[pkg].isNullOrEmpty()) {
            if (lastPackage != pkg) {
                settleRetryJob?.cancel()
                clearOverlays()
                lastPackage = pkg
            }
            return
        }
        val packageChanged = lastPackage != pkg
        lastPackage = pkg
        val now = SystemClock.uptimeMillis()
        val isWindowChange = event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        if (!isWindowChange && now - lastRunAt < MIN_RUN_INTERVAL_MS) return
        lastRunAt = now
        // looked at after the throttle: no group has a rule on for the app right now
        val scripts = scriptsFor(pkg)
        if (scripts.isEmpty()) {
            if (lastCommands.isNotEmpty()) clearOverlays()
            return
        }
        val context = EventContext(
            type = eventTypeName(event.eventType),
            packageName = pkg,
            text = event.text.joinToString(" ").takeIf { it.isNotEmpty() },
            className = event.className?.toString()
        )
        runScripts(pkg, scripts, context)
        if (packageChanged || isWindowChange) scheduleSettleRetries(pkg, context)
    }

    @Synchronized
    private fun runScripts(pkg: String, scripts: List<CompiledScript>, event: EventContext) {
        val service = service ?: return
        val store = store ?: return
        val root = runCatching { service.rootInActiveWindow }.getOrNull() ?: return
        try {
            if (root.packageName?.toString() != pkg) return
            val commands = ArrayList<DrawCommand>()
            val globals = mapOf(
                "app" to event.packageName,
                "screen" to screenMap,
                "event" to mapOf(
                    "type" to event.type, "package" to event.packageName,
                    "text" to event.text, "class" to event.className
                )
            )
            for (compiled in scripts) {
                val budget = Budget()
                val runtime = UiHiderRuntime(service, root, budget, globals, compiled.id, store)
                try {
                    Interpreter(runtime, budget).run(compiled.program)
                    for (cmd in runtime.drawCommands) {
                        commands.add(cmd.copy(key = "${compiled.id}::${cmd.key}"))
                    }
                } catch (e: ScriptError) {
                    Timber.w("UiHider: runtime error in '%s': %s", compiled.id, e.message)
                } finally {
                    if (runtime.output.isNotEmpty()) {
                        Timber.i("UiHider [%s] %s", compiled.id, runtime.output.toString().trimEnd())
                    }
                    runtime.finish()
                }
            }
            if (commands != lastCommands) {
                overlay?.apply(commands)
                lastCommands = commands
            }
        } catch (t: Throwable) {
            Timber.e(t, "UiHider: error running scripts for %s", pkg)
        } finally {
            @Suppress("DEPRECATION") root.recycle()
        }
    }

    private fun scheduleSettleRetries(pkg: String, event: EventContext) {
        settleRetryJob?.cancel()
        settleRetryJob = scope?.launch {
            for (delayMs in SETTLE_RETRY_DELAYS_MS) {
                delay(delayMs)
                if (!active) return@launch
                val scripts = scriptsFor(pkg).ifEmpty { return@launch }
                runScripts(pkg, scripts, event)
            }
        }
    }

    private fun clearOverlays() {
        overlay?.clearAll()
        lastCommands = emptyList()
    }

    private fun eventTypeName(type: Int): String = when (type) {
        AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> "window_state"
        AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> "content"
        AccessibilityEvent.TYPE_VIEW_SCROLLED -> "scrolled"
        AccessibilityEvent.TYPE_VIEW_CLICKED -> "clicked"
        AccessibilityEvent.TYPE_VIEW_SELECTED -> "selected"
        else -> "other"
    }
}
