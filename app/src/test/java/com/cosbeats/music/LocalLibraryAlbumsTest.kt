package com.cosbeats.music

import com.cosbeats.music.data.library.LocalLibrary
import com.cosbeats.music.data.library.SavedAlbum
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class LocalLibraryAlbumsTest {

    @Before
    fun setUp() {
        LocalLibrary.clearForTest()
    }

    @After
    fun tearDown() {
        LocalLibrary.clearForTest()
    }

    @Test
    fun savingAnAlbumTogglesItBackOut() {
        val album = SavedAlbum(
            browseId = "MPREb_test",
            title = "Test Album",
            subtitle = "Test Artist",
            thumbnailUrl = "https://example.test/cover.jpg",
        )

        assertTrue(LocalLibrary.toggleAlbum(album))
        assertTrue(LocalLibrary.isAlbumSaved(album.browseId))
        assertEquals(listOf(album), LocalLibrary.savedAlbums.value)

        assertFalse(LocalLibrary.toggleAlbum(album))
        assertFalse(LocalLibrary.isAlbumSaved(album.browseId))
        assertEquals(emptyList<SavedAlbum>(), LocalLibrary.savedAlbums.value)
    }

    @Test
    fun albumIdentityIsTheBrowseId() {
        val first = SavedAlbum(
            browseId = "MPREb_test",
            title = "Test Album",
            subtitle = "Test Artist",
        )
        val sameRelease = first.copy(title = "Test Album (Deluxe)")

        assertTrue(LocalLibrary.toggleAlbum(first))
        assertFalse(LocalLibrary.toggleAlbum(sameRelease))
        assertFalse(LocalLibrary.isAlbumSaved(first.browseId))
        assertEquals(emptyList<SavedAlbum>(), LocalLibrary.savedAlbums.value)
    }

    @Test
    fun newestSavedAlbumComesFirst() {
        val first = SavedAlbum("MPREb_one", "One", "Artist")
        val second = SavedAlbum("MPREb_two", "Two", "Artist")

        assertTrue(LocalLibrary.toggleAlbum(first))
        assertTrue(LocalLibrary.toggleAlbum(second))
        assertEquals(listOf(second, first), LocalLibrary.savedAlbums.value)
    }

    @Test
    fun clearForTestEmptiesSavedAlbums() {
        assertTrue(LocalLibrary.toggleAlbum(SavedAlbum("MPREb_test", "Test Album", "Test Artist")))
        LocalLibrary.clearForTest()
        assertFalse(LocalLibrary.isAlbumSaved("MPREb_test"))
        assertEquals(emptyList<SavedAlbum>(), LocalLibrary.savedAlbums.value)
    }
}
