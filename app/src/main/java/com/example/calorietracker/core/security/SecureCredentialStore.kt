package com.example.calorietracker.core.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.example.calorietracker.data.local.prefs.ApiConfig
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.KeyStoreException
import java.security.ProviderException
import kotlinx.coroutines.CancellationException

class CredentialStoreReset : Exception()

class CredentialStoreUnavailable(cause: Throwable) : Exception(cause)

class SecureCredentialStore
internal constructor(
    private val context: Context,
    private val fileName: String,
    private val alias: String,
) {
    constructor(
        context: Context
    ) : this(context, "vision_credentials", MasterKey.DEFAULT_MASTER_KEY_ALIAS)

    private var encrypted: SharedPreferences? = null

    private fun open(): SharedPreferences {
        val master =
            MasterKey.Builder(context, alias).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        return EncryptedSharedPreferences.create(
            context,
            fileName,
            master,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    // Only this file uses the app's default AndroidX master key.
    private fun rebuild() {
        encrypted = null
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        check(context.deleteSharedPreferences(fileName))
        ks.deleteEntry(alias)
        encrypted = open()
    }

    @Synchronized
    private fun <T> access(action: (SharedPreferences) -> T): T {
        try {
            return action(encrypted ?: open().also { encrypted = it })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Do not destroy credentials on a transient storage or keystore service failure.
            val causes = generateSequence<Throwable>(e) { it.cause }.toList()
            if (
                causes.any { it is KeyStoreException || it is ProviderException } ||
                    causes.none { it is GeneralSecurityException || it is SecurityException }
            )
                throw CredentialStoreUnavailable(e)
            try {
                rebuild()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                throw CredentialStoreUnavailable(failure)
            }
            // Deliberately do not retry a write with a key from before the reset.
            throw CredentialStoreReset()
        }
    }

    private fun slot(c: ApiConfig) = "${c.gemini}|${c.url.trimEnd('/')}"

    fun key(c: ApiConfig) = access { it.getString(slot(c), null).orEmpty() }

    fun save(c: ApiConfig, value: String) = access {
        check(it.edit().putString(slot(c), value.ifBlank { null }).commit())
    }
}
