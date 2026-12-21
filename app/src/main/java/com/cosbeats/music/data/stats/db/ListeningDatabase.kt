package com.cosbeats.music.data.stats.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [PlaybackEvent::class], version = 1, exportSchema = false)
abstract class ListeningDatabase : RoomDatabase() {
    abstract fun playbackDao(): PlaybackDao
}
