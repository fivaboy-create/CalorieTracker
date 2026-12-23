package com.example.calorietracker.data.repository

import android.util.Base64
import com.example.calorietracker.core.security.SecureCredentialStore
import com.example.calorietracker.data.local.prefs.*
import com.example.calorietracker.data.remote.NetworkFactory
import com.example.calorietracker.data.remote.provider.*
import com.example.calorietracker.domain.model.*
import java.io.File
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

class MissingKey : Exception()

class VisionRepository(
    private val prefs: AppPreferencesDataStore,
    private val store: SecureCredentialStore,
) {
    private fun provider(config: ApiConfig, key: String): RemoteVision {
        if (key.isBlank()) throw MissingKey()
        return if (config.gemini) GeminiFlashVisionProvider(config, key, NetworkFactory.api)
        else OpenAiCompatibleVisionProvider(config, key, NetworkFactory.api)
    }

    suspend fun key(c: ApiConfig) = withContext(Dispatchers.IO) { store.key(c) }

    suspend fun save(c: ApiConfig, key: String) =
        withContext(Dispatchers.IO) {
            NetworkFactory.endpoint(c)
            store.save(c, key)
            prefs.save(c)
        }

    suspend fun test(c: ApiConfig, key: String) =
        withContext(Dispatchers.IO) {
            NetworkFactory.endpoint(c)
            val start = System.nanoTime()
            provider(c, key).ping()
            (System.nanoTime() - start) / 1_000_000
        }

    suspend fun analyze(d: MealDraft) =
        withContext(Dispatchers.IO) {
            val c = prefs.config.first()
            val vision = provider(c, key(c))
            val base64 =
                Base64.encodeToString(File(checkNotNull(d.image)).readBytes(), Base64.NO_WRAP)
            vision
                .analyzeFoodImage(base64, hintMealType = d.type, userHint = d.userHint)
                .getOrThrow()
                .copy(date = d.date, type = d.type, image = d.image)
        }
}
