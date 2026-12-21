package com.cosbeats.music.data.stats.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "playback_events")
data class PlaybackEvent(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val videoId: String,
    val title: String,
    val artist: String,
    val albumName: String?,
    val albumId: String?,
    val artistId: String?,
    val thumbnailUrl: String?,
    val durationMs: Long,
    val plays: Int
)
