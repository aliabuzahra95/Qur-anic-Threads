package com.example.quranicthreads.data.repository

import com.example.quranicthreads.data.local.ReflectionDao
import com.example.quranicthreads.data.local.ReflectionEntity
import com.example.quranicthreads.data.local.ReflectionTagCrossRef
import com.example.quranicthreads.data.local.ReflectionWithTags
import com.example.quranicthreads.data.local.TagDao
import com.example.quranicthreads.data.local.TagEntity
import com.example.quranicthreads.data.model.ReflectionRecord
import com.example.quranicthreads.data.model.TagRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.Locale

class ReflectionRepository(
    private val reflectionDao: ReflectionDao,
    private val tagDao: TagDao,
) {
    fun observeAllReflections(): Flow<List<ReflectionRecord>> {
        return reflectionDao.observeAll().map { list -> list.map { it.toRecord() } }
    }

    fun observeRecentReflections(limit: Int): Flow<List<ReflectionRecord>> {
        return reflectionDao.observeRecent(limit).map { list -> list.map { it.toRecord() } }
    }

    fun observeAllTags(): Flow<List<TagRecord>> {
        return tagDao.observeAllTags().map { tags -> tags.map { it.toRecord() } }
    }

    suspend fun getReflectionForAyah(surahNumber: Int, ayahNumber: Int): ReflectionRecord? {
        return withContext(Dispatchers.IO) {
            reflectionDao.getByAyah(surahNumber, ayahNumber)?.toRecord()
        }
    }

    suspend fun getReflectionById(reflectionId: Long): ReflectionRecord? {
        return withContext(Dispatchers.IO) {
            reflectionDao.getById(reflectionId)?.toRecord()
        }
    }

    suspend fun saveReflection(
        reflectionId: Long?,
        surahNumber: Int?,
        ayahNumber: Int?,
        title: String,
        content: String,
        tagIds: Set<Long>,
    ): Long {
        return withContext(Dispatchers.IO) {
            val trimmedContent = content.trim()
            val trimmedTitle = title.trim()
            val now = System.currentTimeMillis()
            val existing = when {
                reflectionId != null -> reflectionDao.getById(reflectionId)
                surahNumber != null && ayahNumber != null -> reflectionDao.getByAyah(surahNumber, ayahNumber)
                else -> null
            }
            val reflectionId = if (existing == null) {
                reflectionDao.insert(
                    ReflectionEntity(
                        surahNumber = surahNumber,
                        ayahNumber = ayahNumber,
                        title = trimmedTitle,
                        content = trimmedContent,
                        createdAt = now,
                        updatedAt = now,
                        isPinned = false,
                    ),
                )
            } else {
                reflectionDao.update(
                    existing.reflection.copy(
                        title = trimmedTitle,
                        content = trimmedContent,
                        updatedAt = now,
                    ),
                )
                existing.reflection.id
            }

            val currentTagIds = tagDao.getTagIdsForReflection(reflectionId).toSet()
            val tagsToAdd = tagIds - currentTagIds
            val tagsToRemove = currentTagIds - tagIds

            tagsToAdd.forEach { tagId ->
                tagDao.insertCrossRef(ReflectionTagCrossRef(reflectionId = reflectionId, tagId = tagId))
            }
            tagsToRemove.forEach { tagId ->
                tagDao.removeCrossRef(reflectionId = reflectionId, tagId = tagId)
            }

            reflectionId
        }
    }

    suspend fun createOrGetTag(name: String): TagRecord? {
        return withContext(Dispatchers.IO) {
            val trimmed = name.trim()
            if (trimmed.isEmpty()) return@withContext null

            val normalized = trimmed.lowercase(Locale.getDefault())
            val now = System.currentTimeMillis()
            val existing = tagDao.getByNormalizedName(normalized)
            if (existing != null) return@withContext existing.toRecord()

            val insertedId = tagDao.insert(
                TagEntity(
                    name = trimmed,
                    normalizedName = normalized,
                    createdAt = now,
                )
            )
            if (insertedId == -1L) {
                tagDao.getByNormalizedName(normalized)?.toRecord()
            } else {
                TagRecord(
                    id = insertedId,
                    name = trimmed,
                    createdAt = now,
                )
            }
        }
    }

    suspend fun deleteTag(tagId: Long) {
        withContext(Dispatchers.IO) {
            tagDao.deleteTag(tagId)
        }
    }

    suspend fun togglePinned(reflectionId: Long, isPinned: Boolean) {
        withContext(Dispatchers.IO) {
            reflectionDao.updatePinnedState(
                reflectionId = reflectionId,
                isPinned = isPinned,
                updatedAt = System.currentTimeMillis(),
            )
        }
    }

    suspend fun deleteReflection(reflectionId: Long) {
        withContext(Dispatchers.IO) {
            reflectionDao.deleteById(reflectionId)
        }
    }

    private fun ReflectionWithTags.toRecord(): ReflectionRecord {
        return ReflectionRecord(
            id = reflection.id,
            surahNumber = reflection.surahNumber,
            ayahNumber = reflection.ayahNumber,
            title = reflection.title,
            content = reflection.content,
            createdAt = reflection.createdAt,
            updatedAt = reflection.updatedAt,
            isPinned = reflection.isPinned,
            tags = tags.map { it.toRecord() },
        )
    }

    private fun TagEntity.toRecord(): TagRecord {
        return TagRecord(
            id = id,
            name = name,
            createdAt = createdAt,
        )
    }
}
