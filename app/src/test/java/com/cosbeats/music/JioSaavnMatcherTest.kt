package com.cosbeats.music

import com.cosbeats.music.data.jiosaavn.JioQuery
import com.cosbeats.music.data.jiosaavn.JioSaavnClient
import com.cosbeats.music.data.jiosaavn.JioSaavnMatcher
import com.cosbeats.music.data.jiosaavn.JioTrack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JioSaavnMatcherTest {

    private fun track(
        id: String,
        title: String,
        primary: List<String>,
        featured: List<String> = emptyList(),
        credits: List<String> = emptyList(),
        durationSec: Int,
        album: String,
    ) = JioTrack(
        id = id,
        title = title,
        album = album,
        durationMs = durationSec * 1000L,
        imageUrl = null,
        explicit = false,
        supports320 = true,
        encryptedMediaUrl = null,
        primaryArtists = primary,
        featuredArtists = featured,
        creditArtists = credits,
    )

    private val kehlaniQuery = JioQuery(
        artist = "Kehlani, Nights Like This",
        title = "Nights Like This (feat. Ty Dolla \$ign)",
        album = "While We Wait",
        durationMs = 202_000,
    )

    private val kehlaniCandidates = listOf(
        track(
            id = "oqzXAbO7",
            title = "Nights Like This",
            primary = listOf("Remix DJ"),
            credits = listOf("KEHLANI ASHLEY PARRISH", "Tyrone William Griffin Jr.", "Remix DJ"),
            durationSec = 229,
            album = "Sport Pop Electronica",
        ),
        track(
            id = "1iYccLAc",
            title = "Nights Like This (feat. Ty Dolla \$ign)",
            primary = listOf("Kehlani"),
            featured = listOf("Ty Dolla \$ign"),
            credits = listOf("KEHLANI ASHLEY PARRISH", "Kehlani"),
            durationSec = 201,
            album = "Nights Like This (feat. Ty Dolla \$ign)",
        ),
        track(
            id = "IkBBnbrn",
            title = "Nights Like This (feat. Ty Dolla \$ign)",
            primary = listOf("Kehlani"),
            featured = listOf("Ty Dolla \$ign"),
            credits = listOf("KEHLANI ASHLEY PARRISH", "Kehlani"),
            durationSec = 201,
            album = "While We Wait",
        ),
        track(
            id = "fdZd0I1x",
            title = "Nights Like This",
            primary = listOf("Oliver Kelly", "Layla Young"),
            featured = listOf("Ty Dolla \$ign"),
            credits = listOf("KEHLANI ASHLEY PARRISH", "Ty Dolla \$ign"),
            durationSec = 201,
            album = "Popular Hits 2020",
        ),
    )

    @Test
    fun `selects the 201s Kehlani recording not the 229s Remix DJ edition`() {
        val ranked = JioSaavnMatcher.selectBest(kehlaniCandidates, kehlaniQuery)
        assertEquals("IkBBnbrn", ranked.first().track.id)
        assertEquals(201_000L, ranked.first().durationMs)
        assertFalse(ranked.any { it.track.id == "oqzXAbO7" })
    }

    @Test
    fun `rejects the Remix DJ row before duration is considered`() {
        val remix = JioSaavnMatcher.evaluate(
            kehlaniCandidates[0],
            kehlaniQuery.copy(durationMs = null),
        )
        assertFalse(remix.artistPass)
        assertFalse(remix.valid)
    }

    @Test
    fun `rejects a cover whose only Kehlani credit is a songwriter credit`() {
        val cover = JioSaavnMatcher.evaluate(
            kehlaniCandidates[3],
            kehlaniQuery.copy(artist = "Kehlani, Ty Dolla \$ign"),
        )
        assertFalse(cover.artistPass)
        assertFalse(cover.valid)
    }

    @Test
    fun `a requested remix is still selectable`() {
        val ranked = JioSaavnMatcher.selectBest(
            kehlaniCandidates,
            JioQuery(
                artist = "Remix DJ",
                title = "Nights Like This",
                album = "Sport Pop Electronica",
                durationMs = 229_000,
            ),
        )
        assertEquals("oqzXAbO7", ranked.first().track.id)
    }

    @Test
    fun `radio edit selection prefers the 248s edit over the 367s full version`() {
        val query = JioQuery(
            artist = "Daft Punk, Pharrell Williams, Nile Rodgers",
            title = "Get Lucky (Radio Edit - feat. Pharrell Williams and Nile Rodgers)",
            durationMs = 248_000,
        )
        val candidates = listOf(
            track(
                id = "full",
                title = "Get Lucky (feat. Pharrell Williams and Nile Rodgers)",
                primary = listOf("Daft Punk", "Pharrell Williams", "Nile Rodgers"),
                durationSec = 367,
                album = "Random Access Memories",
            ),
            track(
                id = "radio",
                title = "Get Lucky (Radio Edit - feat. Pharrell Williams and Nile Rodgers)",
                primary = listOf("Daft Punk", "Pharrell Williams", "Nile Rodgers"),
                durationSec = 248,
                album = "Get Lucky (Radio Edit)",
            ),
        )
        val ranked = JioSaavnMatcher.selectBest(candidates, query)
        assertEquals("radio", ranked.first().track.id)
        assertFalse(ranked.any { it.track.id == "full" })
    }

    @Test
    fun `Blessed Madonna remix selection rejects the 203s original`() {
        val query = JioQuery(
            artist = "Dua Lipa",
            title = "Levitating (The Blessed Madonna Remix)",
            durationMs = 250_000,
        )
        val candidates = listOf(
            track(
                id = "original",
                title = "Levitating",
                primary = listOf("Dua Lipa"),
                durationSec = 203,
                album = "Future Nostalgia",
            ),
            track(
                id = "remix",
                title = "Levitating (feat. Madonna and Missy Elliott) [The Blessed Madonna Remix]",
                primary = listOf("Dua Lipa"),
                featured = listOf("Madonna", "Missy Elliott"),
                durationSec = 250,
                album = "Levitating (The Blessed Madonna Remix)",
            ),
        )
        val ranked = JioSaavnMatcher.selectBest(candidates, query)
        assertEquals("remix", ranked.first().track.id)
        assertFalse(ranked.any { it.track.id == "original" })
    }

    @Test
    fun `Faded 2_0 is not accepted for a request for Faded`() {
        val candidates = listOf(
            track(
                id = "faded-2",
                title = "Faded 2.0",
                primary = listOf("ZHU"),
                durationSec = 222,
                album = "Faded 2.0 (DJ Mustard & DJ Snake Remix)",
            ),
        )
        assertTrue(
            JioSaavnMatcher.selectBest(
                candidates,
                JioQuery(artist = "ZHU", title = "Faded", durationMs = 223_000),
            ).isEmpty(),
        )
    }

    @Test
    fun `RainDropz edit is accepted when the remixer name is present`() {
        val candidate = track(
            id = "raindropz",
            title = "Numb (Jan Wayne vs. RainDropz!)",
            primary = listOf("Jan Wayne", "RainDropz!"),
            durationSec = 202,
            album = "Numb",
        )
        val q = JioQuery(
            artist = "Jan Wayne vs. RainDropz!",
            title = "Numb (RainDropz! Edit)",
            durationMs = 200_000,
        )
        val ranked = JioSaavnMatcher.selectBest(listOf(candidate), q)
        assertEquals("raindropz", ranked.first().track.id)
    }
}

class JioSaavnUrlTest {

    @Test
    fun `rewrites the 96k rendition to 320 only when the catalogue says it exists`() {
        val source = "https://aac.saavncdn.com/871/abc_96.mp4"
        assertEquals(
            "https://aac.saavncdn.com/871/abc_320.mp4",
            JioSaavnClient.selectBestStream(source, supports320 = true)?.url,
        )
        assertEquals(
            "https://aac.saavncdn.com/871/abc_96.mp4",
            JioSaavnClient.selectBestStream(source, supports320 = false)?.url,
        )
    }

    @Test
    fun `preserves query parameters after the rendition`() {
        val source = "https://aac.saavncdn.com/871/abc_160.mp4?x=1&y=2"
        assertEquals(
            "https://aac.saavncdn.com/871/abc_320.mp4?x=1&y=2",
            JioSaavnClient.selectBestStream(source, supports320 = true)?.url,
        )
    }

    @Test
    fun `returns the offered bitrate when no 320 is claimed`() {
        val source = "https://aac.saavncdn.com/871/abc_160.mp4"
        assertEquals(160, JioSaavnClient.selectBestStream(source, supports320 = false)?.kbps)
    }

    @Test
    fun `unknown rendition is not labelled 320`() {
        val source = "https://aac.saavncdn.com/871/abc.mp4"
        val choice = JioSaavnClient.selectBestStream(source, supports320 = true)
        assertEquals(source, choice?.url)
        assertNull(choice?.kbps)
    }
}
