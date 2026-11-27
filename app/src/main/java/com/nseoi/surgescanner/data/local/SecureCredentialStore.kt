package com.nseoi.surgescanner.data.local

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.nseoi.surgescanner.util.Constants

/**
 * Android Keystore-backed encrypted storage for Dhan credentials.
 * Never log tokens. Never hardcode tokens.
 */
class SecureCredentialStore(context: Context) {

    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val prefs = EncryptedSharedPreferences.create(
        context,
        Constants.PREFS_NAME,
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    fun saveCredentials(clientId: String, accessToken: String) {
        prefs.edit()
            .putString(Constants.KEY_CLIENT_ID, clientId.trim())
            .putString(Constants.KEY_ACCESS_TOKEN, accessToken.trim())
            .apply()
    }

    fun getClientId(): String? = prefs.getString(Constants.KEY_CLIENT_ID, null)

    fun getAccessToken(): String? = prefs.getString(Constants.KEY_ACCESS_TOKEN, null)

    fun hasCredentials(): Boolean {
        val id = getClientId()
        val token = getAccessToken()
        return !id.isNullOrBlank() && !token.isNullOrBlank()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }
}
