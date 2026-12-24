/*
 * Copyright (C) 2026 CosBeats Project
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.cosbeats.music

/**
 * Public web pages linked from Settings › About.
 *
 * [SOURCE] is how the app gives every recipient the Corresponding Source that
 * GPL-3.0 entitles them to; [PRIVACY] backs the privacy policy link on the
 * Play listing and the About dialog.
 */
object AppLinks {
    /** Public source repository. */
    const val SOURCE = "https://github.com/sudhirphaugat/CosBeats"

    /** Publicly hosted privacy policy. */
    const val PRIVACY = "https://cosbeats-privacy.vercel.app/"

    /** Third-party notices, kept beside the source. */
    val NOTICES: String get() = "$SOURCE/blob/main/NOTICE.md"

    /** GNU GPL v3.0 license text, kept beside the source. */
    val LICENSE: String get() = "$SOURCE/blob/main/LICENSE"
}
