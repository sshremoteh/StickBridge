package com.stickbridge.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.stickbridge.domain.model.AppSettings
import com.stickbridge.domain.model.ConversionQuality
import com.stickbridge.domain.model.ThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "stickbridge_settings")

@Singleton
class SettingsDataStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("language")
        val DEFAULT_PUBLISHER = stringPreferencesKey("default_publisher")
        val CONVERSION_QUALITY = stringPreferencesKey("conversion_quality")
        val MAX_PARALLEL = intPreferencesKey("max_parallel_operations")
        val KEEP_ORIGINALS = booleanPreferencesKey("keep_original_files")
        val TELEGRAM_BOT_TOKEN = stringPreferencesKey("telegram_bot_token")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            language = prefs[Keys.LANGUAGE] ?: "system",
            defaultPublisher = prefs[Keys.DEFAULT_PUBLISHER] ?: "StickBridge",
            conversionQuality = prefs[Keys.CONVERSION_QUALITY]?.let { runCatching { ConversionQuality.valueOf(it) }.getOrNull() } ?: ConversionQuality.BALANCED,
            maxParallelOperations = (prefs[Keys.MAX_PARALLEL] ?: 3).coerceIn(1, 6),
            keepOriginalFiles = prefs[Keys.KEEP_ORIGINALS] ?: false,
            telegramBotToken = prefs[Keys.TELEGRAM_BOT_TOKEN] ?: ""
        )
    }

    suspend fun getSettings(): AppSettings = settingsFlow.first()

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setLanguage(language: String) {
        context.settingsDataStore.edit { it[Keys.LANGUAGE] = language }
    }

    suspend fun setDefaultPublisher(publisher: String) {
        context.settingsDataStore.edit { it[Keys.DEFAULT_PUBLISHER] = publisher.trim().ifEmpty { "StickBridge" } }
    }

    suspend fun setConversionQuality(quality: ConversionQuality) {
        context.settingsDataStore.edit { it[Keys.CONVERSION_QUALITY] = quality.name }
    }

    suspend fun setMaxParallelOperations(count: Int) {
        context.settingsDataStore.edit { it[Keys.MAX_PARALLEL] = count.coerceIn(1, 6) }
    }

    suspend fun setKeepOriginalFiles(keep: Boolean) {
        context.settingsDataStore.edit { it[Keys.KEEP_ORIGINALS] = keep }
    }

    suspend fun setTelegramBotToken(token: String) {
        context.settingsDataStore.edit { it[Keys.TELEGRAM_BOT_TOKEN] = token.trim() }
    }
}
