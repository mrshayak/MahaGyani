package com.example.core

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.mahaDataStore by preferencesDataStore(name = "mahagyani_prefs")

data class ByokSettings(
    val activeProvider: String = "server_gemini", // server_gemini | gemini | openai | anthropic
    val geminiKey: String = "",
    val openaiKey: String = "",
    val anthropicKey: String = "",
    val preferredLang: String = "en",
    val themeMode: String = "system", // system | light | dark
) {
    val isByokActive: Boolean
        get() = when (activeProvider) {
            "gemini" -> geminiKey.isNotBlank()
            "openai" -> openaiKey.isNotBlank()
            "anthropic" -> anthropicKey.isNotBlank()
            else -> false
        }

    fun activeByokKey(): String = when (activeProvider) {
        "gemini" -> geminiKey
        "openai" -> openaiKey
        "anthropic" -> anthropicKey
        else -> ""
    }
}

class ByokPreferences(private val context: Context) {
    private object Keys {
        val ACTIVE_PROVIDER = stringPreferencesKey("active_provider")
        val GEMINI_KEY = stringPreferencesKey("gemini_api_key")
        val OPENAI_KEY = stringPreferencesKey("openai_api_key")
        val ANTHROPIC_KEY = stringPreferencesKey("anthropic_api_key")
        val PREFERRED_LANG = stringPreferencesKey("preferred_lang")
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }

    val settings: Flow<ByokSettings> = context.mahaDataStore.data.map { prefs ->
        ByokSettings(
            activeProvider = prefs[Keys.ACTIVE_PROVIDER] ?: "server_gemini",
            geminiKey = prefs[Keys.GEMINI_KEY] ?: "",
            openaiKey = prefs[Keys.OPENAI_KEY] ?: "",
            anthropicKey = prefs[Keys.ANTHROPIC_KEY] ?: "",
            preferredLang = prefs[Keys.PREFERRED_LANG] ?: "en",
            themeMode = prefs[Keys.THEME_MODE] ?: "system",
        )
    }

    suspend fun saveLanguage(lang: String) {
        context.mahaDataStore.edit { it[Keys.PREFERRED_LANG] = lang }
    }

    suspend fun saveThemeMode(mode: String) {
        context.mahaDataStore.edit { it[Keys.THEME_MODE] = mode }
    }

    suspend fun saveProviderConfig(
        activeProvider: String,
        geminiKey: String,
        openaiKey: String,
        anthropicKey: String,
    ) {
        context.mahaDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_PROVIDER] = activeProvider
            prefs[Keys.GEMINI_KEY] = geminiKey.trim()
            prefs[Keys.OPENAI_KEY] = openaiKey.trim()
            prefs[Keys.ANTHROPIC_KEY] = anthropicKey.trim()
        }
    }
}
