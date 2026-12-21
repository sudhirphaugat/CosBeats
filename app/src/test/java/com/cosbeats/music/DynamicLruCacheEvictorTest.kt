package com.cosbeats.music

import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheSpan
import androidx.media3.datasource.cache.ContentMetadata
import androidx.media3.datasource.cache.ContentMetadataMutations
import androidx.media3.datasource.cache.DefaultContentMetadata
import com.cosbeats.music.playback.DynamicLruCacheEvictor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.NavigableSet
import java.util.TreeSet

/** Downloads are pinned against LRU eviction; ordinary cache stays evictable. */
@UnstableApi
class DynamicLruCacheEvictorTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `pinned span survives while unpinned span is evicted past the limit`() {
        val evictor = DynamicLruCacheEvictor(maxBytes = 100L)
        evictor.isPinnedKey = { it == "download-id" }
        val cache = FakeCache(evictor, tempFolder.root)

        // Both start past the head region so they live in the ordinary LRU set.
        val pinned = cache.add(span("download-id", position = 10L * 1024 * 1024, length = 80L, timestamp = 1L))
        val unpinned = cache.add(span("cache-id", position = 10L * 1024 * 1024, length = 30L, timestamp = 2L))

        // 80 + 30 > 100: only the unpinned (and older-ish) span may go.
        assertTrue(cache.spans.contains(pinned))
        assertFalse(cache.spans.contains(unpinned))
        assertEquals(80L, cache.getCacheSpace())
    }

    @Test
    fun `pinned spans stay even when downloads alone exceed the cache limit`() {
        val evictor = DynamicLruCacheEvictor(maxBytes = 100L)
        evictor.isPinnedKey = { it.startsWith("dl-") }
        val cache = FakeCache(evictor, tempFolder.root)

        val first = cache.add(span("dl-first", position = 10L * 1024 * 1024, length = 70L, timestamp = 1L))
        val second = cache.add(span("dl-second", position = 10L * 1024 * 1024, length = 70L, timestamp = 2L))
        val ephemeral = cache.add(span("cache-id", position = 10L * 1024 * 1024, length = 10L, timestamp = 3L))

        assertTrue(cache.spans.contains(first))
        assertTrue(cache.spans.contains(second))
        assertFalse(cache.spans.contains(ephemeral))
        assertEquals(140L, cache.getCacheSpace())
    }

    @Test
    fun `lowering the ceiling keeps pinned downloads and trims the rest`() {
        val evictor = DynamicLruCacheEvictor(maxBytes = 1_000L)
        evictor.isPinnedKey = { it == "dl" }
        val cache = FakeCache(evictor, tempFolder.root)

        val pinned = cache.add(span("dl", position = 10L * 1024 * 1024, length = 300L, timestamp = 1L))
        val ordinary = cache.add(span("ordinary", position = 10L * 1024 * 1024, length = 200L, timestamp = 2L))
        assertEquals(500L, cache.getCacheSpace())

        evictor.maxBytes = 350L
        evictor.applyNow(cache)

        assertTrue(cache.spans.contains(pinned))
        assertFalse(cache.spans.contains(ordinary))
        assertEquals(300L, cache.getCacheSpace())
    }

    private fun span(key: String, position: Long, length: Long, timestamp: Long): CacheSpan =
        CacheSpan(key, position, length, timestamp, File(tempFolder.root, "$key-$position-$length.exo"))

    private class FakeCache(
        private val evictor: DynamicLruCacheEvictor,
        private val dir: File,
    ) : Cache {
        val spans = mutableListOf<CacheSpan>()

        fun add(span: CacheSpan): CacheSpan {
            spans += span
            evictor.onSpanAdded(this, span)
            return span
        }

        override fun getUid(): Long = 1L
        override fun release() {}
        override fun addListener(key: String, listener: Cache.Listener): NavigableSet<CacheSpan> =
            getCachedSpans(key)
        override fun removeListener(key: String, listener: Cache.Listener) {}
        override fun getCachedSpans(key: String): NavigableSet<CacheSpan> =
            TreeSet(spans.filter { it.key == key })
        override fun getKeys(): Set<String> = spans.map { it.key }.toSet()
        override fun getCacheSpace(): Long = spans.sumOf { it.length }
        override fun startReadWrite(key: String, position: Long, length: Long): CacheSpan =
            CacheSpan(key, position, length)
        override fun startReadWriteNonBlocking(key: String, position: Long, length: Long): CacheSpan =
            CacheSpan(key, position, length)
        override fun startFile(key: String, position: Long, length: Long): File =
            File(dir, "$key-$position.exo")
        override fun commitFile(file: File, length: Long) {}
        override fun releaseHoleSpan(holeSpan: CacheSpan) {}
        override fun removeResource(key: String) {
            spans.filter { it.key == key }.forEach { span ->
                spans.remove(span)
                evictor.onSpanRemoved(this, span)
            }
        }
        override fun removeSpan(span: CacheSpan) {
            if (spans.remove(span)) evictor.onSpanRemoved(this, span)
        }
        override fun isCached(key: String, position: Long, length: Long): Boolean =
            spans.any { it.key == key && it.isCached && it.position <= position && it.position + it.length >= position + length }
        override fun getCachedLength(key: String, position: Long, length: Long): Long = 0L
        override fun getCachedBytes(key: String, position: Long, length: Long): Long = 0L
        override fun applyContentMetadataMutations(key: String, mutations: ContentMetadataMutations) {}
        override fun getContentMetadata(key: String): ContentMetadata = DefaultContentMetadata.EMPTY
    }
}
