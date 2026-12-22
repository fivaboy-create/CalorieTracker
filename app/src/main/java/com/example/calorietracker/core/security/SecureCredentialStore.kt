package com.example.calorietracker.core.security

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.example.calorietracker.data.local.prefs.ApiConfig

class SecureCredentialStore(private val context: Context) {
    private val encrypted by lazy {
        val master = MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        EncryptedSharedPreferences.create(
            context,
            "vision_credentials",
            master,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    // Credentials never follow a change of endpoint.
    private fun slot(c: ApiConfig) = "${c.gemini}|${c.url.trimEnd('/')}"

    fun key(c: ApiConfig) = encrypted.getString(slot(c), null).orEmpty()

    fun save(c: ApiConfig, value: String) {
        check(encrypted.edit().putString(slot(c), value.ifBlank { null }).commit())
    }
}
