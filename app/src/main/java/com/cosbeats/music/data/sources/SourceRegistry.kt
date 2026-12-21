package com.cosbeats.music.data.sources

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import androidx.core.content.edit
import com.cosbeats.music.auth.EncryptedPrefs
import com.cosbeats.music.data.TrackLog
import com.cosbeats.music.data.settings.AppSettings
import com.cosbeats.music.data.settings.AudioQuality
import com.cosbeats.music.data.settings.permits
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import java.util.UUID

/**
 * One configured source: which protocol, and whether it is switched on.
 *
 * There is no address to store any more. JioSaavn and YouTube are the only
 * sources, and both are fixed endpoints this build talks to directly.
 */
@Serializable
data class SourceConfig(
    val id: String = UUID.randomUUID().toString(),
    val kind: SourceKind,
    /** JioSaavn can be switched off; YouTube cannot. */
    val enabled: Boolean = true,
)

/**
 * The user's sources, always tried in the fixed order [SourceKind] declares:
 * JioSaavn first, then YouTube Music.
 *
 * [SourceKind.YOUTUBE] is seeded on first run and cannot be deleted, only
 * disabled — it needs no configuration, so a "remove" would delete something
 * the user could not then re-create by typing anything in, it would just be a
 * switch that hides itself.
 */
object SourceRegistry {

    private const val TAG = "CosBeats"

    private lateinit var prefs: SharedPreferences

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    /** Every configured source, enabled or not. */
    val configs = MutableStateFlow<List<SourceConfig>>(emptyList())

    /** Built instances, keyed by config id, reused until the source changes. */
    private var instances: Map<String, MusicSource> = emptyMap()

    fun init(context: Context) {
        // Same repair and degradation as AuthStore; see EncryptedPrefs.
        prefs = EncryptedPrefs.open(context, "cosbeats_sources", "cosbeats_sources_plain")

        val stored = prefs.getString(KEY_SOURCES, null)?.let(::decodeStored) ?: emptyList()
        val after = sourcesForInit(stored)

        publish(after, persist = false)
        if (after != stored) {
            prefs.edit { putString(KEY_SOURCES, json.encodeToString(ListSerializer(SourceConfig.serializer()), after)) }
        }
    }

    /**
     * Built-in seeding and one-time source migrations, kept pure for tests.
     *
     * Old addon rows and other retired kinds are dropped: [decodeStored] has
     * already rejected kinds this build no longer knows, and anything else is
     * filtered here before it can be built.
     */
    internal fun sourcesForInit(stored: List<SourceConfig>): List<SourceConfig> {
        val kept = stored.filter { it.kind in BUILT_IN_KINDS }
            .distinctBy { it.kind }
        val seeded = kept + BUILT_IN_KINDS
            .filter { kind -> kept.none { it.kind == kind } }
            .map { SourceConfig(kind = it) }

        return seeded.map { config ->
            if (!config.enabled) config.copy(enabled = true) else config
        }
    }

    /**
     * Decodes a stored source list one entry at a time rather than as a
     * single list, so one entry naming a kind this build no longer has —
     * or carrying a field this build no longer defines — is dropped without
     * taking the working rows with it.
     */
    private fun decodeStored(raw: String): List<SourceConfig> {
        val elements = runCatching { json.parseToJsonElement(raw).jsonArray }
            .getOrElse { return emptyList() }
        return elements.mapNotNull { element ->
            runCatching { json.decodeFromJsonElement(SourceConfig.serializer(), element) }
                .onFailure { TrackLog.w(TAG, "dropping unreadable stored source: ${it.message}") }
                .getOrNull()
        }
    }

    /**
     * The enabled sources, in [SourceKind.rank] order.
     *
     * The user's standing choice and nothing else. Playback starts here, so
     * disabling JioSaavn excludes it. A stream is budgeted further by
     * [activeForPlayback].
     */
    fun active(): List<MusicSource> =
        configs.value
            .filter { it.enabled }
            .sortedBy { it.kind.rank }
            .mapNotNull { instances[it.id] }

    /**
     * [active], minus the sources the ceiling on the connection in hand does
     * not pay for — see [AudioQuality.permits].
     *
     * Every path that starts or plans a *stream* asks this rather than
     * [active], so the Wi-Fi and mobile-data rungs stay two independent
     * answers to "what does this minute cost" and switching networks switches
     * between them.
     */
    fun activeForPlayback(): List<MusicSource> {
        val ceiling = AppSettings.effectiveAudioQuality
        return active().filter { ceiling.permits(it.kind) }
    }

    /**
     * Whether a stream [configId] served may still be played under the ceiling
     * in force — the same test as [activeForPlayback], asked of a stream that
     * was found earlier, under whatever ceiling applied then.
     *
     * Null or unknown is a yes: a stream that names no source is YouTube's own,
     * and YouTube is permitted on every rung.
     */
    fun permitsForPlayback(
        configId: String?,
        ceiling: AudioQuality = AppSettings.effectiveAudioQuality,
    ): Boolean {
        val kind = configId?.let { config(it)?.kind } ?: return true
        return ceiling.permits(kind)
    }

    fun instance(configId: String): MusicSource? = instances[configId]

    fun config(configId: String): SourceConfig? = configs.value.firstOrNull { it.id == configId }

    /**
     * Turns one source on or off.
     *
     * YouTube is not switchable and silently ignores a request to disable it.
     * It is the only source that can supply a home feed, radio or related
     * tracks, and nothing else holds the full catalogue — switching it off
     * doesn't even stop it being played, because a YouTube-queued track whose
     * substitutes all miss still falls back to it. A switch that cannot honour
     * its own off position is worse than no switch, so it isn't offered one.
     */
    fun setEnabled(configId: String, enabled: Boolean) {
        if (!enabled && config(configId)?.kind == SourceKind.YOUTUBE) return
        publish(configs.value.map { if (it.id == configId) it.copy(enabled = enabled) else it })
    }

    private fun publish(next: List<SourceConfig>, persist: Boolean = true) {
        configs.value = next
        // Enabled is the only thing that changes, and it changes no source's
        // endpoint, so an existing instance is safe to keep.
        val previous = instances
        instances = next.associate { config ->
            config.id to (previous[config.id] ?: build(config))
        }
        if (persist && ::prefs.isInitialized) {
            prefs.edit { putString(KEY_SOURCES, json.encodeToString(ListSerializer(SourceConfig.serializer()), next)) }
        }
    }

    private fun build(config: SourceConfig): MusicSource = when (config.kind) {
        SourceKind.JIOSAAVN -> JioSaavnSource(config)
        SourceKind.YOUTUBE -> YouTubeSource(config)
    }

    /** Implemented by sources that carry their [SourceConfig]. */
    internal interface ConfigBacked {
        val config: SourceConfig
    }

    // ── Track identity ──────────────────────────────────────────────────

    /**
     * A source-backed track's id, as it travels through the queue.
     *
     * Packed into the existing [Song.videoId][com.cosbeats.music.data.model.Song.videoId]
     * rather than added beside it: that field is the app's media id everywhere —
     * the queue, the notification, the history, the like state — and a second
     * identity field would have to be threaded through every one of them.
     */
    fun trackKey(configId: String, trackId: String) = "$PREFIX$configId$SEPARATOR$trackId"

    /** The `(configId, trackId)` inside a [trackKey], or null if this is an ordinary YouTube id. */
    fun parseTrackKey(key: String): Pair<String, String>? = SourceTrackKeys.parse(key)

    /** The playback URI for a source-backed track; [PlaybackService] resolves it at open time. */
    fun trackUri(configId: String, trackId: String): String =
        Uri.Builder()
            .scheme("cosbeats")
            .authority("source")
            .appendQueryParameter("s", configId)
            .appendQueryParameter("t", trackId)
            .build()
            .toString()

    private val BUILT_IN_KINDS = listOf(SourceKind.JIOSAAVN, SourceKind.YOUTUBE)

    private const val KEY_SOURCES = "sources"
    private const val PREFIX = "src:"
    private const val SEPARATOR = "::"
}
