package com.cosbeats.music.ui

import com.cosbeats.music.data.stats.ListeningStats

internal data class ArtistPlayStat(
    val name: String,
    val plays: Int,
)

internal data class RankedTopArtistsResult(
    val artists: List<String>,
    val nextRotationOffset: Int,
)

/**
 * Pure ranking and qualification logic for Home's dynamic "Top Artists" carousel.
 *
 * Kept strictly separate from Library saved/pinned artists:
 * - Tier 1 (rotating): manual Home "+ Add" artists, recent tracks from artists
 *   with [minPlayedSongs] (>= 2) counted plays, and This Week artists with >= 2 plays.
 * - Tier 2: This Month & All-Time artists with >= 2 plays.
 * - Tier 3: Onboarding / initial fallback artists (replaces hardcoded defaults on fresh starts).
 * - Catalog guard: only artists confirmed to have >= 4 playable songs stay in the output so
 *   4-track Home cards stay visually aligned.
 */
internal object TopArtistsPlanner {

    const val MIN_PLAYED_SONGS_FOR_TOP_ARTIST = 2
    const val MIN_CATALOG_SONGS_FOR_CARD = 4
    const val MAX_TOP_ARTISTS = 18

    fun candidateList(
        deletedArtists: Set<String>,
        userAdded: List<String>,
        recentHistoryArtists: List<String>,
        weekStats: List<ArtistPlayStat>,
        monthStats: List<ArtistPlayStat>,
        allTimeStats: List<ArtistPlayStat>,
        onboardingArtists: List<String>,
        minPlayedSongs: Int = MIN_PLAYED_SONGS_FOR_TOP_ARTIST,
        canonicalize: (String) -> String = { raw ->
            val trimmed = raw.trim()
            (ListeningStats.primaryArtist(trimmed) ?: trimmed).trim()
        },
    ): List<String> {
        val deletedLower = deletedArtists.mapTo(HashSet()) { it.trim().lowercase() }

        val qualifiedPlayKeys = HashSet<String>()
        (allTimeStats + monthStats + weekStats).forEach { stat ->
            if (stat.plays >= minPlayedSongs) {
                val canonical = canonicalize(stat.name)
                if (canonical.isNotBlank()) qualifiedPlayKeys += canonical.lowercase()
            }
        }

        val activePool = mutableListOf<String>()
        val seenActive = HashSet<String>()
        fun addActive(raw: String) {
            val canonical = canonicalize(raw)
            val lower = canonical.lowercase()
            if (canonical.isBlank() || lower in deletedLower || !seenActive.add(lower)) return
            activePool += canonical
        }

        userAdded.forEach(::addActive)
        recentHistoryArtists.forEach { raw ->
            val canonical = canonicalize(raw)
            if (canonical.isNotBlank() && canonical.lowercase() in qualifiedPlayKeys) {
                addActive(canonical)
            }
        }
        weekStats
            .filter { it.plays >= minPlayedSongs }
            .forEach { addActive(it.name) }

        val staplesPool = mutableListOf<String>()
        val seenStaples = HashSet<String>()
        fun addStaple(raw: String) {
            val canonical = canonicalize(raw)
            val lower = canonical.lowercase()
            if (canonical.isBlank() || lower in deletedLower || lower in seenActive || !seenStaples.add(lower)) return
            staplesPool += canonical
        }

        monthStats
            .filter { it.plays >= minPlayedSongs }
            .forEach { addStaple(it.name) }
        allTimeStats
            .filter { it.plays >= minPlayedSongs }
            .forEach { addStaple(it.name) }

        val fallbackPool = mutableListOf<String>()
        val seenFallback = HashSet<String>()
        fun addFallback(raw: String) {
            val canonical = canonicalize(raw)
            val lower = canonical.lowercase()
            if (canonical.isBlank() || lower in deletedLower || lower in seenActive ||
                lower in seenStaples || !seenFallback.add(lower)
            ) {
                return
            }
            fallbackPool += canonical
        }
        onboardingArtists.forEach(::addFallback)

        return activePool + staplesPool + fallbackPool
    }

    fun finalizeRanked(
        deletedArtists: Set<String>,
        userAdded: List<String>,
        recentHistoryArtists: List<String>,
        weekStats: List<ArtistPlayStat>,
        monthStats: List<ArtistPlayStat>,
        allTimeStats: List<ArtistPlayStat>,
        onboardingArtists: List<String>,
        eligiblePredicate: (String) -> Boolean,
        rotateSession: Boolean = false,
        currentRotationOffset: Int = 0,
        minPlayedSongs: Int = MIN_PLAYED_SONGS_FOR_TOP_ARTIST,
        maxCount: Int = MAX_TOP_ARTISTS,
        canonicalize: (String) -> String = { raw ->
            val trimmed = raw.trim()
            (ListeningStats.primaryArtist(trimmed) ?: trimmed).trim()
        },
    ): RankedTopArtistsResult {
        val deletedLower = deletedArtists.mapTo(HashSet()) { it.trim().lowercase() }
        val qualifiedPlayKeys = HashSet<String>()
        (allTimeStats + monthStats + weekStats).forEach { stat ->
            if (stat.plays >= minPlayedSongs) {
                val canonical = canonicalize(stat.name)
                if (canonical.isNotBlank()) qualifiedPlayKeys += canonical.lowercase()
            }
        }

        val activePool = mutableListOf<String>()
        val seenActive = HashSet<String>()
        fun addActive(raw: String) {
            val canonical = canonicalize(raw)
            val lower = canonical.lowercase()
            if (canonical.isBlank() || lower in deletedLower || lower in seenActive) return
            if (!eligiblePredicate(canonical)) return
            seenActive += lower
            activePool += canonical
        }

        userAdded.forEach(::addActive)
        recentHistoryArtists.forEach { raw ->
            val canonical = canonicalize(raw)
            if (canonical.isNotBlank() && canonical.lowercase() in qualifiedPlayKeys) {
                addActive(canonical)
            }
        }
        weekStats.filter { it.plays >= minPlayedSongs }.forEach { addActive(it.name) }

        val staplesPool = mutableListOf<String>()
        val seenStaples = HashSet<String>()
        fun addStaple(raw: String) {
            val canonical = canonicalize(raw)
            val lower = canonical.lowercase()
            if (canonical.isBlank() || lower in deletedLower || lower in seenActive || lower in seenStaples) return
            if (!eligiblePredicate(canonical)) return
            seenStaples += lower
            staplesPool += canonical
        }
        monthStats.filter { it.plays >= minPlayedSongs }.forEach { addStaple(it.name) }
        allTimeStats.filter { it.plays >= minPlayedSongs }.forEach { addStaple(it.name) }

        val fallbackPool = mutableListOf<String>()
        val seenFallback = HashSet<String>()
        fun addFallback(raw: String) {
            val canonical = canonicalize(raw)
            val lower = canonical.lowercase()
            if (canonical.isBlank() || lower in deletedLower || lower in seenActive ||
                lower in seenStaples || lower in seenFallback
            ) {
                return
            }
            if (!eligiblePredicate(canonical)) return
            seenFallback += lower
            fallbackPool += canonical
        }
        onboardingArtists.forEach(::addFallback)

        var nextOffset = currentRotationOffset
        val rotatedActive = if (activePool.size > 2) {
            if (rotateSession) {
                nextOffset = (currentRotationOffset + 1) % activePool.size
            }
            val offset = (nextOffset % activePool.size).coerceAtLeast(0)
            activePool.drop(offset) + activePool.take(offset)
        } else {
            activePool
        }

        val merged = (rotatedActive + staplesPool + fallbackPool).take(maxCount)
        return RankedTopArtistsResult(artists = merged, nextRotationOffset = nextOffset)
    }
}
