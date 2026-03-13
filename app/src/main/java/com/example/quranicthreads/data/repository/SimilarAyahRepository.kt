package com.example.quranicthreads.data.repository

import android.content.Context
import com.example.quranicthreads.data.model.SimilarAyahMatch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class SimilarAyahRepository(
    private val context: Context,
) {
    suspend fun getMatchesForVerses(verseKeys: Set<String>): Map<String, List<SimilarAyahMatch>> = withContext(Dispatchers.IO) {
        if (verseKeys.isEmpty()) return@withContext emptyMap()
        val json = loadDataset()
        verseKeys.associateWith { verseKey ->
            json.optJSONArray(verseKey).toSimilarMatches()
        }.filterValues { it.isNotEmpty() }
    }

    private suspend fun loadDataset(): JSONObject {
        cachedDataset?.let { return it }
        return mutex.withLock {
            cachedDataset ?: JSONObject(
                context.assets.open(FILE_NAME).bufferedReader(Charsets.UTF_8).use { it.readText() },
            ).also { cachedDataset = it }
        }
    }

    private fun JSONArray?.toSimilarMatches(): List<SimilarAyahMatch> {
        val array = this ?: return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                add(
                    SimilarAyahMatch(
                        verseKey = item.optString("matched_ayah_key"),
                        score = item.optInt("score"),
                        coverage = item.optInt("coverage"),
                        matchedWordsCount = item.optInt("matched_words_count"),
                    ),
                )
            }
        }
    }

    private companion object {
        const val FILE_NAME = "matching_ayah.json"
        val mutex = Mutex()
        var cachedDataset: JSONObject? = null
    }
}
