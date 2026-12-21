package com.cosbeats.music.data.lyrics

import com.cosbeats.music.data.COSBEATS_USER_AGENT
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer

class LyricsUserAgentTest {

    @Test
    fun `all lyric requests identify as CosBeatsMusic`() {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(MockResponse().setBody("{}"))

            assertNotNull(lyricsGet(server.url("/get").toString()))
            assertEquals(COSBEATS_USER_AGENT, server.takeRequest().getHeader("User-Agent"))
        } finally {
            server.shutdown()
        }
    }
}
