package com.cosbeats.music.auth

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

/**
 * Encrypted-at-rest storage for credentials.
 *
 * Stores network share credentials and the tokens used by optional
 * integrations. None of them is a password stored in plaintext: credentials
 * grant access to their share or account, so they don't go in the plain
 * settings prefs.
 *
 * A restored file whose keyset this device can't unwrap is recreated, and a
 * Keystore that can't be used at all degrades to plain prefs rather than
 * crashing on launch; see [EncryptedPrefs]. Kept out of backups for that
 * reason, in backup_rules.xml and data_extraction_rules.xml.
 */
class AuthStore(context: Context) {

    private val prefs: SharedPreferences =
        EncryptedPrefs.open(context, "cosbeats_auth", "cosbeats_auth_plain")

    /**
     * The WebDAV server password. Encrypted like every other credential here:
     * a backup export carries the server URL and username in plain prefs, but
     * never this.
     */
    var webdavPassword: String?
        get() = prefs.getString(KEY_WEBDAV_PASSWORD, null)
        set(value) = prefs.edit { putString(KEY_WEBDAV_PASSWORD, value) }

    /**
     * The SMB share password. Encrypted like every other credential here:
     * exports carry the server, share and username in plain prefs, but never
     * this.
     */
    var smbPassword: String?
        get() = prefs.getString(KEY_SMB_PASSWORD, null)
        set(value) = prefs.edit { putString(KEY_SMB_PASSWORD, value) }

    /**
     * ListenBrainz user token. Kept out of [com.cosbeats.music.data.settings.AppSettings]'s
     * plain preferences because it is a credential and would otherwise be
     * included in Android auto-backup and in the app's own settings export.
     */
    var listenBrainzToken: String?
        get() = prefs.getString(KEY_LISTENBRAINZ_TOKEN, null)
        set(value) = prefs.edit { putString(KEY_LISTENBRAINZ_TOKEN, value) }

    private companion object {
        const val KEY_WEBDAV_PASSWORD = "webdav_password"
        const val KEY_SMB_PASSWORD = "smb_password"
        const val KEY_LISTENBRAINZ_TOKEN = "listenbrainz_token"
    }
}
