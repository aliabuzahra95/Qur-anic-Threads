package com.example.quranicthreads.data.settings

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.quranicthreads.data.model.ArabicFontSizeOption
import com.example.quranicthreads.data.model.ReaderSettings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.readerDataStore by preferencesDataStore(name = "reader_settings")

class ReaderSettingsStore(private val context: Context) {
    private object Keys {
        val arabicFontSize = stringPreferencesKey("arabic_font_size")
        val showTranslation = booleanPreferencesKey("show_translation")
        val tajweedEnabled = booleanPreferencesKey("tajweed_enabled")
        val lastAudioReciterId = stringPreferencesKey("last_audio_reciter_id")
    }

    val settings: Flow<ReaderSettings> = context.readerDataStore.data.map { prefs ->
        ReaderSettings(
            fontSize = prefs[Keys.arabicFontSize]
                ?.let(ArabicFontSizeOption::valueOf)
                ?: ReaderSettings().fontSize,
            showTranslation = prefs[Keys.showTranslation] ?: ReaderSettings().showTranslation,
            tajweedEnabled = prefs[Keys.tajweedEnabled] ?: ReaderSettings().tajweedEnabled,
        )
    }

    suspend fun updateFontSize(size: ArabicFontSizeOption) {
        update { it[Keys.arabicFontSize] = size.name }
    }

    suspend fun updateShowTranslation(enabled: Boolean) {
        update { it[Keys.showTranslation] = enabled }
    }

    suspend fun updateTajweed(enabled: Boolean) {
        update { it[Keys.tajweedEnabled] = enabled }
    }

    suspend fun getCurrentSettings(): ReaderSettings = settings.first()

    suspend fun getLastAudioReciterId(): Int? {
        return context.readerDataStore.data.first()[Keys.lastAudioReciterId]?.toIntOrNull()
    }

    suspend fun updateLastAudioReciterId(reciterId: Int) {
        update { it[Keys.lastAudioReciterId] = reciterId.toString() }
    }

    suspend fun restoreSettings(restored: ReaderSettings) {
        context.readerDataStore.edit { prefs ->
            prefs[Keys.arabicFontSize] = restored.fontSize.name
            prefs[Keys.showTranslation] = restored.showTranslation
            prefs[Keys.tajweedEnabled] = restored.tajweedEnabled
        }
    }

    private suspend fun update(transform: suspend (MutablePreferencesWrapper) -> Unit) {
        context.readerDataStore.edit { prefs ->
            transform(MutablePreferencesWrapper(prefs))
        }
    }

    class MutablePreferencesWrapper(private val preferences: androidx.datastore.preferences.core.MutablePreferences) {
        operator fun <T> set(key: Preferences.Key<T>, value: T) {
            preferences[key] = value
        }
    }
}
