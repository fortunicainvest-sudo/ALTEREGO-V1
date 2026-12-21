package com.alterego.devicecontrol.model

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * La clé de l'utilisateur ne quitte jamais l'appareil, sauf pour l'appel direct à l'API du
 * fournisseur choisi — jamais vers un serveur à nous (il n'y en a pas). Chiffrée via Android
 * Keystore, pas de simple SharedPreferences en clair.
 */
class ApiKeyStore(context: Context) {
    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val prefs = EncryptedSharedPreferences.create(
        context,
        "hh-secure-prefs",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    fun save(apiKey: String) = prefs.edit().putString(KEY_API_KEY, apiKey).apply()

    fun get(): String? = prefs.getString(KEY_API_KEY, null)

    fun isConfigured(): Boolean = !get().isNullOrBlank()

    fun clear() = prefs.edit().remove(KEY_API_KEY).apply()

    private companion object {
        const val KEY_API_KEY = "api_key"
    }
}
