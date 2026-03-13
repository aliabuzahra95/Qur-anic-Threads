package com.example.quranicthreads.data.settings

import android.content.Context
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.quranicthreads.data.model.ReadingPosition
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

private val Context.readingPositionDataStore by preferencesDataStore(name = "reading_position")

class ReadingPositionStore(private val context: Context) {
    private object Keys {
        val lastReadSurah = intPreferencesKey("last_read_surah")
        val lastReadAyah = intPreferencesKey("last_read_ayah")
        val lastReadTimestamp = longPreferencesKey("last_read_timestamp")
        val studyDayKeys = stringSetPreferencesKey("study_day_keys")
    }

    val readingPosition: Flow<ReadingPosition> = context.readingPositionDataStore.data.map { prefs ->
        ReadingPosition(
            surahNumber = prefs[Keys.lastReadSurah] ?: 1,
            ayahNumber = prefs[Keys.lastReadAyah] ?: 1,
            lastReadTimestamp = prefs[Keys.lastReadTimestamp] ?: 0L,
            studyDayKeys = prefs[Keys.studyDayKeys] ?: emptySet(),
        )
    }

    suspend fun updateReadingPosition(surahNumber: Int, ayahNumber: Int) {
        context.readingPositionDataStore.edit { prefs ->
            val today = LocalDate.now()
            val retainedStudyDays = (prefs[Keys.studyDayKeys] ?: emptySet())
                .mapNotNull { value -> runCatching { LocalDate.parse(value) }.getOrNull() }
                .filter { storedDate -> !storedDate.isBefore(today.minusDays(20)) }
                .map { date -> date.toString() }
                .toMutableSet()
            retainedStudyDays += today.toString()

            prefs[Keys.lastReadSurah] = surahNumber
            prefs[Keys.lastReadAyah] = ayahNumber
            prefs[Keys.lastReadTimestamp] = System.currentTimeMillis()
            prefs[Keys.studyDayKeys] = retainedStudyDays
        }
    }

    suspend fun getCurrentReadingPosition(): ReadingPosition = readingPosition.first()

    suspend fun restoreReadingPosition(position: ReadingPosition) {
        context.readingPositionDataStore.edit { prefs ->
            prefs[Keys.lastReadSurah] = position.surahNumber
            prefs[Keys.lastReadAyah] = position.ayahNumber
            prefs[Keys.lastReadTimestamp] = position.lastReadTimestamp
            prefs[Keys.studyDayKeys] = position.studyDayKeys
        }
    }
}
