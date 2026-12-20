package com.flx_apps.digitaldetox.system_integration

import android.os.Process
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.flx_apps.digitaldetox.DetoxDroidApplication
import com.flx_apps.digitaldetox.data.DataStoreProperty
import com.flx_apps.digitaldetox.util.ShizukuUtils
import timber.log.Timber
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Holds apps back and hands them back again through the package manager's shell interface, over
 * Shizuku. [AppSuspender] greys apps out with `pm suspend`; [AppHider] makes them vanish from the
 * launcher with `pm disable-user`.
 *
 * What makes both dangerous is that the state outlives everything that created it. It survives
 * our process, a reboot, and the Shizuku session that carried the command, and nothing in the
 * system ever lifts it on its own. So the record of what is held back is persisted before the
 * command runs, never dropped because a command failed, and every path that ends the enforcement
 * tries to release; the periodic service check tries again, for the case where Shizuku was gone
 * at the time. Releasing an app that is not held back does nothing, so trying too often is free
 * and trying too rarely is not.
 *
 * @param recordKey the data store key of the persisted record
 * @param holdCommand the `pm` command that holds an app back, run as `<command> --user <id> <pkg>`
 * @param releaseCommand the `pm` command that hands it back
 */
abstract class ShellAppHolder(
    recordKey: String,
    private val holdCommand: String,
    private val releaseCommand: String,
) {
    /**
     * The packages held back and not released again. Persisted, because after a process death this
     * is the only record of what has to be handed back.
     */
    private var heldApps: Set<String> by DataStoreProperty(
        stringSetPreferencesKey(recordKey), emptySet()
    )

    val hasHeldApps: Boolean get() = heldApps.isNotEmpty()

    /** Whether a command would run right now without putting a permission dialog in front of it. */
    val isAvailable: Boolean get() = ShizukuUtils.canExecuteCommandsSilently()

    /**
     * Whether [packageName] is installed and not held back yet. Asked of the system, not of the
     * record: the record also holds apps whose command failed or that the system refused, and apps
     * someone else has released since. Skipping those would leave them open for as long as the
     * lock lasts. An app that is not installed is not a target either.
     */
    protected abstract fun isInstalledAndNotHeld(packageName: String): Boolean

    /** Apps that must never be held back, beyond DetoxDroid itself. Asked for on every hold. */
    protected abstract fun neverHeld(): Set<String>

    /** Holds back [packageNames], minus the ones already held and the ones never held. */
    fun hold(packageNames: Collection<String>) {
        val requested = packageNames.toList()
        commands.execute {
            val excluded = runCatching { neverHeld() }.getOrElse {
                // without knowing what must be spared, nothing is touched
                Timber.w(it, "Cannot tell which apps to spare, holding nothing back")
                return@execute
            }
            val targets = requested
                .filter { ShizukuUtils.isSafePackageName(it) }
                .filterNot { it == DetoxDroidApplication.appContext.packageName }
                .filterNot { it in excluded }
                .filter { isInstalledAndNotHeld(it) }
            if (targets.isEmpty()) return@execute
            if (!isAvailable) {
                Timber.w("Cannot run %s on %s, Shizuku is not available", holdCommand, targets)
                return@execute
            }
            // Recorded before the command runs and kept even if it fails: a hold we do not know
            // about is one nothing will ever undo, while a release of an app that was never held
            // costs nothing.
            heldApps = heldApps + targets
            run(holdCommand, targets)
        }
    }

    /** Releases everything this holder held back. A failure leaves the record for the next try. */
    fun releaseAll() = releaseAllExcept(emptySet())

    /**
     * Releases what this holder held back, except [keep]. Taken from the record when its turn
     * comes, so a hold still waiting ahead of it is released as well. A failure leaves the record
     * in place, so the next attempt covers it.
     */
    fun releaseAllExcept(keep: Set<String>) {
        commands.execute {
            val targets = (heldApps - keep).toList()
            if (targets.isEmpty()) return@execute
            if (!isAvailable) {
                Timber.w("Cannot run %s on %s yet, Shizuku is not available", releaseCommand, targets)
                return@execute
            }
            if (run(releaseCommand, targets)) heldApps = heldApps - targets.toSet()
        }
    }

    /**
     * Runs [command] for each of [packages] in the user DetoxDroid runs in, and waits for it.
     * Without `--user` the package manager acts on the system user, so on a secondary user every
     * command would succeed and change nothing there.
     */
    private fun run(command: String, packages: List<String>): Boolean {
        val user = Process.myUid() / PER_USER_RANGE
        val script = packages.joinToString("\n") { "$command --user $user $it" }
        val done = CountDownLatch(1)
        var succeeded = false
        ShizukuUtils.executeCommand(script) { success, output ->
            Timber.i("%s %s: success=%b %s", command, packages, success, output)
            succeeded = success
            done.countDown()
        }
        if (!done.await(COMMAND_TIMEOUT_S, TimeUnit.SECONDS)) {
            Timber.w("%s %s: no answer, going on", command, packages)
        }
        return succeeded
    }

    companion object {
        /**
         * Every command of every holder, together with the record it reads and writes, runs here
         * one after the other. Each one is a shell of its own, so two of them in flight at once
         * could finish in any order: a release overtaken by a later hold of the same app would
         * leave it held and out of the record, which is the only way back.
         */
        private val commands = Executors.newSingleThreadExecutor()

        /** How long one command may take before the next one goes ahead. */
        private const val COMMAND_TIMEOUT_S = 30L

        /** The span of uids each Android user gets; a uid divided by it is the user id. */
        private const val PER_USER_RANGE = 100_000

        /**
         * Apps no holder ever touches. After a reboot Shizuku has to be started again from its own
         * app, with wireless debugging switched on in Settings, and it is the only thing that can
         * hand a held app back: with either of them gone, nothing on the phone could undo it.
         */
        val ALWAYS_SPARED = setOf(
            "com.android.settings",
            "com.android.systemui",
            "com.miui.securitycenter",
            "moe.shizuku.privileged.api",
        )
    }
}
