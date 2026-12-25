package com.chataven.android.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.SecureRandom
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class EncryptedTokenStore @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs: SharedPreferences = EncryptedSharedPreferences.create(
        context,
        "chataven_secure_vault",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    fun getOrCreateBridgeToken(): String {
        val existing = prefs.getString(KEY_BRIDGE_TOKEN, null)
        if (!existing.isNullOrBlank()) return existing
        val bytes = ByteArray(32)
        SecureRandom().nextBytes(bytes)
        val token = bytes.joinToString("") { "%02x".format(it) }
        prefs.edit().putString(KEY_BRIDGE_TOKEN, token).apply()
        return token
    }

    var isGoogleAuthenticated: Boolean
        get() = prefs.getBoolean(KEY_GOOGLE_AUTH, false)
        set(value) = prefs.edit().putBoolean(KEY_GOOGLE_AUTH, value).apply()

    var googleAccountName: String
        get() = prefs.getString(KEY_GOOGLE_NAME, "") ?: ""
        set(value) = prefs.edit().putString(KEY_GOOGLE_NAME, value).apply()

    var googleAccountEmail: String
        get() = prefs.getString(KEY_GOOGLE_EMAIL, "") ?: ""
        set(value) = prefs.edit().putString(KEY_GOOGLE_EMAIL, value).apply()

    var githubToken: String?
        get() = prefs.getString(KEY_GITHUB_TOKEN, null)?.takeIf { it.isNotBlank() }
        set(value) = prefs.edit().putString(KEY_GITHUB_TOKEN, value ?: "").apply()

    var githubUsername: String
        get() = prefs.getString(KEY_GITHUB_USER, "") ?: ""
        set(value) = prefs.edit().putString(KEY_GITHUB_USER, value).apply()

    var imageApiKey: String?
        get() = prefs.getString(KEY_IMAGE_API, null)?.takeIf { it.isNotBlank() }
        set(value) = prefs.edit().putString(KEY_IMAGE_API, value ?: "").apply()

    fun signOutGoogle() {
        prefs.edit()
            .putBoolean(KEY_GOOGLE_AUTH, false)
            .remove(KEY_GOOGLE_NAME)
            .remove(KEY_GOOGLE_EMAIL)
            .apply()
    }

    companion object {
        private const val KEY_BRIDGE_TOKEN = "bridge_bearer_token"
        private const val KEY_GOOGLE_AUTH = "google_authenticated"
        private const val KEY_GOOGLE_NAME = "google_account_name"
        private const val KEY_GOOGLE_EMAIL = "google_account_email"
        private const val KEY_GITHUB_TOKEN = "github_token"
        private const val KEY_GITHUB_USER = "github_user"
        private const val KEY_IMAGE_API = "image_api_key"
    }
}
