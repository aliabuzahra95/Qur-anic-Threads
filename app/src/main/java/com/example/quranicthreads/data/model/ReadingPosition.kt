package com.example.quranicthreads.data.model

data class RecentReadingPosition(
    val surahNumber: Int,
    val ayahNumber: Int,
    val lastReadTimestamp: Long,
)

data class ReadingPosition(
    val surahNumber: Int = 1,
    val ayahNumber: Int = 1,
    val lastReadTimestamp: Long = 0L,
    val studyDayKeys: Set<String> = emptySet(),
    val recentPositions: List<RecentReadingPosition> = emptyList(),
)
