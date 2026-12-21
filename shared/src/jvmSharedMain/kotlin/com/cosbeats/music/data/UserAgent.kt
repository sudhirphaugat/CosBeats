package com.cosbeats.music.data

/**
 * Product token for outbound requests that identify this client.
 *
 * Kept version-free so the shared lyric providers can use it without reaching
 * into the Android app's BuildConfig. Callers that have a version append it
 * themselves.
 */
const val COSBEATS_USER_AGENT = "CosBeatsMusic"
