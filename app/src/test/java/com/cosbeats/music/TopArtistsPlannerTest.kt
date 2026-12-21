package com.cosbeats.music

import com.cosbeats.music.data.library.LocalLibrary
import com.cosbeats.music.ui.ArtistPlayStat
import com.cosbeats.music.ui.TopArtistsPlanner
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class TopArtistsPlannerTest {

    @Before
    fun setUp() {
        LocalLibrary.clearForTest()
    }

    @After
    fun tearDown() {
        LocalLibrary.clearForTest()
    }

    @Test
    fun playedArtistRequiresAtLeastTwoSongsAndRanksAheadOfOnboardingSeeds() {
        val result = TopArtistsPlanner.finalizeRanked(
            deletedArtists = emptySet(),
            userAdded = emptyList(),
            recentHistoryArtists = listOf("Brief Skip Artist", "Anuv Jain", "Another Brief Artist"),
            weekStats = listOf(
                ArtistPlayStat("Brief Skip Artist", 1), // 1 play < 2 -> excluded
                ArtistPlayStat("Anuv Jain", 2),         // 2 plays >= 2 -> qualifies
                ArtistPlayStat("Another Brief Artist", 1),
            ),
            monthStats = emptyList(),
            allTimeStats = listOf(
                ArtistPlayStat("Classic Staple", 6),
            ),
            onboardingArtists = listOf("Diljit Dosanjh", "Karan Aujla"),
            eligiblePredicate = { true },
            canonicalize = { it.trim() },
        )

        assertFalse(result.artists.contains("Brief Skip Artist"))
        assertFalse(result.artists.contains("Another Brief Artist"))
        assertEquals(
            listOf("Anuv Jain", "Classic Staple", "Diljit Dosanjh", "Karan Aujla"),
            result.artists,
        )
    }

    @Test
    fun excludesArtistsWithFewerThanFourCatalogSongsAcrossAllTiers() {
        val shortCatalog = setOf("new indie artist", "short onboarding pick")
        val result = TopArtistsPlanner.finalizeRanked(
            deletedArtists = emptySet(),
            userAdded = listOf("Manual Artist"),
            recentHistoryArtists = listOf("New Indie Artist", "Established Artist"),
            weekStats = listOf(
                ArtistPlayStat("New Indie Artist", 12),
                ArtistPlayStat("Established Artist", 5),
            ),
            monthStats = emptyList(),
            allTimeStats = emptyList(),
            onboardingArtists = listOf("Short Onboarding Pick", "Valid Onboarding Pick"),
            eligiblePredicate = { it.lowercase() !in shortCatalog },
            canonicalize = { it.trim() },
        )

        assertEquals(
            listOf("Manual Artist", "Established Artist", "Valid Onboarding Pick"),
            result.artists,
        )
    }

    @Test
    fun respectsDeletedArtistsAndSessionRotation() {
        val result = TopArtistsPlanner.finalizeRanked(
            deletedArtists = setOf("removed artist"),
            userAdded = listOf("Artist One", "Removed Artist"),
            recentHistoryArtists = listOf("Artist Two", "Artist Three"),
            weekStats = listOf(
                ArtistPlayStat("Artist Two", 5),
                ArtistPlayStat("Artist Three", 7),
            ),
            monthStats = emptyList(),
            allTimeStats = emptyList(),
            onboardingArtists = listOf("Fallback One"),
            eligiblePredicate = { true },
            rotateSession = true,
            currentRotationOffset = 0,
            canonicalize = { it.trim() },
        )

        assertFalse(result.artists.contains("Removed Artist"))
        assertEquals(1, result.nextRotationOffset)
        assertEquals(listOf("Artist Two", "Artist Three", "Artist One", "Fallback One"), result.artists)
    }

    @Test
    fun guestLibrarySavedArtistsSeedOnceAndNeverLeakPlayback() {
        LocalLibrary.seedArtistsIfEmpty(listOf("Arijit Singh", "Diljit Dosanjh", "Karan Aujla"))
        assertEquals(listOf("Arijit Singh", "Diljit Dosanjh", "Karan Aujla"), LocalLibrary.savedArtists.value)

        // Calling seedArtistsIfEmpty later must not overwrite or merge unchosen artists
        LocalLibrary.seedArtistsIfEmpty(listOf("Anuv Jain", "Daddy Yankee"))
        assertEquals(listOf("Arijit Singh", "Diljit Dosanjh", "Karan Aujla"), LocalLibrary.savedArtists.value)

        // Explicit pin / unpin toggles cleanly
        assertTrue(LocalLibrary.toggleArtist("Pritam"))
        assertTrue(LocalLibrary.isArtistSaved("pritam"))
        assertFalse(LocalLibrary.toggleArtist("Diljit Dosanjh"))
        assertEquals(listOf("Arijit Singh", "Karan Aujla", "Pritam"), LocalLibrary.savedArtists.value)
    }
}
