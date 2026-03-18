package com.example.quranicthreads.data.settings

import android.content.Context
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.quranicthreads.data.model.RecentReadingPosition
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
        val recentPositions = stringPreferencesKey("recent_positions")
    }

    val readingPosition: Flow<ReadingPosition> = context.readingPositionDataStore.data.map { prefs ->
        ReadingPosition(
            surahNumber = prefs[Keys.lastReadSurah] ?: 1,
            ayahNumber = prefs[Keys.lastReadAyah] ?: 1,
            lastReadTimestamp = prefs[Keys.lastReadTimestamp] ?: 0L,
            studyDayKeys = prefs[Keys.studyDayKeys] ?: emptySet(),
            recentPositions = parseRecentPositions(
                encoded = prefs[Keys.recentPositions],
                fallbackSurah = prefs[Keys.lastReadSurah] ?: 1,
                fallbackAyah = prefs[Keys.lastReadAyah] ?: 1,
                fallbackTimestamp = prefs[Keys.lastReadTimestamp] ?: 0L,
            ),
        )
    }

    suspend fun updateReadingPosition(surahNumber: Int, ayahNumber: Int) {
        context.readingPositionDataStore.edit { prefs ->
            val today = LocalDate.now()
            val timestamp = System.currentTimeMillis()
            val retainedStudyDays = (prefs[Keys.studyDayKeys] ?: emptySet())
                .mapNotNull { value -> runCatching { LocalDate.parse(value) }.getOrNull() }
                .filter { storedDate -> !storedDate.isBefore(today.minusDays(20)) }
                .map { date -> date.toString() }
                .toMutableSet()
            retainedStudyDays += today.toString()
            val recentPositions = parseRecentPositions(
                encoded = prefs[Keys.recentPositions],
                fallbackSurah = prefs[Keys.lastReadSurah] ?: 1,
                fallbackAyah = prefs[Keys.lastReadAyah] ?: 1,
                fallbackTimestamp = prefs[Keys.lastReadTimestamp] ?: 0L,
            )
                .filterNot { it.surahNumber == surahNumber }
                .toMutableList()
            recentPositions.add(
                0,
                RecentReadingPosition(
                    surahNumber = surahNumber,
                    ayahNumber = ayahNumber,
                    lastReadTimestamp = timestamp,
                ),
            )

            prefs[Keys.lastReadSurah] = surahNumber
            prefs[Keys.lastReadAyah] = ayahNumber
            prefs[Keys.lastReadTimestamp] = timestamp
            prefs[Keys.studyDayKeys] = retainedStudyDays
            prefs[Keys.recentPositions] = encodeRecentPositions(recentPositions.take(MAX_RECENT_POSITIONS))
        }
    }

    suspend fun getCurrentReadingPosition(): ReadingPosition = readingPosition.first()

    suspend fun restoreReadingPosition(position: ReadingPosition) {
        context.readingPositionDataStore.edit { prefs ->
            prefs[Keys.lastReadSurah] = position.surahNumber
            prefs[Keys.lastReadAyah] = position.ayahNumber
            prefs[Keys.lastReadTimestamp] = position.lastReadTimestamp
            prefs[Keys.studyDayKeys] = position.studyDayKeys
            prefs[Keys.recentPositions] = encodeRecentPositions(position.recentPositions.take(MAX_RECENT_POSITIONS))
        }
    }

    private fun parseRecentPositions(
        encoded: String?,
        fallbackSurah: Int,
        fallbackAyah: Int,
        fallbackTimestamp: Long,
    ): List<RecentReadingPosition> {
        val parsed = encoded
            ?.split(';')
            ?.mapNotNull { item ->
                val parts = item.split('|')
                if (parts.size != 3) return@mapNotNull null
                val surah = parts[0].toIntOrNull() ?: return@mapNotNull null
                val ayah = parts[1].toIntOrNull() ?: return@mapNotNull null
                val timestamp = parts[2].toLongOrNull() ?: 0L
                RecentReadingPosition(
                    surahNumber = surah,
                    ayahNumber = ayah,
                    lastReadTimestamp = timestamp,
                )
            }
            ?.sortedByDescending { it.lastReadTimestamp }
            ?.distinctBy { it.surahNumber }
            ?.take(MAX_RECENT_POSITIONS)
            .orEmpty()

        return if (parsed.isNotEmpty()) {
            parsed
        } else if (fallbackTimestamp > 0L) {
            listOf(
                RecentReadingPosition(
                    surahNumber = fallbackSurah,
                    ayahNumber = fallbackAyah,
                    lastReadTimestamp = fallbackTimestamp,
                ),
            )
        } else {
            emptyList()
        }
    }

    private fun encodeRecentPositions(positions: List<RecentReadingPosition>): String {
        return positions.joinToString(";") { position ->
            "${position.surahNumber}|${position.ayahNumber}|${position.lastReadTimestamp}"
        }
    }

    private companion object {
        const val MAX_RECENT_POSITIONS = 5
    }
}
