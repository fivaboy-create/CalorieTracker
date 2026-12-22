package com.example.calorietracker.data.local.prefs

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map

private val Context.preferences by preferencesDataStore("tracker")

data class ApiConfig(
    val gemini: Boolean = false,
    val url: String =
        if (gemini) "https://generativelanguage.googleapis.com" else "https://api.openai.com",
    val model: String = if (gemini) "gemini-2.5-flash" else "gpt-4o-mini",
)

class AppPreferencesDataStore(context: Context) {
    private val store = context.preferences
    private val provider = booleanPreferencesKey("gemini")
    private val url = stringPreferencesKey("url")
    private val model = stringPreferencesKey("model")
    private val unit = booleanPreferencesKey("kj")
    val config =
        store.data.map {
            val defaults = ApiConfig(it[provider] ?: false)
            defaults.copy(url = it[url] ?: defaults.url, model = it[model] ?: defaults.model)
        }
    val kj = store.data.map { it[unit] ?: false }

    suspend fun setKj(v: Boolean) {
        store.edit { it[unit] = v }
    }

    suspend fun save(c: ApiConfig) {
        store.edit {
            it[provider] = c.gemini
            it[url] = c.url
            it[model] = c.model
        }
    }

    suspend fun onboard() {
        store.edit { it[booleanPreferencesKey("onboarded")] = true }
    }
}
