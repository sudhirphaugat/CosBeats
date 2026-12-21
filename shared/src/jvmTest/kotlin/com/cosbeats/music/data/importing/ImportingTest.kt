/*
 * Copyright (C) 2026 CosBeats Project
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.cosbeats.music.data.importing

import com.cosbeats.music.data.model.Song
import kotlinx.coroutines.runBlocking
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ImportLinkParserTest {

    @Test fun parsesSpotifyPlaylistAlbumAndLocalisedLinks() {
        val playlist = assertIs<ImportLink.Spotify>(
            ImportLinkParser.parse("https://open.spotify.com/playlist/37i9dQZF1DXcBWIGoYBM5M?si=abc"),
        )
        assertEquals(ImportCollectionKind.PLAYLIST, playlist.kind)
        assertEquals("37i9dQZF1DXcBWIGoYBM5M", playlist.id)

        val album = assertIs<ImportLink.Spotify>(
            ImportLinkParser.parse("https://open.spotify.com/intl-de/album/4aawyAB9vmqN3uQ7FjRGTy"),
        )
        assertEquals(ImportCollectionKind.ALBUM, album.kind)
        assertEquals("4aawyAB9vmqN3uQ7FjRGTy", album.id)

        val uri = assertIs<ImportLink.Spotify>(
            ImportLinkParser.parse("spotify:playlist:37i9dQZF1DXcBWIGoYBM5M"),
        )
        assertEquals("37i9dQZF1DXcBWIGoYBM5M", uri.id)
    }

    @Test fun parsesYouTubePlaylistsAlbumsAndShareText() {
        val playlist = assertIs<ImportLink.YouTube>(
            ImportLinkParser.parse("https://music.youtube.com/playlist?list=PLabc123&si=x"),
        )
        assertEquals(ImportCollectionKind.PLAYLIST, playlist.kind)
        assertEquals("VLPLabc123", playlist.browseId)

        val album = assertIs<ImportLink.YouTube>(
            ImportLinkParser.parse("Look at this: https://music.youtube.com/playlist?list=OLAK5uy_album\n"),
        )
        assertEquals(ImportCollectionKind.ALBUM, album.kind)
        assertEquals("VLOLAK5uy_album", album.browseId)

        val browse = assertIs<ImportLink.YouTube>(
            ImportLinkParser.parse("https://music.youtube.com/browse/MPREb_pCTElvzIlpy"),
        )
        assertEquals(ImportCollectionKind.ALBUM, browse.kind)
        assertEquals("MPREb_pCTElvzIlpy", browse.browseId)

        val albumPlaylistBrowse = assertIs<ImportLink.YouTube>(
            ImportLinkParser.parse("https://music.youtube.com/browse/VLOLAK5uy_album"),
        )
        assertEquals(ImportCollectionKind.ALBUM, albumPlaylistBrowse.kind)
        assertEquals("VLOLAK5uy_album", albumPlaylistBrowse.browseId)
    }

    @Test fun rejectsTrackArtistAndUnrelatedLinks() {
        assertNull(ImportLinkParser.parse("https://open.spotify.com/track/abc"))
        assertNull(ImportLinkParser.parse("https://open.spotify.com/artist/abc"))
        assertNull(ImportLinkParser.parse("https://example.com/playlist?list=PLabc"))
        assertNull(ImportLinkParser.parse("not a link"))
    }
}

class ImportReadersTest {

    @Test fun readsSpotifyEmbedTrackList() {
        val html = """
            <html><body><script id="__NEXT_DATA__" type="application/json">{
              "props":{"pageProps":{"state":{"data":{"entity":{
                "type":"playlist","name":"Road Trip","coverArt":{"sources":[{"url":"https://img/cover"}]},
                "trackList":[
                  {"uri":"spotify:track:t1","title":"First","subtitle":"Artist A","duration":201000,"isExplicit":false,"entityType":"track"},
                  {"uri":"spotify:track:t2","title":"Second","subtitle":"Artist B","duration":185000,
                   "contentRatings":{"labels":["EXPLICIT"]},"entityType":"track"},
                  {"uri":"spotify:episode:e1","title":"An episode","subtitle":"Podcast","duration":1000,"entityType":"episode"}
                ]
              }}}}}
            }</script></body></html>
        """.trimIndent()
        val link = ImportLink.Spotify(ImportCollectionKind.PLAYLIST, "list1", "https://open.spotify.com/playlist/list1")
        val collection = assertNotNull(SpotifyEmbedReader.parseHtml(html, link))
        assertEquals("Road Trip", collection.title)
        assertEquals("https://img/cover", collection.artworkUrl)
        assertEquals(listOf("First", "Second"), collection.tracks.map { it.title })
        assertEquals(201, collection.tracks[0].durationSec)
        assertEquals(true, collection.tracks[1].explicit)
        assertEquals("spotify:track:t1", collection.tracks[0].providerTrackId)
    }

    @Test fun readsSpotifyLibraryAndPlaylistsJson() {
        val library = """
            {"tracks":[
              {"artist":"A","album":"Alpha","track":"One","uri":"spotify:track:1"},
              {"artist":"B","album":"Beta","track":"Local","uri":"spotify:local:x"}
            ]}
        """.trimIndent()
        val liked = ImportFileParser.readText("YourLibrary.json", library).single()
        assertEquals("Spotify Liked Songs", liked.title)
        assertEquals("spotify:liked", liked.sourceKey)
        assertEquals(listOf("One"), liked.tracks.map { it.title })

        val playlists = """
            {"playlists":[{"name":"Chill","items":[
              {"track":{"trackName":"Two","artistName":"C","albumName":"Gamma","trackUri":"spotify:track:2"}},
              {"track":null}
            ]}]}
        """.trimIndent()
        val playlist = ImportFileParser.readText("Playlist1.json", playlists).single()
        assertEquals("Chill", playlist.title)
        assertEquals(listOf("Two"), playlist.tracks.map { it.title })
    }

    @Test fun readsExportifyCsvWithBomAndQuotedFields() {
        val csv = "\uFEFFTrack URI,ISRC,Track Name,Album Name,Artist Name(s),Duration (ms),Explicit\r\n" +
            "spotify:track:1,ISRC1,\"Hello, World\",Album One,\"Artist A, Artist B\",245000,true\r\n" +
            "spotify:local:file,,Local File,Album,Someone,1000,false\r\n" +
            "spotify:track:2,,Second Song,Album Two,Solo,180500,false\r\n"
        val collection = ImportFileParser.readText("Liked Songs.csv", csv).single()
        assertEquals("Spotify Liked Songs", collection.title)
        assertEquals(2, collection.tracks.size)
        assertEquals("Hello, World", collection.tracks[0].title)
        assertEquals("Artist A, Artist B", collection.tracks[0].artist)
        assertEquals(245, collection.tracks[0].durationSec)
        assertEquals(true, collection.tracks[0].explicit)
        assertEquals(180, collection.tracks[1].durationSec)
    }

    @Test fun readsZipContainingSpotifyFilesAndStripsUnrelatedEntries() {
        val zip = zipOf(
            "Spotify Account Data/YourLibrary.json" to
                """{"tracks":[{"artist":"A","track":"Liked","uri":"spotify:track:l1"}]}""",
            "Spotify Account Data/Playlist1.json" to
                """{"playlists":[{"name":"Mix","items":[{"track":{"trackName":"T","artistName":"A","trackUri":"spotify:track:p1"}}]}]}""",
            "Spotify Account Data/StreamingHistory0.json" to "[]",
            "Spotify Account Data/README.txt" to "hello",
        )
        val collections = ImportFileParser.readBytes("export.zip", zip)
        assertEquals(setOf("Spotify Liked Songs", "Mix"), collections.map { it.title }.toSet())
        assertEquals(ImportProvider.SPOTIFY, collections.first().provider)
    }

    @Test fun readsTakeoutMusicLibraryLikedVideosAndPlaylists() {
        val zip = zipOf(
            "Takeout/YouTube and YouTube Music/music library songs.csv" to
                "Video ID,Song Title,Album Title,Artist Name\nv1,Song One,Album A,Artist A\nv2,Song Two,Album B,Artist B\n",
            "Takeout/YouTube and YouTube Music/playlists/Liked videos.csv" to
                "Video ID,Playlist Video Creation Timestamp\nv3,2025-01-01\n",
            "Takeout/YouTube and YouTube Music/playlists/Road.csv" to
                "Video ID,Playlist Video Creation Timestamp\nv4,2025-01-02\n",
        )
        val collections = ImportFileParser.readBytes("takeout.zip", zip)
        val names = collections.map { it.title }.toSet()
        assertTrue("YouTube Music Liked Songs" in names)
        assertTrue("YouTube Liked Videos" in names)
        assertTrue("Road" in names)
        val music = collections.first { it.title == "YouTube Music Liked Songs" }
        assertEquals("v1", music.tracks[0].videoId)
        assertEquals("Song One", music.tracks[0].title)
        assertTrue(music.tracks.none { it.isVideo })
        val likedVideos = collections.first { it.title == "YouTube Liked Videos" }
        assertEquals("", likedVideos.tracks.single().title)
        assertTrue(likedVideos.tracks.single().isVideo)
    }

    private fun zipOf(vararg entries: Pair<String, String>): ByteArray {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { zip ->
            entries.forEach { (name, content) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray())
                zip.closeEntry()
            }
        }
        return bytes.toByteArray()
    }
}

class ImportMatcherTest {

    private val track = ImportTrack(
        title = "Blinding Lights",
        artist = "The Weeknd",
        album = "After Hours",
        durationSec = 200,
        providerTrackId = "spotify:track:1",
    )

    private fun song(
        videoId: String = "yt1",
        title: String = "Blinding Lights",
        artist: String = "The Weeknd",
        duration: String = "3:20",
        album: String = "After Hours",
    ) = Song(
        videoId = videoId,
        title = title,
        artist = artist,
        thumbnailUrl = null,
        durationText = duration,
        albumName = album,
    )

    @Test fun directYouTubeTrackNeedsNoSearch() = runBlocking {
        var calls = 0
        val matcher = ImportMatcher(search = { calls++; Result.success(emptyList()) })
        val result = matcher.match(
            ImportTrack(title = "A video", artist = "Someone", videoId = "abc123", isVideo = true),
        )
        assertEquals(ImportMatchState.MATCHED, result.state)
        assertEquals("abc123", result.selected?.videoId)
        assertEquals(0, calls)
    }

    @Test fun strongUniqueMatchIsAcceptedAutomatically() = runBlocking {
        val matcher = ImportMatcher(search = { Result.success(listOf(song())) })
        val result = matcher.match(track)
        assertEquals(ImportMatchState.MATCHED, result.state)
        assertTrue(result.included)
        assertEquals("yt1", result.selected?.videoId)
    }

    @Test fun twoEquallyGoodMatchesGoToReview() = runBlocking {
        val matcher = ImportMatcher(search = {
            Result.success(listOf(song(videoId = "yt1"), song(videoId = "yt2")))
        })
        val result = matcher.match(track)
        assertEquals(ImportMatchState.REVIEW, result.state)
        assertEquals(2, result.candidates.size)
        assertTrue(result.included)
    }

    @Test fun weakCandidateGoesToReviewAndNothingFoundIsExcluded() = runBlocking {
        val weak = ImportMatcher(search = {
            Result.success(listOf(song(duration = "3:30", album = "Some Compilation")))
        }).match(track)
        assertEquals(ImportMatchState.REVIEW, weak.state)

        val none = ImportMatcher(search = { Result.success(emptyList()) }).match(track)
        assertEquals(ImportMatchState.NOT_FOUND, none.state)
        assertEquals(false, none.included)
        assertNull(none.selected)
    }

    @Test fun cachedRecordingIsNotSearchedAgain() = runBlocking {
        val cache = object : ImportMatchCache {
            val values = HashMap<String, List<ImportCandidate>>()
            override fun get(key: String) = values[key]
            override fun put(key: String, candidates: List<ImportCandidate>) { values[key] = candidates }
        }
        var calls = 0
        val matcher = ImportMatcher(search = { calls++; Result.success(listOf(song())) }, cache = cache)
        matcher.match(track)
        matcher.match(track)
        assertEquals(1, calls)
    }
}
