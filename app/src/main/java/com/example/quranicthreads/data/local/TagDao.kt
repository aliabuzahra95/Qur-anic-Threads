package com.example.quranicthreads.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TagDao {
    @Query("SELECT * FROM tags ORDER BY name COLLATE NOCASE")
    fun observeAllTags(): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags ORDER BY id ASC")
    suspend fun getAllTags(): List<TagEntity>

    @Query("SELECT * FROM reflection_tag_cross_ref ORDER BY reflectionId ASC, tagId ASC")
    suspend fun getAllCrossRefs(): List<ReflectionTagCrossRef>

    @Query("SELECT * FROM tags WHERE normalizedName = :normalizedName LIMIT 1")
    suspend fun getByNormalizedName(normalizedName: String): TagEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(tag: TagEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(tags: List<TagEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCrossRef(crossRef: ReflectionTagCrossRef)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCrossRefs(crossRefs: List<ReflectionTagCrossRef>)

    @Query("DELETE FROM reflection_tag_cross_ref WHERE reflectionId = :reflectionId AND tagId = :tagId")
    suspend fun removeCrossRef(reflectionId: Long, tagId: Long)

    @Query("SELECT tagId FROM reflection_tag_cross_ref WHERE reflectionId = :reflectionId")
    suspend fun getTagIdsForReflection(reflectionId: Long): List<Long>

    @Query("DELETE FROM tags WHERE id = :tagId")
    suspend fun deleteTag(tagId: Long)
}
