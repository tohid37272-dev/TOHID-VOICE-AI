package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AppSettings
import com.example.domain.model.AudioFormat
import com.example.domain.model.SupportedLanguage
import com.example.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "tohid_voice_prefs")

class PreferencesManager(
    private val context: Context,
    private val cryptoHelper: CryptoHelper,
    private val customDataStore: DataStore<Preferences>? = null
) {
    private val store: DataStore<Preferences>
        get() = customDataStore ?: context.dataStore
    private object Keys {
        val SERVER_URL = stringPreferencesKey("server_url")
        val ENCRYPTED_API_TOKEN = stringPreferencesKey("encrypted_api_token")
        val DEMO_MODE_ENABLED = booleanPreferencesKey("demo_mode_enabled")
        val PREFERRED_LANGUAGE = stringPreferencesKey("preferred_language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DEFAULT_FORMAT = stringPreferencesKey("default_format")
        val AUTO_SAVE_HISTORY = booleanPreferencesKey("auto_save_history")
    }

    val settingsFlow: Flow<AppSettings> = store.data.map { prefs ->
        val tokenEncrypted = prefs[Keys.ENCRYPTED_API_TOKEN].orEmpty()
        AppSettings(
            serverUrl = prefs[Keys.SERVER_URL].orEmpty(),
            hasApiToken = tokenEncrypted.isNotBlank(),
            demoModeEnabled = prefs[Keys.DEMO_MODE_ENABLED] ?: true,
            preferredLanguage = SupportedLanguage.fromCode(
                prefs[Keys.PREFERRED_LANGUAGE] ?: SupportedLanguage.BENGALI.code
            ),
            themeMode = ThemeMode.entries.firstOrNull {
                it.name == prefs[Keys.THEME_MODE]
            } ?: ThemeMode.OBSIDIAN_DARK,
            defaultFormat = AudioFormat.entries.firstOrNull {
                it.name == prefs[Keys.DEFAULT_FORMAT]
            } ?: AudioFormat.WAV,
            autoSaveHistory = prefs[Keys.AUTO_SAVE_HISTORY] ?: true
        )
    }

    suspend fun getDecryptedApiToken(): String {
        val prefs = store.data.first()
        val encrypted = prefs[Keys.ENCRYPTED_API_TOKEN].orEmpty()
        return cryptoHelper.decrypt(encrypted)
    }

    suspend fun updateServerConfig(serverUrl: String, plainApiToken: String?) {
        val normalized = serverUrl.trim().trimEnd('/')
        store.edit { prefs ->
            prefs[Keys.SERVER_URL] = normalized
            if (plainApiToken != null) {
                if (plainApiToken.isBlank()) {
                    prefs.remove(Keys.ENCRYPTED_API_TOKEN)
                } else {
                    prefs[Keys.ENCRYPTED_API_TOKEN] = cryptoHelper.encrypt(plainApiToken.trim())
                }
            }
        }
    }

    suspend fun clearApiToken() {
        store.edit { prefs ->
            prefs.remove(Keys.ENCRYPTED_API_TOKEN)
        }
    }

    suspend fun setDemoModeEnabled(enabled: Boolean) {
        store.edit { prefs ->
            prefs[Keys.DEMO_MODE_ENABLED] = enabled
        }
    }

    suspend fun setPreferredLanguage(language: SupportedLanguage) {
        store.edit { prefs ->
            prefs[Keys.PREFERRED_LANGUAGE] = language.code
        }
    }

    suspend fun setThemeMode(themeMode: ThemeMode) {
        store.edit { prefs ->
            prefs[Keys.THEME_MODE] = themeMode.name
        }
    }

    suspend fun setDefaultFormat(format: AudioFormat) {
        store.edit { prefs ->
            prefs[Keys.DEFAULT_FORMAT] = format.name
        }
    }

    suspend fun setAutoSaveHistory(enabled: Boolean) {
        store.edit { prefs ->
            prefs[Keys.AUTO_SAVE_HISTORY] = enabled
        }
    }
}
