package com.flx_apps.digitaldetox.updates

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.flx_apps.digitaldetox.BuildConfig
import com.flx_apps.digitaldetox.DetoxDroidApplication
import com.flx_apps.digitaldetox.R
import com.flx_apps.digitaldetox.data.DataStoreProperty
import com.flx_apps.digitaldetox.util.NotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import timber.log.Timber
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

/**
 * Asks GitHub once a day whether there is a newer release of Reclaim and says so. This is the only
 * thing in the app that uses the internet: one request for the latest release's description, with
 * nothing about the user, the phone or the installed version in it. Nothing is downloaded or
 * installed; the user is taken to the release page in the browser. Off means no request is made.
 */
object UpdateChecker {
    const val RELEASES_PAGE = "https://github.com/eycommas/Reclaim/releases/latest"
    private const val LATEST_RELEASE = "https://api.github.com/repos/eycommas/Reclaim/releases/latest"
    private const val WORK_NAME = "update_check"
    private const val NOTIFICATION_ID = 103
    private const val TIMEOUT_MS = 15_000

    /** More than a release description ever is; anything longer is not one. */
    private const val MAX_CHARS = 512 * 1024

    private var storedEnabled: Boolean by DataStoreProperty(
        booleanPreferencesKey("updates_enabled"), true
    )

    /** The version of the latest release, as of the last answer. */
    private var knownVersion: String by DataStoreProperty(
        stringPreferencesKey("updates_knownVersion"), ""
    )

    /** The version the user has been notified about, so each is announced once. */
    private var notifiedVersion: String by DataStoreProperty(
        stringPreferencesKey("updates_notifiedVersion"), ""
    )

    private val _enabled = MutableStateFlow(storedEnabled)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    private val _available = MutableStateFlow(newerThanThis(knownVersion))

    /** The version that can be updated to, or null when this is the latest as far as is known. */
    val available: StateFlow<String?> = _available.asStateFlow()

    sealed interface Result {
        data object UpToDate : Result
        data class Available(val version: String) : Result
        data object Failed : Result
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        storedEnabled = enabled
        _enabled.value = enabled
        schedule(context)
    }

    /** Arms the daily check, or cancels it while checking is switched off. */
    fun schedule(context: Context) {
        val workManager = WorkManager.getInstance(context)
        if (!_enabled.value) {
            workManager.cancelUniqueWork(WORK_NAME)
            return
        }
        val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(1, TimeUnit.DAYS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        workManager.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    /** Asks now. */
    suspend fun check(): Result = withContext(Dispatchers.IO) {
        val version = runCatching { versionOf(JSONObject(fetch()).getString("tag_name")) }
            .onFailure { Timber.w(it, "Could not ask for the latest release") }
            .getOrNull() ?: return@withContext Result.Failed
        knownVersion = version
        val newer = newerThanThis(version)
        _available.value = newer
        if (newer == null) Result.UpToDate else Result.Available(newer)
    }

    private fun fetch(): String {
        val connection = URL(LATEST_RELEASE).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.useCaches = false
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            // GitHub wants one, and the default would name the phone's model and Android version
            connection.setRequestProperty("User-Agent", "Reclaim")
            kotlin.check(connection.responseCode == HttpURLConnection.HTTP_OK) {
                "GitHub answered ${connection.responseCode}"
            }
            return connection.inputStream.bufferedReader().use { reader ->
                val text = StringBuilder()
                val buffer = CharArray(8 * 1024)
                while (true) {
                    val read = reader.read(buffer)
                    if (read < 0) break
                    text.appendRange(buffer, 0, read)
                    kotlin.check(text.length <= MAX_CHARS) { "the answer is too long" }
                }
                text.toString()
            }
        } finally {
            connection.disconnect()
        }
    }

    /** The version in a release tag: "3.10.0" for "v3.10.0-build-58", or null without one. */
    internal fun versionOf(tag: String): String? = Regex("""\d+(\.\d+)+""").find(tag)?.value

    /** Whether [version] comes after [other], compared number by number ("3.10.0" after "3.9.3"). */
    internal fun isNewer(version: String, other: String): Boolean {
        val a = version.split(".").map { it.toIntOrNull() ?: 0 }
        val b = other.split(".").map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(a.size, b.size)) {
            val difference = a.getOrElse(i) { 0 } - b.getOrElse(i) { 0 }
            if (difference != 0) return difference > 0
        }
        return false
    }

    private fun newerThanThis(version: String): String? =
        version.takeIf { it.isNotEmpty() && isNewer(it, BuildConfig.VERSION_NAME) }

    /** Announces [version], once. */
    @SuppressLint("MissingPermission") // guarded by areNotificationsEnabled() and runCatching
    internal fun notifyOnce(context: Context, version: String) {
        if (version == notifiedVersion || !NotificationHelper.areNotificationsEnabled(context)) return
        val open = PendingIntent.getActivity(
            context, 0, Intent(Intent.ACTION_VIEW, Uri.parse(RELEASES_PAGE)),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification =
            NotificationCompat.Builder(context, DetoxDroidApplication.UPDATE_CHANNEL_ID)
                .setContentTitle(context.getString(R.string.updates_notification_title, version))
                .setContentText(context.getString(R.string.updates_notification_message))
                .setSmallIcon(R.drawable.ic_pause)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setAutoCancel(true)
                .setContentIntent(open)
                .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
            notifiedVersion = version
        }.onFailure { Timber.w(it, "Could not announce version %s", version) }
    }
}
