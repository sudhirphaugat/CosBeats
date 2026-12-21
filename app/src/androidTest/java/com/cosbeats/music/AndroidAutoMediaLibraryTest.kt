package com.cosbeats.music

import android.content.ComponentName
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaBrowser
import androidx.media3.session.SessionToken
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.cosbeats.music.playback.PlaybackService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@OptIn(UnstableApi::class)
@RunWith(AndroidJUnit4::class)
class AndroidAutoMediaLibraryTest {

    private lateinit var mediaBrowser: MediaBrowser
    private val searchLatch = CountDownLatch(1)

    private val searchListener = object : MediaBrowser.Listener {
        override fun onSearchResultChanged(
            browser: MediaBrowser,
            query: String,
            itemCount: Int,
            params: androidx.media3.session.MediaLibraryService.LibraryParams?,
        ) {
            if (query == "Adele") searchLatch.countDown()
        }
    }

    @Before
    fun setup() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val latch = CountDownLatch(1)
        var browserInstance: MediaBrowser? = null
        var failure: Throwable? = null

        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val future = MediaBrowser.Builder(context, token)
                .setListener(searchListener)
                .buildAsync()
            future.addListener(
                {
                    runCatching { future.get() }
                        .onSuccess { browserInstance = it }
                        .onFailure { failure = it }
                    latch.countDown()
                },
                { command -> command.run() },
            )
        }

        assertTrue("MediaBrowser connection timed out", latch.await(10, TimeUnit.SECONDS))
        failure?.let { throw AssertionError("MediaBrowser connection failed", it) }
        assertNotNull("MediaBrowser instance must not be null", browserInstance)
        mediaBrowser = browserInstance!!
    }

    @After
    fun tearDown() {
        if (::mediaBrowser.isInitialized) {
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                mediaBrowser.release()
            }
        }
    }

    @Test
    fun testGetLibraryRoot() = runBlocking {
        val rootResult = withContext(Dispatchers.IO) {
            mediaBrowser.getLibraryRoot(/* params = */ null).await()
        }
        assertNotNull("Library root result must not be null", rootResult)
        assertNotNull("Library root item must not be null", rootResult.value)
        assertEquals("root", rootResult.value?.mediaId)
        assertTrue("Root must be browsable", rootResult.value?.mediaMetadata?.isBrowsable == true)
    }

    @Test
    fun testGetTopLevelChildren() = runBlocking {
        val childrenResult = withContext(Dispatchers.IO) {
            mediaBrowser.getChildren("root", /* page = */ 0, /* pageSize = */ 20, /* params = */ null).await()
        }
        assertNotNull("Children result must not be null", childrenResult)
        val items = childrenResult.value
        assertNotNull("Children list must not be null", items)
        assertTrue("Top-level children must not be empty", items!!.isNotEmpty())

        val ids = items.map { it.mediaId }
        // Auto normally accepts four root tabs. Account-specific folders are
        // nested under "library"; "more" is the fourth tab when the host allows
        // it. A host that sends a smaller root limit drops "more" and keeps
        // Downloads/Local music inside "library".
        assertEquals(
            "Root must expose the Android Auto tabs",
            listOf("quick_picks", "recents", "library", "more"),
            ids,
        )
        items.forEach {
            assertTrue("Root child ${it.mediaId} must be browsable", it.mediaMetadata.isBrowsable == true)
        }
    }

    @Test
    fun testLibraryAndMoreFolders() = runBlocking {
        val library = withContext(Dispatchers.IO) {
            mediaBrowser.getChildren("library", 0, 20, null).await()
        }
        val libraryIds = library.value?.map { it.mediaId }.orEmpty()
        assertTrue("Library must contain liked songs", "liked" in libraryIds)
        assertTrue("Library must contain playlists", "playlists" in libraryIds)

        val more = withContext(Dispatchers.IO) {
            mediaBrowser.getChildren("more", 0, 20, null).await()
        }
        val moreIds = more.value?.map { it.mediaId }.orEmpty()
        assertTrue("More must contain downloads", "downloads" in moreIds)
        assertTrue("More must contain local music", "local_music" in moreIds)
    }

    @Test
    fun testGetItem() = runBlocking {
        for (id in listOf("quick_picks", "recents", "library", "more", "liked", "playlists")) {
            val itemResult = withContext(Dispatchers.IO) {
                mediaBrowser.getItem(id).await()
            }
            assertNotNull("Item result for $id must not be null", itemResult)
            assertNotNull("Item for $id must not be null", itemResult.value)
            assertEquals(id, itemResult.value?.mediaId)
        }
    }

    @Test
    fun testPaginationBoundaries() = runBlocking {
        val firstPage = withContext(Dispatchers.IO) {
            mediaBrowser.getChildren("root", 0, 2, null).await()
        }
        assertNotNull(firstPage.value)
        assertTrue(firstPage.value!!.size <= 2)

        val outOfRange = withContext(Dispatchers.IO) {
            mediaBrowser.getChildren("root", 99, 20, null).await()
        }
        assertNotNull(outOfRange.value)
        assertTrue(outOfRange.value!!.isEmpty())
    }

    @Test
    fun testSearchAndGetSearchResult() = runBlocking {
        withContext(Dispatchers.IO) {
            mediaBrowser.search("Adele", null).await()
        }

        // onSearchResultChanged is delivered on the application looper; the
        // listener is registered in setup, so this verifies the callback path
        // rather than sleeping without a listener.
        assertTrue("Search result notification timed out", searchLatch.await(15, TimeUnit.SECONDS))

        val results = withContext(Dispatchers.IO) {
            mediaBrowser.getSearchResult("Adele", 0, 10, null).await()
        }
        assertNotNull("Search result should not be null", results)
        assertNotNull("Search result items should not be null", results.value)
    }
}
