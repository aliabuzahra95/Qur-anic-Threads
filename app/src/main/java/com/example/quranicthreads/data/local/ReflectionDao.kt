package com.example.quranicthreads.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ReflectionDao {
    @Transaction
    @Query("SELECT * FROM reflections ORDER BY isPinned DESC, updatedAt DESC")
    fun observeAll(): Flow<List<ReflectionWithTags>>

    @Transaction
    @Query("SELECT * FROM reflections ORDER BY isPinned DESC, updatedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<ReflectionWithTags>>

    @Transaction
    @Query("SELECT * FROM reflections WHERE surahNumber = :surahNumber AND ayahNumber = :ayahNumber LIMIT 1")
    suspend fun getByAyah(surahNumber: Int, ayahNumber: Int): ReflectionWithTags?

    @Transaction
    @Query("SELECT * FROM reflections WHERE id = :reflectionId LIMIT 1")
    suspend fun getById(reflectionId: Long): ReflectionWithTags?

    @Query("SELECT * FROM reflections ORDER BY id ASC")
    suspend fun getAllEntities(): List<ReflectionEntity>

    @Insert
    suspend fun insert(reflection: ReflectionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(reflections: List<ReflectionEntity>)

    @Update
    suspend fun update(reflection: ReflectionEntity)

    @Query("UPDATE reflections SET isPinned = :isPinned, updatedAt = :updatedAt WHERE id = :reflectionId")
    suspend fun updatePinnedState(reflectionId: Long, isPinned: Boolean, updatedAt: Long)

    @Query("DELETE FROM reflections WHERE id = :reflectionId")
    suspend fun deleteById(reflectionId: Long)
}
