package com.eminallahverdi.balance.core.data

import android.content.Context
import androidx.core.content.pm.PackageInfoCompat
import com.eminallahverdi.balance.core.common.ApplicationScope
import com.eminallahverdi.balance.core.common.IoDispatcher
import com.eminallahverdi.balance.core.datastore.InstallPreferences
import com.eminallahverdi.balance.core.datastore.UpdateRecord
import com.eminallahverdi.balance.core.model.AppEnvironment
import com.eminallahverdi.balance.core.model.WhatsNewItem
import com.eminallahverdi.balance.core.model.WhatsNewSection
import com.eminallahverdi.balance.core.model.devBuildNumber
import com.eminallahverdi.balance.core.model.isNewerRelease
import com.eminallahverdi.balance.core.model.parseWhatsNew
import com.eminallahverdi.balance.core.model.whatsNewInReleaseNotes
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** The build on this phone: Cibim by its version, Cibim Dev by its build number, which is what each is released as. */
data class InstalledVersion(val label: String, val name: String, val code: Long)

/** A release newer than this one: [label] as people see it (1.11.0, dev-96), [url] its APK, or its page. */
data class AvailableUpdate(
    val tag: String,
    val label: String,
    val url: String,
    val items: List<WhatsNewItem>,
    val publishedAtMillis: Long?,
    /** Later was tapped for this one, so Home leaves it alone. Settings still shows it. */
    val hiddenOnHome: Boolean,
)

/** What asking GitHub there and then came to. */
enum class UpdateCheck { NEWER, NEWEST, OFFLINE, NO_ANSWER }

/** What GitHub said, or why there's nothing: it couldn't be reached, or what came back wasn't an answer. */
internal sealed interface Asked<out T> {
    data class Answer<T>(val value: T) : Asked<T>
    data object Offline : Asked<Nothing>
    data object NoAnswer : Asked<Nothing>
}

/** GitHub was reached and answered with something other than what was asked for, like too many questions in an hour. */
internal class BadAnswer(code: Int) : IOException("GitHub answered $code")

internal fun <T : Any> ask(read: () -> T?): Asked<T> = try {
    read()?.let { Asked.Answer(it) } ?: Asked.NoAnswer
} catch (_: BadAnswer) {
    Asked.NoAnswer
} catch (_: IOException) {
    Asked.Offline
} catch (_: IllegalArgumentException) {
    // Not the JSON GitHub sends.
    Asked.NoAnswer
}

/**
 * Whether a newer Cibim is out, and what this one brought. GitHub is asked at most once a day by itself, when the app
 * comes to the front: no background job, and with no network nothing happens until next time. Settings can ask at any
 * time. Only GitHub's public releases list is read, which tells GitHub nothing but the phone's address.
 */
@Singleton
class AppUpdates @Inject constructor(
    @ApplicationContext private val context: Context,
    private val environment: AppEnvironment,
    private val install: InstallPreferences,
    @IoDispatcher private val io: CoroutineDispatcher,
    @ApplicationScope private val scope: CoroutineScope,
) {
    val installed: InstalledVersion by lazy {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        val code = PackageInfoCompat.getLongVersionCode(info)
        val name = info.versionName.orEmpty()
        InstalledVersion(label = if (environment == AppEnvironment.DEV) "dev-$code" else name.substringBefore('-'), name = name, code = code)
    }

    val available: Flow<AvailableUpdate?> = install.update.map { it.newerThan(installed) }

    /** When GitHub last answered, for Check for updates in Settings. */
    val checkedAtMillis: Flow<Long?> = install.update.map { it.checkedAtMillis }

    private fun UpdateRecord.newerThan(installed: InstalledVersion): AvailableUpdate? {
        val tag = tag ?: return null
        val newer = when (environment) {
            AppEnvironment.DEV -> (devBuildNumber(tag) ?: 0) > installed.code
            AppEnvironment.PROD -> isNewerRelease(tag, installed.name)
        }
        val url = url
        if (!newer || url == null) return null
        return AvailableUpdate(tag, tag.removePrefix("v"), url, whatsNewInReleaseNotes(notes), publishedAtMillis, hiddenOnHome = laterTag == tag)
    }

    /** Asks GitHub when it hasn't been asked for most of a day. Called each time the app comes to the front. */
    fun checkIfDue() {
        scope.launch {
            val last = install.update.first().checkedAtMillis
            val now = System.currentTimeMillis()
            if (last != null && now - last in 0 until CHECK_EVERY_MS) return@launch
            checkNow()
        }
    }

    /**
     * Asks GitHub now, however recently it was asked, and keeps what it says. It counts as the day's check; one that
     * doesn't get through leaves what was known, and when, as it was.
     */
    suspend fun checkNow(): UpdateCheck = when (val asked = withContext(io) { ask(::fetchNewest) }) {
        is Asked.Answer -> {
            val found = asked.value
            install.setUpdateChecked(System.currentTimeMillis(), found.tag, found.url, found.notes, found.publishedAtMillis)
            if (available.first() != null) UpdateCheck.NEWER else UpdateCheck.NEWEST
        }
        Asked.Offline -> UpdateCheck.OFFLINE
        Asked.NoAnswer -> UpdateCheck.NO_ANSWER
    }

    suspend fun later(tag: String) = install.setUpdateLater(tag)

    private data class Release(val tag: String, val url: String, val notes: String, val publishedAtMillis: Long?)

    /** Cibim's newest real release, or Cibim Dev's newest dev-N; null when there's none in what GitHub sent. */
    private fun fetchNewest(): Release? = when (environment) {
        AppEnvironment.PROD -> release(get("$API/releases/latest").jsonObject)
        AppEnvironment.DEV -> get("$API/releases?per_page=20").jsonArray.asSequence()
            .map { it.jsonObject }
            .firstOrNull { it.string("tag_name")?.startsWith("dev-") == true }
            ?.let(::release)
    }

    private fun release(json: JsonObject): Release? {
        val tag = json.string("tag_name") ?: return null
        val apk = (json["assets"] as? JsonArray).orEmpty().map { it.jsonObject }
            .firstOrNull { it.string("name")?.endsWith(".apk") == true }?.string("browser_download_url")
        val url = apk ?: json.string("html_url") ?: return null
        val published = json.string("published_at")?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }
        return Release(tag, url, json.string("body").orEmpty(), published)
    }

    private fun get(url: String) = (URL(url).openConnection() as HttpURLConnection).run {
        connectTimeout = TIMEOUT_MS
        readTimeout = TIMEOUT_MS
        setRequestProperty("Accept", "application/vnd.github+json")
        setRequestProperty("User-Agent", "Cibim")
        // A connection kept from the last check would wait out the timeout when the network has gone since.
        setRequestProperty("Connection", "close")
        try {
            if (responseCode != HttpURLConnection.HTTP_OK) throw BadAnswer(responseCode)
            Json.parseToJsonElement(inputStream.bufferedReader().use { it.readText() })
        } finally {
            disconnect()
        }
    }

    private fun JsonObject.string(key: String): String? = (this[key] as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull

    /** Everything `whats-new.txt` holds, the same file the release notes are made from. */
    private val bundled: List<WhatsNewSection> by lazy {
        runCatching { context.assets.open(WHATS_NEW_FILE).bufferedReader().use { parseWhatsNew(it.readText()) } }.getOrDefault(emptyList())
    }

    /**
     * What this build brought: its own version's lines for Cibim, the top of the file for Cibim Dev, which builds what
     * comes next. Null when there's nothing written for it.
     */
    val thisVersion: WhatsNewSection? by lazy {
        when (environment) {
            AppEnvironment.PROD -> bundled.firstOrNull { it.version == installed.label }
            AppEnvironment.DEV -> bundled.firstOrNull()
        }?.takeIf { it.items.isNotEmpty() }
    }

    /** Which list the seen mark is for: a version for Cibim, the list itself for Cibim Dev, so each new list shows once. */
    private val seenKey: String? by lazy {
        thisVersion?.let { section ->
            // From the words alone: an enum's own hash changes every time the app starts.
            if (environment == AppEnvironment.DEV) "dev:" + section.items.joinToString("\n") { "${it.kind.key}|${it.english}|${it.azerbaijani}" }.hashCode() else "v" + section.version
        }
    }

    /**
     * What's new, the first time the app opens after an update. A fresh install has nothing to compare with, so it's
     * marked seen without showing.
     */
    val pendingWhatsNew: Flow<WhatsNewSection?> = combine(install.whatsNewSeen, install.update) { seen, _ -> seen }.map { seen ->
        val key = seenKey ?: return@map null
        when {
            seen == key -> null
            isFreshInstall() -> { install.setWhatsNewSeen(key); null }
            else -> thisVersion
        }
    }

    suspend fun markWhatsNewSeen() { seenKey?.let { install.setWhatsNewSeen(it) } }

    private fun isFreshInstall(): Boolean {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        return info.firstInstallTime == info.lastUpdateTime
    }

    private companion object {
        const val API = "https://api.github.com/repos/EminAllahverdi/Balance-Manager"
        const val WHATS_NEW_FILE = "whats-new.txt"
        const val TIMEOUT_MS = 15_000
        const val CHECK_EVERY_MS = 20L * 60 * 60 * 1000
    }
}
