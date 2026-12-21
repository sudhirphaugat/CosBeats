package com.cosbeats.music.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/*
 * Semantic names for the app's typography. Screens should pick a role from
 * here rather than a raw Material slot or an inline copy() of one, so Home,
 * Explore, Library, and the player all read the same kind of text the same way.
 *
 * The values themselves live in the app's Theme.kt, which supplies these
 * Material slots to both the app and sharedUi.
 */

/** Screen titles: Home greeting, Explore, Library, detail headers. */
val Typography.pageTitle get() = displayLarge

/** Large editorial cover title, e.g. a Curated poster. */
val Typography.featureTitle get() = displaySmall

/** Shelf and group headings, e.g. "Recently Played" or "Top Artists". */
val Typography.sectionTitle get() = headlineMedium

/** Supporting line under a section heading. */
val Typography.sectionSubtitle get() = bodyMedium

/** Large song title over artwork, e.g. the Listen Now card. */
val Typography.heroTitle get() = titleLarge

/** Song title on a full-width list row. */
val Typography.rowTitle get() = titleMedium

/** Title under a square shelf card, or a compact row inside a card. */
val Typography.cardTitle get() = titleSmall

/** Artist or subtitle on a full-width list row. */
val Typography.rowArtist get() = bodyMedium

/** Artist or subtitle under a shelf card or compact row. */
val Typography.cardArtist get() = bodySmall

/** Buttons and "Show all" links. */
val Typography.actionLabel get() = labelLarge

/** Durations, counts, and other compact metadata. */
val Typography.metaText get() = labelMedium

/** Small badges and inline captions. */
val Typography.microText get() = labelSmall

/** All-caps overline used by the Replay capsule and other compact tags. */
val Typography.overline get() = labelSmall.copy(
    fontSize = 9.sp,
    lineHeight = 12.sp,
    fontWeight = FontWeight.W700,
    letterSpacing = 0.8.sp,
)
