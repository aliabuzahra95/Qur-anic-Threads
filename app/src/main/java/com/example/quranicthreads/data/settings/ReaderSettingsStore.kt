package com.example.quranicthreads.data.settings

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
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
        val arabicFontPercent = intPreferencesKey("arabic_font_percent")
        val translationFontPercent = intPreferencesKey("translation_font_percent")
        val showTranslation = booleanPreferencesKey("show_translation")
        val tajweedEnabled = booleanPreferencesKey("tajweed_enabled")
        val tajweedFullDownloadRequested = booleanPreferencesKey("tajweed_full_download_requested")
        val lastAudioReciterId = stringPreferencesKey("last_audio_reciter_id")
    }

    val settings: Flow<ReaderSettings> = context.readerDataStore.data.map { prefs ->
        val legacyFont = prefs[Keys.arabicFontSize]
            ?.let { stored -> runCatching { ArabicFontSizeOption.valueOf(stored) }.getOrNull() }
            ?: ReaderSettings().fontSize
        ReaderSettings(
            arabicFontPercent = ReaderSettings.clampPercent(
                prefs[Keys.arabicFontPercent] ?: legacyFont.toPercent(),
            ),
            translationFontPercent = ReaderSettings.clampPercent(
                prefs[Keys.translationFontPercent] ?: ReaderSettings().translationFontPercent,
            ),
            showTranslation = prefs[Keys.showTranslation] ?: ReaderSettings().showTranslation,
            tajweedEnabled = prefs[Keys.tajweedEnabled] ?: ReaderSettings().tajweedEnabled,
        )
    }

    suspend fun updateFontSize(size: ArabicFontSizeOption) {
        updateArabicFontPercent(size.toPercent())
    }

    suspend fun updateArabicFontPercent(percent: Int) {
        val clamped = ReaderSettings.clampPercent(percent)
        update {
            it[Keys.arabicFontPercent] = clamped
            it[Keys.arabicFontSize] = ArabicFontSizeOption.fromPercent(clamped).name
        }
    }

    suspend fun updateTranslationFontPercent(percent: Int) {
        val clamped = ReaderSettings.clampPercent(percent)
        update { it[Keys.translationFontPercent] = clamped }
    }

    suspend fun updateShowTranslation(enabled: Boolean) {
        update { it[Keys.showTranslation] = enabled }
    }

    suspend fun updateTajweed(enabled: Boolean) {
        update { it[Keys.tajweedEnabled] = enabled }
    }

    suspend fun isTajweedFullDownloadRequested(): Boolean {
        return context.readerDataStore.data.first()[Keys.tajweedFullDownloadRequested] ?: false
    }

    suspend fun setTajweedFullDownloadRequested(requested: Boolean) {
        update { it[Keys.tajweedFullDownloadRequested] = requested }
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
            prefs[Keys.arabicFontPercent] = ReaderSettings.clampPercent(restored.arabicFontPercent)
            prefs[Keys.translationFontPercent] = ReaderSettings.clampPercent(restored.translationFontPercent)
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

private fun ArabicFontSizeOption.toPercent(): Int {
    return when (this) {
        ArabicFontSizeOption.XS -> 70
        ArabicFontSizeOption.S -> 85
        ArabicFontSizeOption.M -> 100
        ArabicFontSizeOption.L -> 115
        ArabicFontSizeOption.XL -> 130
    }
}
