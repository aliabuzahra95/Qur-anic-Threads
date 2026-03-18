package com.example.quranicthreads.data.repository

import android.content.Context
import com.example.quranicthreads.data.model.QuranWordRootEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray

object QuranWordRootsRepository {
    private const val ASSET_NAME = "quran_word_roots.json"

    private val loadMutex = Mutex()
    @Volatile
    private var cachedEntries: Map<String, QuranWordRootEntry>? = null

    suspend fun preload(context: Context) {
        ensureLoaded(context)
    }

    suspend fun lookup(
        context: Context,
        surah: Int,
        ayah: Int,
        wordIndex: Int,
    ): QuranWordRootEntry? {
        return ensureLoaded(context)[key(surah, ayah, wordIndex)]
    }

    private suspend fun ensureLoaded(context: Context): Map<String, QuranWordRootEntry> {
        cachedEntries?.let { return it }
        return loadMutex.withLock {
            cachedEntries?.let { return it }
            val loaded = withContext(Dispatchers.IO) {
                val json = context.applicationContext.assets.open(ASSET_NAME).bufferedReader().use { it.readText() }
                val array = JSONArray(json)
                buildMap(array.length()) {
                    for (index in 0 until array.length()) {
                        val item = array.getJSONObject(index)
                        val entry = QuranWordRootEntry(
                            surah = item.getInt("surah"),
                            ayah = item.getInt("ayah"),
                            wordIndex = item.getInt("word_index"),
                            root = item.getString("root"),
                            lemma = item.getString("lemma"),
                        )
                        put(key(entry.surah, entry.ayah, entry.wordIndex), entry)
                    }
                }
            }
            cachedEntries = loaded
            loaded
        }
    }

    private fun key(surah: Int, ayah: Int, wordIndex: Int): String = "$surah:$ayah:$wordIndex"
}
