package com.cosbeats.music.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.cosbeats.music.data.model.Song
import com.cosbeats.music.data.remote.RemoteArtworkStore

/**
 * A drawable art URL for [song]: its own thumbnail when it has one, else the
 * embedded picture pulled out of the remote file and cached — else null.
 *
 * The extraction only ever runs for remote-library tracks with no thumbnail;
 * every other row resolves synchronously to what it already had, so this is
 * safe to call from shared components like [SongRow] that draw every library
 * in the app. Keyed on the track id, so a recycled row re-resolves instead
 * of flashing a stranger's cover.
 */
@Composable
fun rememberRemoteArtworkUrl(song: Song?): String? {
    val context = LocalContext.current
    val key = song?.videoId
    val thumbnail = song?.thumbnailUrl
    // Keyed on the thumbnail as well as the id. A media session can hand the
    // first Song for a track across before its metadata has artwork, and the
    // same track's later Song does carry it — keyed on the id alone, that
    // arrival was never read and the cover stayed null for the whole session.
    var resolved by remember(key, thumbnail) { mutableStateOf(thumbnail) }
    LaunchedEffect(key, thumbnail) {
        // Whatever the source already states wins immediately; the extraction
        // below only runs when there is genuinely nothing to draw.
        if (thumbnail != null) {
            resolved = thumbnail
            return@LaunchedEffect
        }
        if (song != null &&
            (song.videoId.startsWith("webdav:") || song.videoId.startsWith("smb:"))
        ) {
            resolved = RemoteArtworkStore.resolveArt(context, song)
        }
    }
    return resolved
}
