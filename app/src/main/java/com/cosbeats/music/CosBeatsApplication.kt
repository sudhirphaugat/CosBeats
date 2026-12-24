package com.cosbeats.music

import android.app.Application
import androidx.annotation.OptIn
import androidx.compose.ui.ComposeUiFlags
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.core.content.edit
import androidx.media3.common.util.UnstableApi
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import com.cosbeats.music.auth.AuthStore
import com.cosbeats.music.data.DebugLog
import com.cosbeats.music.data.lyrics.LyricsTranslation
import androidx.appcompat.app.AppCompatDelegate
import com.cosbeats.music.ui.player.AndroidPlayerHost
import com.cosbeats.music.ui.player.PlayerPlatform
import com.cosbeats.music.data.smb.SmbCoverFetcher
import com.cosbeats.music.data.webdav.WebDavCoilAuth
import com.cosbeats.music.playback.AudioCache
import com.cosbeats.music.playback.Downloads
import com.cosbeats.music.playback.LastPlayed
import com.cosbeats.music.playback.BoundedContextPersistence
import com.cosbeats.music.playback.OriginalVersion
import com.cosbeats.music.playback.WrongTrackVotes
import com.cosbeats.music.data.innertube.Innertube
import com.cosbeats.music.data.innertube.AndroidStreamHooks
import com.cosbeats.music.data.history.RecentHistoryStore
import com.cosbeats.music.data.remote.artist.ArtistInfoCache
import com.cosbeats.music.data.remote.artist.ArtistTopSongsCache
import com.cosbeats.music.data.discovery.CuratedDiscoveryStore
import com.cosbeats.music.data.discovery.MoodStationsStore
import com.cosbeats.music.data.discovery.SurpriseMeStore
import com.cosbeats.music.data.settings.AppSettings
import com.cosbeats.music.data.settings.SearchHistory
import com.cosbeats.music.data.sources.SourceRegistry
import com.cosbeats.music.data.stats.ArtistFacts
import com.cosbeats.music.data.stats.ListeningStats
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.concurrent.thread

class CosBeatsApplication : Application(), SingletonImageLoader.Factory {

    @OptIn(UnstableApi::class)
    @kotlin.OptIn(ExperimentalComposeUiApi::class)
    override fun onCreate() {
        super.onCreate()
        // The player is drawn by the shared UI module; this is what it reads
        // underneath — settings, the Canvas decoder, and the audio outputs.
        AndroidStreamHooks.installEarly()
        PlayerPlatform.install(AndroidPlayerHost(this))
        com.cosbeats.music.ui.AppUi.install(com.cosbeats.music.ui.AndroidAppUiHost)
        // The shared data layer (lyrics, the YouTube Music client) logs to
        // logcat on debug builds only, as the app's own DebugLog always has.
        if (BuildConfig.DEBUG) {
            DebugLog.sink = DebugLog.Sink { level, tag, message, error ->
                when (level) {
                    'D' -> android.util.Log.d(tag, message, error)
                    'I' -> android.util.Log.i(tag, message, error)
                    'W' -> android.util.Log.w(tag, message, error)
                    else -> android.util.Log.e(tag, message, error)
                }
            }
        } else {
            // R8 strips android.util.Log from a release build (proguard-rules.pro);
            // this stops Media3 composing the lines it would have handed it.
            androidx.media3.common.util.Log.setLogLevel(androidx.media3.common.util.Log.LOG_LEVEL_OFF)
            // java.util.logging reaches logcat without android.util.Log, through
            // the handler Android installs on its root logger.
            java.util.logging.LogManager.getLogManager().reset()
            java.util.logging.Logger.getLogger("").level = java.util.logging.Level.OFF
        }
        // Compose re-votes the window's frame rate from dispatchDraw on every
        // frame (API 35+), and Samsung's View logs each vote together with a
        // stack walk of its caller: measured on an S22, 8,000 lines in two
        // minutes, two stack traces built on the main thread per frame. The app
        // asks for its refresh rate itself (MainActivity.applyPerformanceMode),
        // so those votes buy nothing — and they kept resetting that request.
        ComposeUiFlags.isAdaptiveRefreshRateEnabled = false
        // The per-app language picker, which YouTube Music's `hl` follows.
        // Full tag (zh-Hant / zh-Hans preserved); Innertube maps to hl/gl.
        Innertube.appLanguage = { AppCompatDelegate.getApplicationLocales().get(0)?.toLanguageTag() }
        migrateScriptOnlyAppLocale()
        LyricsTranslation.cacheDir = cacheDir
        // Credential storage for network shares and optional integrations.
        val authStore = AuthStore(this)
        // Opened off the main thread, alongside everything below: none of these
        // reads a setting or a credential, and between them they are the slowest
        // opens at startup — SourceRegistry's encrypted store most of all.
        // Started only once [AuthStore] exists, because both encrypted stores
        // share one keystore master key and a first launch must not have two
        // threads racing to create it. Joined before onCreate returns, so
        // nothing that runs after startup can see any of them half open.
        val backgroundInit = thread(name = "startup-init") {
            SourceRegistry.init(this)
            AndroidStreamHooks.initInnerTubeX(this)
        }
        AppSettings.init(this, authStore)
        com.cosbeats.music.data.profile.UserProfile.init(this)
        com.cosbeats.music.data.importing.ImportManager.init(this)
        RecentHistoryStore.init(this)
        ArtistInfoCache.init(this)
        ArtistTopSongsCache.init(this)
        CuratedDiscoveryStore.init(this)
        SurpriseMeStore.init(this)
        MoodStationsStore.init(this)
        removeRetiredAutomixArtifacts()
        removeRetiredDownloadArtifacts()
        // Before anything resolves a track: an addon with `checkValidLossless`
        // is gated on this, and the gate reads "no" until it has looked.
        com.cosbeats.music.playback.audio.LosslessOutput.init(this)
        SearchHistory.init(this)
        LastPlayed.init(this)
        BoundedContextPersistence.init(this)
        // Which tracks the listener has reverted to YouTube's own upload. Read
        // by [Song.toMediaItem], so it has to be open before the restart
        // snapshot below is turned back into queue items.
        OriginalVersion.init(this)
        WrongTrackVotes.init(this)
        // The device's own listening record. Opened here rather than in
        // PlaybackService because the Replay page reads it from the UI side and
        // both live in this process — one owner, one directory.
        ListeningStats.init(this)
        // After AppSettings, whose switch decides whether half of it runs.
        ArtistFacts.init(this)
        // One cache directory can only be opened once per process, and
        // PlaybackService shares this one — so it's opened here, not there.
        AudioCache.init(this)
        // After AudioCache so saved downloads can be verified against the
        // cache and any interrupted partial entry cleaned up.
        Downloads.init(this)
        // A sideloaded update is just a new APK over the old one, so app data —
        // including whatever the old build left in the image cache — survives
        // it untouched. The image cache is deliberately *not* wiped here: it
        // holds encoded covers whose format does not change between builds, and
        // clearing it on every versionCode bump is why every update opened on a
        // screen of slow-loading artwork. Canvas bytes are the opposite case:
        // they are decoded video, and a codec/format change between builds can
        // poison a span, so those are still dropped once per update.
        //
        // The song cache is deliberately *not* wiped here either. It is the
        // Cached songs folder and what plays offline, and clearing it on every
        // update is what made the whole folder disappear overnight whenever a
        // new build was installed. A build that really does change its keys or
        // its bytes says so through AudioCache's own cache format instead.
        backgroundInit.join()
    }

    /**
     * Coil's own transport, separate from [Http][com.cosbeats.music.data.Http]'s
     * playback-tuned client.
     *
     * Wikimedia (which serves signature art) answers generic clients with
     * HTTP 403 under its User-Agent policy, so every image request carries an
     * identifying agent. Anything else falls through to Coil's own fetchers.
     */
    private val coilHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            // Short enough that a stalled cover hands over to the shared
            // sample/raw copy quickly; 15s each, which this used to carry, is
            // long enough for the player to look broken on a weak connection.
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .dispatcher(Dispatcher().apply {
                maxRequests = 64
                maxRequestsPerHost = 16
            })
            .connectionPool(ConnectionPool(16, 5, TimeUnit.MINUTES))
            .addInterceptor { chain ->
                chain.proceed(
                    chain.request().newBuilder()
                        .header(
                            "User-Agent",
                            "CosBeats/${BuildConfig.VERSION_NAME} (Android)",
                        )
                        .build(),
                )
            }
            .build()
    }

    /**
     * Artwork loading, which was previously left entirely on Coil's defaults.
     *
     * The defaults aren't unreasonable, but the disk cache is sized at 2% of
     * free space — which on a full phone is the 10MB floor, a few screens of
     * covers, and covers are exactly the thing worth still having tomorrow.
     * Naming a directory alongside it keeps that cache somewhere identifiable
     * rather than in the process's temp dir.
     */
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            // Covers on the WebDAV server need the credential or every one
            // of them 401s — which reads as "this track has no artwork".
            // Coil's own transport never sees Http.client's interceptor, so
            // the header is attached per request instead. See WebDavCoilAuth.
            .components {
                add(WebDavCoilAuth())
                // Covers filed on the SMB share; anything else falls
                // through to Coil's own fetchers. See SmbCoverFetcher.
                add(SmbCoverFetcher.Factory())
                // Wikimedia 403s Coil's default client; see [coilHttpClient].
                add(OkHttpNetworkFetcherFactory(callFactory = { coilHttpClient }))
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.20)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(100L * 1024 * 1024)
                    .build()
            }
            // Covers arriving with a hard cut read as the list flickering as
            // it scrolls; a short fade reads as them developing.
            .crossfade(200)
            .allowHardware(!emulatedGpu)
            .build()

    /**
     * Whether graphics here go through an emulator's GL translator rather than
     * a real GPU driver — see [newImageLoader].
     *
     * On BlueStacks (Android 9) uploading a hardware bitmap aborts the whole
     * process: the renderer turns a cover into a texture, the translator
     * answers GL_INVALID_ENUM, and hwui's own error check kills the app —
     * `glGenTextures error! GL_INVALID_ENUM`, from RenderThread, each time the
     * app came back to the foreground with a 640px cover to decode. Covers in
     * ordinary bitmaps never take that path.
     *
     * Asked of the driver on disk rather than of build properties, because
     * emulators spoof those — BlueStacks reports itself as a Qualcomm Galaxy
     * S22. `libEGL_emulation` is the AOSP emulator's translator, which no
     * phone ships.
     */
    private val emulatedGpu: Boolean by lazy {
        listOf("/vendor/lib64", "/vendor/lib", "/system/lib64", "/system/lib")
            .any { java.io.File("$it/egl/libEGL_emulation.so").exists() }
    }


    /**
     * Removes the private download folder and the preferences that described
     * it. The standalone build has no downloads; leaving the bytes behind only
     * consumes storage the app can no longer show or manage.
     *
     * Files exported to the shared Music/CosBeats folder are deliberately left
     * alone — they sit in a folder the listener owns.
     */
    private fun removeRetiredDownloadArtifacts() {
        java.io.File(filesDir, "downloads").deleteRecursively()
        getSharedPreferences("cosbeats_settings", MODE_PRIVATE).edit {
            remove("downloaded_tracks")
            remove("downloaded_tracks_metadata")
            remove("downloaded_collections")
            remove("audio_quality_download")
            remove("wifi_only_downloads")
            remove("export_downloads")
            remove("sync_downloaded_playlists")
            remove("downloaded_music_sort")
            remove("downloaded_music_view_type")
        }
    }

    private fun removeRetiredAutomixArtifacts() {
        listOf(
            "beat_this_final0_q8.onnx",
            "vocals_umxhq_int8.onnx",
            "beat_this_int8.onnx",
            "smart_analysis",
        ).forEach { java.io.File(filesDir, it).deleteRecursively() }
        getSharedPreferences("cosbeats_settings", MODE_PRIVATE).edit { remove("smart_fade_enabled")
            .remove("automix_performance_mode") }
    }

    companion object {
        /**
         * One-time move from region-less script tags to regional ones.
         *
         * Early builds of the Simplified/Traditional picker stored `zh-Hant` /
         * `zh-Hans`. Android Views resolve those (script qualifiers), but the
         * shared Compose resources only match language + region — so Settings
         * read Traditional while the player read Simplified. Regional tags
         * match on both systems. Bare `zh` is left alone: it historically
         * meant Simplified.
         */
        private fun migrateScriptOnlyAppLocale() {
            val current = AppCompatDelegate.getApplicationLocales().get(0)?.toLanguageTag()
            val replacement = when (current) {
                "zh-Hant" -> "zh-TW"
                "zh-Hans" -> "zh-CN"
                else -> return
            }
            AppCompatDelegate.setApplicationLocales(
                androidx.core.os.LocaleListCompat.forLanguageTags(replacement),
            )
        }
    }
}
