package com.cosbeats.music

import com.cosbeats.music.data.model.Song
import com.cosbeats.music.data.scrobbling.ListenBrainzManager
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ListenBrainzManagerTest {

    @Test
    fun `scrobbles identify the client as CosBeats`() = runBlocking {
        val server = MockWebServer()
        server.start()
        try {
            val song = Song(
                videoId = "v1",
                title = "Track",
                artist = "Artist",
                thumbnailUrl = null,
                durationText = "3:00",
            )
            val endpoint = server.url("/1/submit-listens").toString()

            server.enqueue(MockResponse().setResponseCode(200).setBody("""{"status":"ok"}"""))
            assertTrue(
                ListenBrainzManager.submitPlayingNow(
                    token = "token",
                    song = song,
                    positionMs = 1_000,
                    apiUrl = endpoint,
                ),
            )
            val nowRequest = server.takeRequest()
            assertEquals("Token token", nowRequest.getHeader("Authorization"))
            val nowBody = nowRequest.body.readUtf8()
            assertTrue(nowBody, nowBody.contains("\"submission_client\":\"CosBeats\""))

            server.enqueue(MockResponse().setResponseCode(200).setBody("""{"status":"ok"}"""))
            assertTrue(
                ListenBrainzManager.submitFinished(
                    token = "token",
                    song = song,
                    startMs = 0,
                    endMs = 180_000,
                    apiUrl = endpoint,
                ),
            )
            val finishedBody = server.takeRequest().body.readUtf8()
            assertTrue(finishedBody, finishedBody.contains("\"submission_client\":\"CosBeats\""))
        } finally {
            server.shutdown()
        }
    }
}
