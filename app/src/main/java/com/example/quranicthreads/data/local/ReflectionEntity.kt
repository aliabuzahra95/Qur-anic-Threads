package com.example.quranicthreads.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "reflections",
    indices = [Index(value = ["surahNumber", "ayahNumber"], unique = true)],
)
data class ReflectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val surahNumber: Int?,
    val ayahNumber: Int?,
    val title: String = "",
    val content: String,
    val createdAt: Long,
    val updatedAt: Long,
    val isPinned: Boolean = false,
)
