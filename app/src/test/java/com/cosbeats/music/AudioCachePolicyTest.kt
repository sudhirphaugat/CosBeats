package com.cosbeats.music

import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheSpan
import androidx.media3.datasource.cache.ContentMetadata
import androidx.media3.datasource.cache.ContentMetadataMutations
import androidx.media3.datasource.cache.DefaultContentMetadata
import com.cosbeats.music.playback.AudioCache
import com.cosbeats.music.playback.resolveEffectiveContentLength
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.NavigableSet
import java.util.TreeSet
import java.util.concurrent.ConcurrentHashMap

@UnstableApi
class AudioCachePolicyTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var testCache: TestDiskCache

    @Before
    fun setUp() {
        testCache = TestDiskCache(tempFolder.newFolder("audio_cache_test"))
        AudioCache.attachCacheForTest(testCache)
    }

    @After
    fun tearDown() {
        AudioCache.resetForTest()
        testCache.release()
    }

    @Test
    fun `decideCacheRead trusts complete legacy entries without safe meta as CACHE_ONLY`() {
        val decision = AudioCache.decideCacheRead(
            snapshot = AudioCache.CacheEntrySnapshot(
                hasBytes = true,
                isComplete = true,
                allSpansIntact = true,
                hasSafeMeta = false,
                storedStreamId = null,
            ),
            pinnedStreamId = "/other.mp4",
            isBusy = false,
            explicitBypass = false,
            isLocal = false,
        )

        assertEquals(AudioCache.CacheReadMode.CACHE_ONLY, decision.mode)
        assertFalse(decision.discardBeforeOpen)
    }

    @Test
    fun `decideCacheRead quarantines untrusted legacy partials cleanly`() {
        val idleSnapshot = AudioCache.CacheEntrySnapshot(
            hasBytes = true,
            isComplete = false,
            allSpansIntact = true,
            hasSafeMeta = false,
            storedStreamId = null,
        )

        val unlockedDecision = AudioCache.decideCacheRead(
            snapshot = idleSnapshot,
            pinnedStreamId = "/a.mp4",
            isBusy = false,
            explicitBypass = false,
            isLocal = false,
        )
        assertEquals(AudioCache.CacheReadMode.READ_WRITE, unlockedDecision.mode)
        assertTrue(unlockedDecision.discardBeforeOpen)

        val busyDecision = AudioCache.decideCacheRead(
            snapshot = idleSnapshot,
            pinnedStreamId = "/a.mp4",
            isBusy = true,
            explicitBypass = false,
            isLocal = false,
        )
        assertEquals(AudioCache.CacheReadMode.BYPASS, busyDecision.mode)
        assertFalse(busyDecision.discardBeforeOpen)
    }

    @Test
    fun `decideCacheRead allows READ_WRITE on matching safe partial and isolates conflicts`() {
        val safePartial = AudioCache.CacheEntrySnapshot(
            hasBytes = true,
            isComplete = false,
            allSpansIntact = true,
            hasSafeMeta = true,
            storedStreamId = "/206/file_a_320.mp4",
        )

        val matching = AudioCache.decideCacheRead(
            snapshot = safePartial,
            pinnedStreamId = "/206/file_a_320.mp4",
            isBusy = true,
            explicitBypass = false,
            isLocal = false,
        )
        assertEquals(AudioCache.CacheReadMode.READ_WRITE, matching.mode)
        assertFalse(matching.discardBeforeOpen)

        val conflictUnlocked = AudioCache.decideCacheRead(
            snapshot = safePartial,
            pinnedStreamId = "/304/file_b_320.mp4",
            isBusy = false,
            explicitBypass = false,
            isLocal = false,
        )
        assertEquals(AudioCache.CacheReadMode.READ_WRITE, conflictUnlocked.mode)
        assertTrue(conflictUnlocked.discardBeforeOpen)

        val conflictLocked = AudioCache.decideCacheRead(
            snapshot = safePartial,
            pinnedStreamId = "/304/file_b_320.mp4",
            isBusy = true,
            explicitBypass = false,
            isLocal = false,
        )
        assertEquals(AudioCache.CacheReadMode.BYPASS, conflictLocked.mode)
        assertFalse(conflictLocked.discardBeforeOpen)
    }

    @Test
    fun `resolveEffectiveContentLength ignores metadata-only length when no spans exist`() {
        assertEquals(0L, resolveEffectiveContentLength(metadataLength = 10_580_143L, hasSpans = false))
        assertEquals(10_580_143L, resolveEffectiveContentLength(metadataLength = 10_580_143L, hasSpans = true))
    }

    @Test
    fun `heldSpanContentLength returns zero for metadata-only entries with no spans`() {
        val metaOnlyKey = "metaOnly#alt"
        testCache.applyContentMetadataMutations(
            metaOnlyKey,
            ContentMetadataMutations().apply {
                ContentMetadataMutations.setContentLength(this, 10_580_143L)
            },
        )
        assertEquals(0L, AudioCache.heldSpanContentLength(metaOnlyKey))
    }

    @Test
    fun `cache integration protects complete legacy songs and discards legacy partials when idle`() {
        val completeKey = "legacyComplete#alt"
        testCache.seedSpan(completeKey, byteArrayOf(1, 2, 3, 4), contentLength = 4L)
        assertEquals(
            AudioCache.CacheReadMode.CACHE_ONLY,
            AudioCache.selectPlaybackModeForKey(
                key = completeKey,
                about = "legacyComplete",
                position = 0L,
                pinnedStreamId = "/different.mp4",
                isLocal = false,
            ),
        )
        assertEquals(4L, AudioCache.heldSpanContentLength(completeKey))

        val legacyPartialKey = "legacyPartial#alt"
        testCache.seedSpan(legacyPartialKey, byteArrayOf(1, 2, 3, 4), contentLength = 4096L)
        val mode = AudioCache.selectPlaybackModeForKey(
            key = legacyPartialKey,
            about = "legacyPartial",
            position = 0L,
            pinnedStreamId = "/fresh.mp4",
            isLocal = false,
        )
        assertEquals(AudioCache.CacheReadMode.READ_WRITE, mode)
        assertTrue(
            "idle legacy partial must be cleared before reopening READ_WRITE",
            testCache.getCachedSpans(legacyPartialKey).isEmpty(),
        )
    }

    @Test
    fun `recordServedForKey stamps bc_cache_safe and refuses mismatching partial without deleting protected entry`() {
        val key = "4MOV2I1QVoU#alt"
        AudioCache.recordServedForKey(
            key = key,
            mediaId = "4MOV2I1QVoU",
            origin = AudioCache.Origin.JIOSAAVN,
            streamId = "/206/fileA_320.mp4",
            position = 0L,
            analysis = false,
        )
        testCache.seedSpan(key, ByteArray(1024), contentLength = 10_596_044L)
        AudioCache.noteLiveKeys(activeCurrent = key, activeNext = null, standbyCurrent = null, standbyNext = null)

        var invalidation: AudioCache.CacheInvalidation? = null
        AudioCache.onCacheInvalidation = { invalidation = it }

        var caught: AudioCache.StreamMismatchException? = null
        try {
            AudioCache.recordServedForKey(
                key = key,
                mediaId = "4MOV2I1QVoU",
                origin = AudioCache.Origin.JIOSAAVN,
                streamId = "/304/fileB_320.mp4",
                position = 262_144L,
                analysis = false,
            )
        } catch (e: AudioCache.StreamMismatchException) {
            caught = e
        }

        assertNotNull(caught)
        assertFalse(caught!!.complete)
        val event = invalidation
        assertNotNull(event)
        assertEquals("/206/fileA_320.mp4", event!!.previous)
        assertEquals("/304/fileB_320.mp4", event.incoming)
        // Spans must remain untouched until the player explicitly stops and releases them.
        assertFalse(testCache.getCachedSpans(key).isEmpty())
    }

    @Test
    fun `noteLiveKeys preserves preloaded next and standby read modes across transitions`() {
        val cur = "cur#alt"
        val next = "next#alt"
        val standby = "standby#alt"
        AudioCache.noteLiveKeys(activeCurrent = cur, activeNext = next, standbyCurrent = standby, standbyNext = null)

        testCache.seedSpan(cur, ByteArray(16), contentLength = 16L)
        testCache.seedSpan(next, ByteArray(16), contentLength = 16L)
        testCache.seedSpan(standby, ByteArray(16), contentLength = 16L)

        assertEquals(AudioCache.CacheReadMode.CACHE_ONLY, AudioCache.selectPlaybackModeForKey(cur, "cur", 0L, null, false))
        assertEquals(AudioCache.CacheReadMode.CACHE_ONLY, AudioCache.selectPlaybackModeForKey(next, "next", 0L, null, false))
        assertEquals(AudioCache.CacheReadMode.CACHE_ONLY, AudioCache.selectPlaybackModeForKey(standby, "standby", 0L, null, false))

        // Delete next's spans and transition `cur` out: `next` stays CACHE_ONLY until exited or cleared,
        // proving transition does not discard preloaded read decisions.
        testCache.removeResource(next)
        AudioCache.noteLiveKeys(activeCurrent = next, activeNext = null, standbyCurrent = null, standbyNext = null)

        assertEquals(
            AudioCache.CacheReadMode.CACHE_ONLY,
            AudioCache.selectPlaybackModeForKey(next, "next", 512L, null, false),
        )
        assertTrue(AudioCache.isProtectedKey(next))
        assertFalse(AudioCache.isProtectedKey(cur))
    }

    @Test
    fun `CacheOnlyUpstream throws typed CacheOnlyMissException instead of Automix IOException`() {
        val ds = AudioCache.CacheOnlyUpstream.createDataSource()
        var thrown: Throwable? = null
        try {
            ds.read(ByteArray(16), 0, 16)
        } catch (t: Throwable) {
            thrown = t
        }
        assertTrue(thrown is AudioCache.CacheOnlyMissException)
    }

    /** Pure-JVM file-backed Media3 [Cache] test double avoiding Android `SparseArray` stubs. */
    private class TestDiskCache(private val dir: File) : Cache {
        private val spansByKey = ConcurrentHashMap<String, NavigableSet<CacheSpan>>()
        private val metadataByKey = ConcurrentHashMap<String, DefaultContentMetadata>()
        private var nextId = 1

        fun seedSpan(key: String, bytes: ByteArray, contentLength: Long) {
            val file = File(dir, "${nextId++}.0.${System.currentTimeMillis()}.v3.exo")
            file.writeBytes(bytes)
            spansByKey.computeIfAbsent(key) { TreeSet() }.add(
                CacheSpan(key, 0L, bytes.size.toLong(), System.currentTimeMillis(), file),
            )
            applyContentMetadataMutations(
                key,
                ContentMetadataMutations().apply {
                    ContentMetadataMutations.setContentLength(this, contentLength)
                },
            )
        }

        override fun getUid(): Long = 1L
        override fun release() {}
        override fun addListener(key: String, listener: Cache.Listener): NavigableSet<CacheSpan> =
            getCachedSpans(key)
        override fun removeListener(key: String, listener: Cache.Listener) {}
        override fun getCachedSpans(key: String): NavigableSet<CacheSpan> =
            TreeSet(spansByKey[key].orEmpty())
        override fun getKeys(): Set<String> = (spansByKey.keys + metadataByKey.keys).toSet()
        override fun getCacheSpace(): Long =
            spansByKey.values.flatten().sumOf { it.length }

        override fun startReadWrite(key: String, position: Long, length: Long): CacheSpan =
            CacheSpan(key, position, length)

        override fun startReadWriteNonBlocking(key: String, position: Long, length: Long): CacheSpan =
            CacheSpan(key, position, length)

        override fun startFile(key: String, position: Long, length: Long): File =
            File(dir, "${nextId++}.$position.${System.currentTimeMillis()}.v3.exo")

        override fun commitFile(file: File, length: Long) {}
        override fun releaseHoleSpan(holeSpan: CacheSpan) {}

        override fun removeResource(key: String) {
            spansByKey.remove(key)?.forEach { it.file?.delete() }
            metadataByKey.remove(key)
        }

        override fun removeSpan(span: CacheSpan) {
            spansByKey[span.key]?.remove(span)
            span.file?.delete()
        }

        override fun isCached(key: String, position: Long, length: Long): Boolean =
            getCachedLength(key, position, length) >= length

        override fun getCachedLength(key: String, position: Long, length: Long): Long {
            val covered = spansByKey[key]
                .orEmpty()
                .filter { it.isCached && it.position <= position && it.position + it.length > position }
                .maxOfOrNull { (it.position + it.length) - position }
                ?: 0L
            return minOf(length, covered)
        }

        override fun getCachedBytes(key: String, position: Long, length: Long): Long =
            getCachedLength(key, position, length)

        override fun applyContentMetadataMutations(key: String, mutations: ContentMetadataMutations) {
            val cur = metadataByKey[key] ?: DefaultContentMetadata.EMPTY
            metadataByKey[key] = cur.copyWithMutationsApplied(mutations)
        }

        override fun getContentMetadata(key: String): ContentMetadata =
            metadataByKey[key] ?: DefaultContentMetadata.EMPTY
    }
}
