package com.cosbeats.music

import com.cosbeats.music.data.discovery.CuratedDiscoveryStore
import com.cosbeats.music.data.model.Song
import com.cosbeats.music.data.remote.artist.ArtistInfo
import com.cosbeats.music.data.remote.artist.ArtistTopSongsCache
import com.cosbeats.music.data.remote.artist.CachedTopSongs
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class CuratedDiscoveryStoreTest {

    @Before
    fun setUp() {
        CuratedDiscoveryStore.resetForTest()
        ArtistTopSongsCache.clearForTest()
    }

    @After
    fun tearDown() {
        CuratedDiscoveryStore.resetForTest()
        ArtistTopSongsCache.clearForTest()
    }

    private fun song(id: String, artist: String) = Song(
        videoId = id,
        title = "Track $id",
        artist = artist,
        thumbnailUrl = null,
        fromAutoplay = false,
    )

    @Test
    fun stage1UsesPrewarmedCacheWithoutNetworkAndExcludesRecentAndLiked() = runBlocking {
        ArtistTopSongsCache.save(
            "arijit singh",
            CachedTopSongs(
                artistName = "Arijit Singh",
                songs = listOf(
                    song("a1", "Arijit Singh"),
                    song("a2", "Arijit Singh"),
                    song("a3", "Arijit Singh"),
                ),
                timestamp = System.currentTimeMillis(),
            ),
        )
        ArtistTopSongsCache.save(
            "coldplay",
            CachedTopSongs(
                artistName = "Coldplay",
                songs = listOf(
                    song("c1", "Coldplay"),
                    song("c2", "Coldplay"),
                ),
                timestamp = System.currentTimeMillis(),
            ),
        )

        val networkCalls = AtomicInteger(0)
        CuratedDiscoveryStore.refresh(
            topArtistNames = listOf("Arijit Singh", "Coldplay"),
            recentSongs = listOf(song("a1", "Arijit Singh")),
            likedSongs = listOf(song("c1", "Coldplay")),
            force = true,
            artistSongsFetcher = {
                networkCalls.incrementAndGet()
                ArtistInfo(it, "id-$it", null) to emptyList()
            },
        )

        assertEquals("Pre-warmed artists must not issue network calls", 0, networkCalls.get())
        val songs = CuratedDiscoveryStore.curatedSongs.value
        val ids = songs.map { it.videoId }.toSet()
        assertFalse(ids.contains("a1"))
        assertFalse(ids.contains("c1"))
        assertTrue(ids.containsAll(listOf("a2", "a3", "c2")))
        assertFalse(CuratedDiscoveryStore.isLoading.value)
    }

    @Test
    fun progressiveEmissionSurfacesFastArtistEarlyAndLocksHeroTrack() = runBlocking {
        val job = async {
            CuratedDiscoveryStore.refresh(
                topArtistNames = listOf("Slow Artist", "Fast Artist"),
                recentSongs = emptyList(),
                force = true,
                artistSongsFetcher = { name ->
                    if (name == "Fast Artist") {
                        delay(15)
                        ArtistInfo(name, "fast-id", null) to listOf(song("f1", name), song("f2", name))
                    } else {
                        delay(220)
                        ArtistInfo(name, "slow-id", null) to listOf(song("s1", name), song("s2", name))
                    }
                },
                stageAutoplayFetcher = { seed ->
                    listOf(song("auto_${seed.videoId}_1", "Radio"), song("auto_${seed.videoId}_2", "Radio"))
                },
            )
        }

        val firstEmit = withTimeout(120) {
            CuratedDiscoveryStore.curatedSongs.first { it.isNotEmpty() }
        }
        val firstHeroId = firstEmit.first().videoId
        assertEquals("f1", firstHeroId)

        job.await()
        val finalSongs = CuratedDiscoveryStore.curatedSongs.value
        assertEquals("Hero track must remain stable after slower artists arrive", firstHeroId, finalSongs.first().videoId)
        assertTrue(finalSongs.any { it.videoId == "s1" })
        val seeded = CuratedDiscoveryStore.stageSeedSong.value
        assertTrue(seeded != null && seeded.videoId in setOf("f1", "f2"))
        assertEquals(2, CuratedDiscoveryStore.stageUpNext.value.size)
        assertFalse(CuratedDiscoveryStore.isLoading.value)
    }

    @Test
    fun forcedRefreshSupersedesStaleNonForcedRefresh() = runBlocking {
        val staleJob = async {
            CuratedDiscoveryStore.refresh(
                topArtistNames = listOf("Stale Artist"),
                recentSongs = emptyList(),
                force = false,
                artistSongsFetcher = { name ->
                    delay(350)
                    ArtistInfo(name, "stale-id", null) to listOf(song("stale1", name))
                },
                stageAutoplayFetcher = { emptyList() },
            )
        }

        delay(30)
        CuratedDiscoveryStore.refresh(
            topArtistNames = listOf("Fresh Artist"),
            recentSongs = emptyList(),
            force = true,
            artistSongsFetcher = { name ->
                delay(15)
                ArtistInfo(name, "fresh-id", null) to listOf(song("fresh1", name))
            },
            stageAutoplayFetcher = { seed ->
                listOf(song("upnext_1", seed.artist), song("upnext_2", seed.artist))
            },
        )
        runCatching { staleJob.await() }

        val artists = CuratedDiscoveryStore.curatedClusters.value.map { it.artistName }
        assertEquals(listOf("Fresh Artist"), artists)
        assertEquals(listOf("fresh1"), CuratedDiscoveryStore.curatedSongs.value.map { it.videoId })
        assertEquals("fresh1", CuratedDiscoveryStore.stageSeedSong.value?.videoId)
        assertEquals(listOf("upnext_1", "upnext_2"), CuratedDiscoveryStore.stageUpNext.value.map { it.videoId })
        assertFalse(CuratedDiscoveryStore.isLoading.value)
    }
}
