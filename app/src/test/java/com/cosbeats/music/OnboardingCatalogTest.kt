package com.cosbeats.music

import com.cosbeats.music.ui.onboarding.OnboardingCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingCatalogTest {

    @Test
    fun allLanguagesHaveNonEmptyUniqueArtists() {
        assertTrue(OnboardingCatalog.languages.isNotEmpty())
        for (lang in OnboardingCatalog.languages) {
            val artists = OnboardingCatalog.artistsForLanguages(listOf(lang.code))
            assertTrue("Expected artists for ${lang.code}", artists.size >= 12)
            assertEquals(
                "Duplicate artists found for ${lang.code}",
                artists.size,
                artists.map { it.lowercase() }.distinct().size,
            )
        }
    }

    @Test
    fun multiLanguageSelectionInterleavesAndDeduplicates() {
        val combined = OnboardingCatalog.artistsForLanguages(listOf("hi", "en", "bn"))
        assertEquals(
            "Combined list must not contain case-insensitive duplicates",
            combined.size,
            combined.map { it.lowercase() }.distinct().size,
        )
        // First two positions come round-robin from Hindi and English seeds respectively
        val hiFirst = OnboardingCatalog.artistsForLanguages(listOf("hi")).first()
        val enFirst = OnboardingCatalog.artistsForLanguages(listOf("en")).first()
        assertEquals(hiFirst, combined[0])
        assertEquals(enFirst, combined[1])
    }

    @Test
    fun languageHintForMoodPrefersFirstNonEnglishSelection() {
        assertNull(OnboardingCatalog.languageHintForMood(emptyList()))
        assertNull(OnboardingCatalog.languageHintForMood(listOf("en")))
        assertEquals("Hindi", OnboardingCatalog.languageHintForMood(listOf("en", "hi")))
        assertEquals("Punjabi", OnboardingCatalog.languageHintForMood(listOf("pa", "en")))
    }
}
