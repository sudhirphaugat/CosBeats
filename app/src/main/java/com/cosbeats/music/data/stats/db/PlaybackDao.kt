package com.cosbeats.music.data.stats.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

data class ArtistStat(
    val artist: String? = null,
    val totalMs: Long = 0L,
    val totalPlays: Int = 0,
    val artistId: String? = null,
    val thumbnailUrl: String? = null,
)

data class TrackStat(
    val videoId: String? = null,
    val title: String? = null,
    val artist: String? = null,
    val albumName: String? = null,
    val albumId: String? = null,
    val artistId: String? = null,
    val thumbnailUrl: String? = null,
    val totalMs: Long = 0L,
    val totalPlays: Int = 0,
)

data class AlbumStat(
    val albumName: String? = null,
    val artist: String? = null,
    val albumId: String? = null,
    val thumbnailUrl: String? = null,
    val totalMs: Long = 0L,
    val totalPlays: Int = 0,
)

@Dao
interface PlaybackDao {
    @Insert
    fun insert(event: PlaybackEvent)

    @Insert
    fun insertAll(events: List<PlaybackEvent>)

    @Query("SELECT SUM(durationMs) FROM playback_events WHERE timestamp >= :startTime AND timestamp <= :endTime")
    fun getTotalMs(startTime: Long, endTime: Long): Long?

    @Query("SELECT SUM(plays) FROM playback_events WHERE timestamp >= :startTime AND timestamp <= :endTime")
    fun getTotalPlays(startTime: Long, endTime: Long): Int?

    @Query("""
        SELECT videoId, title, artist, albumName, albumId, artistId, thumbnailUrl, 
               SUM(durationMs) as totalMs, SUM(plays) as totalPlays
        FROM playback_events 
        WHERE timestamp >= :startTime AND timestamp <= :endTime 
        GROUP BY videoId 
        ORDER BY totalMs DESC, totalPlays DESC
    """)
    fun getTopTracks(startTime: Long, endTime: Long): List<TrackStat>

    @Query("""
        SELECT artist, SUM(durationMs) as totalMs, SUM(plays) as totalPlays, artistId, thumbnailUrl
        FROM playback_events 
        WHERE timestamp >= :startTime AND timestamp <= :endTime 
        GROUP BY LOWER(artist)
        ORDER BY totalMs DESC, totalPlays DESC
    """)
    fun getTopArtists(startTime: Long, endTime: Long): List<ArtistStat>

    @Query("""
        SELECT albumName, artist, albumId, thumbnailUrl, SUM(durationMs) as totalMs, SUM(plays) as totalPlays
        FROM playback_events 
        WHERE albumName IS NOT NULL AND timestamp >= :startTime AND timestamp <= :endTime 
        GROUP BY LOWER(albumName), LOWER(artist)
        ORDER BY totalMs DESC, totalPlays DESC
    """)
    fun getTopAlbums(startTime: Long, endTime: Long): List<AlbumStat>

    @Query("SELECT SUM(durationMs) FROM playback_events WHERE timestamp >= :startTime AND timestamp < :endTime")
    fun getMsInRange(startTime: Long, endTime: Long): Long?
    
    @Query("SELECT MIN(timestamp) FROM playback_events")
    fun getEarliestTimestamp(): Long?

    @Query("SELECT * FROM playback_events WHERE timestamp >= :startTime AND timestamp <= :endTime")
    fun getEventsInRange(startTime: Long, endTime: Long): List<PlaybackEvent>

    @Query("SELECT COUNT(DISTINCT videoId) FROM playback_events WHERE timestamp >= :startTime AND timestamp <= :endTime")
    fun getDistinctTracksCount(startTime: Long, endTime: Long): Int
    
    @Query("SELECT COUNT(DISTINCT LOWER(artist)) FROM playback_events WHERE timestamp >= :startTime AND timestamp <= :endTime")
    fun getDistinctArtistsCount(startTime: Long, endTime: Long): Int
    
    @Query("SELECT COUNT(DISTINCT LOWER(albumName) || '-' || LOWER(artist)) FROM playback_events WHERE albumName IS NOT NULL AND timestamp >= :startTime AND timestamp <= :endTime")
    fun getDistinctAlbumsCount(startTime: Long, endTime: Long): Int

    @Query("SELECT DISTINCT videoId FROM playback_events")
    fun getAllPlayedVideoIds(): List<String>

    @Query("SELECT DISTINCT videoId FROM playback_events WHERE LOWER(artist) = LOWER(:artist)")
    fun getPlayedVideoIdsForArtist(artist: String): List<String>

    @Query("""
        SELECT videoId, title, artist, albumName, albumId, artistId, thumbnailUrl, 
               SUM(durationMs) as totalMs, SUM(plays) as totalPlays
        FROM playback_events 
        WHERE plays > 0
        GROUP BY videoId 
        ORDER BY MIN(timestamp) ASC
        LIMIT :limit
    """)
    fun getEarliestTracks(limit: Int): List<TrackStat>

    @Query("""
        SELECT videoId, title, artist, albumName, albumId, artistId, thumbnailUrl, 
               SUM(durationMs) as totalMs, SUM(plays) as totalPlays
        FROM playback_events 
        GROUP BY videoId 
        HAVING MAX(timestamp) <= :cutoffTime AND SUM(plays) >= :minPlays
        ORDER BY totalPlays DESC, totalMs DESC
        LIMIT :limit
    """)
    fun getForgottenGems(cutoffTime: Long, minPlays: Int, limit: Int): List<TrackStat>
}
