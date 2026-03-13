package com.example.quranicthreads.data.repository

import com.example.quranicthreads.data.local.BookmarkDao
import com.example.quranicthreads.data.local.BookmarkEntity
import com.example.quranicthreads.data.model.BookmarkRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class BookmarkRepository(
    private val bookmarkDao: BookmarkDao,
) {
    fun observeAllBookmarks(): Flow<List<BookmarkRecord>> {
        return bookmarkDao.observeAll().map { bookmarks -> bookmarks.map { it.toRecord() } }
    }

    fun observeBookmarksForSurah(surahNumber: Int): Flow<Set<Int>> {
        return bookmarkDao.observeForSurah(surahNumber).map { bookmarks ->
            bookmarks.map { it.ayahNumber }.toSet()
        }
    }

    suspend fun toggleBookmark(surahNumber: Int, ayahNumber: Int) {
        withContext(Dispatchers.IO) {
            val existing = bookmarkDao.getByAyah(surahNumber, ayahNumber)
            if (existing == null) {
                bookmarkDao.insert(
                    BookmarkEntity(
                        surahNumber = surahNumber,
                        ayahNumber = ayahNumber,
                        createdAt = System.currentTimeMillis(),
                    ),
                )
            } else {
                bookmarkDao.deleteByAyah(surahNumber, ayahNumber)
            }
        }
    }

    private fun BookmarkEntity.toRecord(): BookmarkRecord {
        return BookmarkRecord(
            id = id,
            surahNumber = surahNumber,
            ayahNumber = ayahNumber,
            createdAt = createdAt,
        )
    }
}
