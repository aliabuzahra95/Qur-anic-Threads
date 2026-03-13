package com.example.quranicthreads.data.repository

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

class MutashabihatRepository(
    private val context: Context,
) {
    suspend fun getPhraseIdsForVerses(verseKeys: Set<String>): Map<String, List<String>> = withContext(Dispatchers.IO) {
        if (verseKeys.isEmpty()) return@withContext emptyMap()
        val phraseVerses = loadPhraseVerses()
        verseKeys.associateWith { verseKey ->
            phraseVerses.optJSONArray(verseKey)?.let { array ->
                List(array.length()) { index -> array.opt(index).toString() }
            }.orEmpty()
        }.filterValues { it.isNotEmpty() }
    }

    suspend fun getPhraseDetails(phraseIds: Set<String>): Map<String, PhraseRecord> = withContext(Dispatchers.IO) {
        if (phraseIds.isEmpty()) return@withContext emptyMap()
        val phrases = loadPhrases()
        phraseIds.associateWithNotNull { phraseId ->
            phrases.optJSONObject(phraseId)?.toPhraseRecord(phraseId)
        }
    }

    private suspend fun loadPhrases(): JSONObject {
        cachedPhrases?.let { return it }
        return phrasesMutex.withLock {
            cachedPhrases ?: JSONObject(
                context.assets.open(PHRASES_FILE).bufferedReader(Charsets.UTF_8).use { it.readText() },
            ).also { cachedPhrases = it }
        }
    }

    private suspend fun loadPhraseVerses(): JSONObject {
        cachedPhraseVerses?.let { return it }
        return phraseVersesMutex.withLock {
            cachedPhraseVerses ?: JSONObject(
                context.assets.open(PHRASE_VERSES_FILE).bufferedReader(Charsets.UTF_8).use { it.readText() },
            ).also { cachedPhraseVerses = it }
        }
    }

    private fun JSONObject.toPhraseRecord(phraseId: String): PhraseRecord {
        val ayahObject = optJSONObject("ayah")
        val verseKeys = buildList {
            val keys = ayahObject?.keys()
            while (keys?.hasNext() == true) {
                add(keys.next())
            }
        }
        return PhraseRecord(
            id = phraseId,
            sourceVerseKey = optJSONObject("source")?.optString("key").orEmpty(),
            sourceFrom = optJSONObject("source")?.optInt("from") ?: -1,
            sourceTo = optJSONObject("source")?.optInt("to") ?: -1,
            totalAyahCount = optInt("ayahs"),
            verseKeys = verseKeys,
            ayahWordRanges = verseKeys.associateWithNotNull { verseKey ->
                ayahObject?.optJSONArray(verseKey)?.let { array ->
                    List(array.length()) { index ->
                        array.optJSONArray(index)?.let { range ->
                            WordRange(
                                from = range.optInt(0, -1),
                                to = range.optInt(1, -1),
                            )
                        }
                    }.filterNotNull()
                }
            },
        )
    }

    data class PhraseRecord(
        val id: String,
        val sourceVerseKey: String,
        val sourceFrom: Int,
        val sourceTo: Int,
        val totalAyahCount: Int,
        val verseKeys: List<String>,
        val ayahWordRanges: Map<String, List<WordRange>>,
    )

    data class WordRange(
        val from: Int,
        val to: Int,
    )

    private companion object {
        const val PHRASES_FILE = "phrases.json"
        const val PHRASE_VERSES_FILE = "phrase_verses.json"
        val phrasesMutex = Mutex()
        val phraseVersesMutex = Mutex()
        var cachedPhrases: JSONObject? = null
        var cachedPhraseVerses: JSONObject? = null
    }
}

private inline fun <K, V> Iterable<K>.associateWithNotNull(transform: (K) -> V?): Map<K, V> {
    val destination = LinkedHashMap<K, V>()
    for (element in this) {
        val value = transform(element) ?: continue
        destination[element] = value
    }
    return destination
}
