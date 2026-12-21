package com.cosbeats.music.playback

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * How many times a track has been reported as the wrong match.
 *
 * The first report switches that play to the original recording; the second
 * pins the track there permanently through [OriginalVersion]. The count is
 * kept across process death because the second report usually arrives on a
 * later play, not in the same session.
 */
object WrongTrackVotes {

    const val PIN_THRESHOLD = 2

    private const val PREFS_NAME = "cosbeats_wrong_track_votes"
    private const val KEY_COUNTS = "counts"
    private const val MAX_VOTES = 1000

    private lateinit var prefs: SharedPreferences
    private val _counts = MutableStateFlow<Map<String, Int>>(emptyMap())
    val counts: StateFlow<Map<String, Int>> = _counts.asStateFlow()

    fun init(context: Context) {
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _counts.value = prefs.getString(KEY_COUNTS, null)
            ?.lineSequence()
            ?.mapNotNull { line ->
                val separator = line.lastIndexOf('=')
                if (separator <= 0) return@mapNotNull null
                val videoId = line.substring(0, separator)
                val count = line.substring(separator + 1).toIntOrNull()?.takeIf { it > 0 }
                    ?: return@mapNotNull null
                videoId to count
            }
            ?.toMap()
            ?: emptyMap()
    }

    fun count(videoId: String): Int = _counts.value[videoId] ?: 0

    @Synchronized
    fun vote(videoId: String): Int {
        if (videoId.isBlank()) return 0
        val next = LinkedHashMap(_counts.value)
        next[videoId] = (next[videoId] ?: 0) + 1
        while (next.size > MAX_VOTES) next.remove(next.keys.first())
        write(next)
        return next[videoId] ?: 0
    }

    @Synchronized
    fun clear(videoId: String) {
        if (!_counts.value.containsKey(videoId)) return
        write(LinkedHashMap(_counts.value).apply { remove(videoId) })
    }

    @Synchronized
    fun clearAll() {
        write(LinkedHashMap())
    }

    private fun write(counts: Map<String, Int>) {
        _counts.value = counts
        if (!::prefs.isInitialized) return
        prefs.edit { putString(
                KEY_COUNTS,
                counts.entries.joinToString("\n") { "${it.key}=${it.value}" },
            ) }
    }
}
