package com.example.quranicthreads.data.repository

import android.content.Context
import androidx.core.text.HtmlCompat
import com.example.quranicthreads.data.model.AyahContent
import com.example.quranicthreads.data.model.QuranAyahSearchResult
import com.example.quranicthreads.data.model.QuranSearchResults
import com.example.quranicthreads.data.model.QuranSurahSearchResult
import com.example.quranicthreads.data.model.TafsirSourceUiModel
import com.example.quranicthreads.data.model.TajweedAnnotation
import com.example.quranicthreads.data.model.quranCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

class QuranAssetRepository(private val context: Context) {
    suspend fun preloadBaseAssets() {
        loadAssets()
    }

    suspend fun preloadSurah(surahNumber: Int) {
        getSurahAyahs(surahNumber)
    }

    suspend fun getSurahAyahs(surahNumber: Int): List<AyahContent> {
        surahCache[surahNumber]?.let { return it }
        return surahMutex.withLock {
            surahCache[surahNumber] ?: buildSurahAyahs(surahNumber).also { surahCache[surahNumber] = it }
        }
    }

    suspend fun getAyah(surahNumber: Int, ayahNumber: Int): AyahContent? {
        return getSurahAyahs(surahNumber).firstOrNull { it.ayahNumber == ayahNumber }
    }

    suspend fun search(query: String): QuranSearchResults = withContext(Dispatchers.IO) {
        val normalizedQuery = query.trim()
        if (normalizedQuery.isBlank()) return@withContext QuranSearchResults()

        val assets = loadAssets()
        val queryLower = normalizedQuery.lowercase()
        val surahResults = quranCatalog.filter { surah ->
            surah.name.lowercase().contains(queryLower) ||
                surah.arabic.contains(normalizedQuery) ||
                surah.num.toString() == queryLower
        }.take(8).map { surah ->
            QuranSurahSearchResult(
                surahNumber = surah.num,
                surahName = surah.name,
                surahArabic = surah.arabic,
                ayahCount = surah.ayat,
            )
        }

        val ayahResults = buildList {
            val sortedVerseKeys = assets.verseKeysBySurah
                .toSortedMap()
                .values
                .flatten()
                .sortedWith(verseKeyComparator)

            for (verseKey in sortedVerseKeys) {
                val arabicObj = assets.arabic.optJSONObject(verseKey) ?: continue
                val arabicText = stripTrailingVerseNumber(arabicObj.optString("text"))
                val translation = assets.translations.optJSONObject(verseKey)?.optString("t").orEmpty()
                val surahNumber = arabicObj.optInt("surah")
                val ayahNumber = arabicObj.optInt("ayah")
                val surah = quranCatalog.firstOrNull { it.num == surahNumber } ?: continue

                val matches = arabicText.contains(normalizedQuery) ||
                    translation.lowercase().contains(queryLower) ||
                    surah.name.lowercase().contains(queryLower) ||
                    surah.arabic.contains(normalizedQuery) ||
                    "$surahNumber:$ayahNumber".contains(queryLower)

                if (!matches) continue

                add(
                    QuranAyahSearchResult(
                        surahNumber = surahNumber,
                        ayahNumber = ayahNumber,
                        surahName = surah.name,
                        surahArabic = surah.arabic,
                        arabicText = arabicText,
                        translation = translation,
                    )
                )

                if (size >= 40) break
            }
        }

        QuranSearchResults(
            surahs = surahResults,
            ayahs = ayahResults,
        )
    }

    suspend fun getAvailableTafsirSources(): List<TafsirSourceUiModel> = withContext(Dispatchers.IO) {
        tafsirSourcesMutex.withLock {
            cachedTafsirSources ?: fetchAvailableTafsirSources().also { cachedTafsirSources = it }
        }
    }

    suspend fun getTafsir(verseKey: String, tafsirId: Int): String = withContext(Dispatchers.IO) {
        val cacheKey = "$verseKey:$tafsirId"
        tafsirContentMutex.withLock {
            cachedRemoteTafsir[cacheKey] ?: when (tafsirId) {
                MUKHTASAR_TAFSIR_ID -> {
                    val tafsirJson = loadTafsirAsset()
                    val entry = resolveTafsirEntry(tafsirJson, verseKey)
                    normalizeTafsir(trimTafsirToVerse(entry, verseKey))
                }

                else -> fetchRemoteTafsir(verseKey, tafsirId)
            }.also { cachedRemoteTafsir[cacheKey] = it }
        }
    }

    suspend fun getRemoteTajweedAnnotations(
        verseKey: String,
        localText: String,
    ): List<TajweedAnnotation> = withContext(Dispatchers.IO) {
        cachedRemoteTajweed[verseKey]?.let { return@withContext it }

        readBundledTajweedForVerse(verseKey)?.let { bundled ->
            tajweedContentMutex.withLock {
                cachedRemoteTajweed.putIfAbsent(verseKey, bundled)
            }
            return@withContext bundled
        }

        readCachedTajweedForVerse(verseKey)?.let { cached ->
            tajweedContentMutex.withLock {
                cachedRemoteTajweed.putIfAbsent(verseKey, cached)
            }
            return@withContext cached
        }

        val fetched = fetchRemoteTajweedAnnotations(
            verseKey = verseKey,
            localText = localText,
        )

        tajweedContentMutex.withLock {
            cachedRemoteTajweed.putIfAbsent(verseKey, fetched)
        }

        writeCachedTajweedForVerse(verseKey, fetched)

        fetched
    }

    suspend fun getCachedTajweedForSurah(surahNumber: Int): Map<String, List<TajweedAnnotation>> = withContext(Dispatchers.IO) {
        tajweedContentMutex.withLock {
            val cachedForSurah = cachedRemoteTajweed
                .filterKeys { it.substringBefore(':').toIntOrNull() == surahNumber }
            if (cachedForSurah.isNotEmpty()) return@withLock cachedForSurah

            val bundled = readBundledTajweedSurahAsset(surahNumber)
            if (bundled.isNotEmpty()) {
                cachedRemoteTajweed.putAll(bundled)
                return@withLock bundled
            }

            readCachedTajweedSurahFile(surahNumber).also { loaded ->
                cachedRemoteTajweed.putAll(loaded)
            }
        }
    }

    suspend fun getAllAyahTexts(): List<Pair<String, String>> = withContext(Dispatchers.IO) {
        val assets = loadAssets()
        assets.verseKeysBySurah
            .toSortedMap()
            .values
            .flatten()
            .mapNotNull { verseKey ->
                assets.arabic.optJSONObject(verseKey)?.let { arabicObj ->
                    verseKey to stripTrailingVerseNumber(arabicObj.optString("text"))
                }
            }
    }

    suspend fun getCachedTajweedVerseKeys(): Set<String> = withContext(Dispatchers.IO) {
        bundledManifest()?.let { manifest ->
            val allVerseKeys = getAllAyahTexts().map { it.first }.toSet()
            return@withContext allVerseKeys - manifest.failedVerses.toSet()
        }

        val inMemory = tajweedContentMutex.withLock { cachedRemoteTajweed.keys.toSet() }
        val directory = File(context.filesDir, "tajweed_cache")
        if (!directory.exists()) return@withContext inMemory

        val onDisk = buildSet {
            directory.listFiles()
                ?.filter { it.isFile && it.name.startsWith("surah_") && it.extension == "json" }
                .orEmpty()
                .forEach { file ->
                    runCatching {
                        val json = JSONObject(file.readText())
                        val ayahs = json.optJSONObject("ayahs") ?: return@forEach
                        val keys = ayahs.keys()
                        while (keys.hasNext()) {
                            add(keys.next())
                        }
                    }
                }
        }

        inMemory + onDisk
    }

    suspend fun isTajweedCacheReady(): Boolean = withContext(Dispatchers.IO) {
        bundledManifest()?.let { manifest ->
            if (manifest.failedVerses.isEmpty()) return@withContext true
        }

        val marker = tajweedReadyMarkerFile()
        if (!marker.exists()) return@withContext false
        runCatching {
            val json = JSONObject(marker.readText())
            json.optInt("version") == TAJWEED_CACHE_VERSION
        }.getOrDefault(false)
    }

    suspend fun markTajweedCacheReady(): Unit = withContext(Dispatchers.IO) {
        val marker = tajweedReadyMarkerFile()
        marker.parentFile?.mkdirs()
        marker.writeText(
            JSONObject().apply {
                put("version", TAJWEED_CACHE_VERSION)
            }.toString(),
        )
    }

    private suspend fun buildSurahAyahs(surahNumber: Int): List<AyahContent> = withContext(Dispatchers.IO) {
        val assets = loadAssets()
        assets.verseKeysBySurah[surahNumber].orEmpty().map { verseKey ->
            val arabicObj = assets.arabic.getJSONObject(verseKey)
            AyahContent(
                verseKey = verseKey,
                surahNumber = arabicObj.getInt("surah"),
                ayahNumber = arabicObj.getInt("ayah"),
                pageNumber = assets.pageByVerse[verseKey] ?: 1,
                arabicText = stripTrailingVerseNumber(arabicObj.getString("text")),
                translation = assets.translations.optJSONObject(verseKey)?.optString("t").orEmpty(),
                tafsir = "",
                tajweedAnnotations = assets.tajweedByVerse[verseKey].orEmpty(),
            )
        }.sortedBy { it.ayahNumber }
    }

    private suspend fun loadAssets(): QuranAssets {
        sharedAssets?.let { return it }
        return assetMutex.withLock {
            sharedAssets ?: run {
                val baseAssets = QuranAssets(
                    arabic = JSONObject(readAsset("qpc_hafs.json")),
                    translations = JSONObject(readAsset("Sahih_international.json")),
                    tajweedByVerse = emptyMap(),
                )
                val verseKeysBySurah = buildVerseKeyIndex(baseAssets.arabic)
                val pageStarts = parsePageStarts(readAsset("quran-data.xml"))
                baseAssets.copy(
                    verseKeysBySurah = verseKeysBySurah,
                    pageByVerse = buildPageIndex(verseKeysBySurah, pageStarts),
                ).also { indexedAssets ->
                    sharedAssets = indexedAssets
                }
            }
        }
    }

    private suspend fun loadTafsirAsset(): JSONObject {
        sharedTafsir?.let { return it }
        return tafsirMutex.withLock {
            sharedTafsir ?: JSONObject(readAsset("abridged_tafsir.json")).also { sharedTafsir = it }
        }
    }

    private fun buildVerseKeyIndex(arabic: JSONObject): Map<Int, List<String>> {
        val bySurah = mutableMapOf<Int, MutableList<String>>()
        val iterator = arabic.keys()
        while (iterator.hasNext()) {
            val verseKey = iterator.next()
            val surahNumber = verseKey.substringBefore(':').toInt()
            bySurah.getOrPut(surahNumber) { mutableListOf() }.add(verseKey)
        }
        return bySurah.mapValues { (_, keys) -> keys.sortedWith(verseKeyComparator) }
    }

    private fun resolveTafsirEntry(
        tafsirJson: JSONObject,
        verseKey: String,
        visited: Set<String> = emptySet(),
    ): TafsirEntry {
        if (verseKey in visited) return TafsirEntry("")
        return when (val value = tafsirJson.opt(verseKey)) {
            is JSONObject -> TafsirEntry(
                text = value.optString("text"),
                ayahKeys = value.optJSONArray("ayah_keys")
                    ?.let { array ->
                        List(array.length()) { index -> array.optString(index) }.filter { it.isNotBlank() }
                    }
                    .orEmpty(),
            )
            is String -> {
                if (value.matches(VERSE_KEY_REGEX)) {
                    resolveTafsirEntry(tafsirJson, value, visited + verseKey)
                } else {
                    TafsirEntry(value)
                }
            }
            else -> TafsirEntry("")
        }
    }

    private fun fetchRemoteTajweedAnnotations(
        verseKey: String,
        localText: String,
    ): List<TajweedAnnotation> {
        return runCatching {
            val json = getJson("$workerBaseUrl/proxy-public/tajweed-verse?verse_key=$verseKey")
            val markup = json.optJSONObject("verse")
                ?.optString("text_uthmani_tajweed")
                .orEmpty()
            if (markup.isBlank()) return emptyList()

            val parsed = parseTajweedMarkup(markup)
            alignTajweedAnnotations(
                apiText = parsed.plainText,
                localText = localText,
                annotations = parsed.annotations,
            )
        }.getOrDefault(emptyList())
    }

    private fun readCachedTajweedForVerse(verseKey: String): List<TajweedAnnotation>? {
        val surahNumber = verseKey.substringBefore(':').toIntOrNull() ?: return null
        val surahCache = readCachedTajweedSurahFile(surahNumber)
        val cached = surahCache[verseKey] ?: return null
        cachedRemoteTajweed.putAll(surahCache)
        return cached
    }

    private fun readBundledTajweedForVerse(verseKey: String): List<TajweedAnnotation>? {
        val surahNumber = verseKey.substringBefore(':').toIntOrNull() ?: return null
        val surahCache = readBundledTajweedSurahAsset(surahNumber)
        return surahCache[verseKey]
    }

    private fun readCachedTajweedSurahFile(surahNumber: Int): Map<String, List<TajweedAnnotation>> {
        val file = tajweedCacheFile(surahNumber)
        if (!file.exists()) return emptyMap()

        return runCatching {
            val json = JSONObject(file.readText())
            val ayahs = json.optJSONObject("ayahs") ?: return emptyMap()
            buildMap {
                val keys = ayahs.keys()
                while (keys.hasNext()) {
                    val verseKey = keys.next()
                    val annotationsArray = ayahs.optJSONArray(verseKey) ?: JSONArray()
                    put(verseKey, annotationsArray.toTajweedAnnotations())
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun readBundledTajweedSurahAsset(surahNumber: Int): Map<String, List<TajweedAnnotation>> {
        bundledTajweedBySurah[surahNumber]?.let { return it }

        val loaded = runCatching {
            val json = JSONObject(readAsset("tajweed/surah_$surahNumber.json"))
            val ayahs = json.optJSONObject("ayahs") ?: return@runCatching emptyMap()
            buildMap {
                val keys = ayahs.keys()
                while (keys.hasNext()) {
                    val verseKey = keys.next()
                    val annotationsArray = ayahs.optJSONArray(verseKey) ?: JSONArray()
                    put(verseKey, annotationsArray.toTajweedAnnotations())
                }
            }
        }.getOrDefault(emptyMap())

        if (loaded.isNotEmpty()) {
            bundledTajweedBySurah[surahNumber] = loaded
        }

        return loaded
    }

    private fun bundledManifest(): BundledTajweedManifest? {
        bundledTajweedManifest?.let { return it }

        val manifest = runCatching {
            val json = JSONObject(readAsset("tajweed_manifest.json"))
            if (
                json.optInt("version") != BUNDLED_TAJWEED_VERSION ||
                json.optInt("totalVerses") != TOTAL_VERSE_COUNT ||
                json.optInt("surahCount") != TOTAL_SURAH_COUNT
            ) {
                return@runCatching null
            }

            BundledTajweedManifest(
                failedVerses = json.optJSONArray("failedVerses")?.let { array ->
                    List(array.length()) { index -> array.optString(index) }.filter { it.isNotBlank() }
                }.orEmpty(),
            )
        }.getOrNull() ?: return null

        bundledTajweedManifest = manifest
        return manifest
    }

    private fun writeCachedTajweedForVerse(
        verseKey: String,
        annotations: List<TajweedAnnotation>,
    ) {
        val surahNumber = verseKey.substringBefore(':').toIntOrNull() ?: return
        val file = tajweedCacheFile(surahNumber)
        file.parentFile?.mkdirs()

        val existing = readCachedTajweedSurahFile(surahNumber).toMutableMap()
        existing[verseKey] = annotations

        val root = JSONObject().apply {
            put("version", TAJWEED_CACHE_VERSION)
            put("surah", surahNumber)
            put("ayahs", JSONObject().apply {
                existing.toSortedMap(verseKeyComparator).forEach { (key, value) ->
                    put(
                        key,
                        JSONArray(
                            value.map { annotation ->
                                JSONObject().apply {
                                    put("start", annotation.start)
                                    put("end", annotation.end)
                                    put("rule", annotation.rule)
                                }
                            },
                        ),
                    )
                }
            })
        }

        file.writeText(root.toString())
    }

    private fun parseTajweedMarkup(markup: String): ParsedTajweedMarkup {
        val annotations = mutableListOf<TajweedAnnotation>()
        val plainText = StringBuilder()
        val tagStack = ArrayDeque<OpenTajweedTag>()
        val tagRegex = Regex(
            """<(/?)tajweed(?:\s+class\s*=\s*["']?([^"'\s>]+)["']?)?\s*>""",
            RegexOption.IGNORE_CASE,
        )

        var cursor = 0
        tagRegex.findAll(markup).forEach { match ->
            val segment = markup.substring(cursor, match.range.first)
            plainText.append(
                HtmlCompat.fromHtml(segment, HtmlCompat.FROM_HTML_MODE_LEGACY)
                    .toString()
                    .replace(">", ""),
            )

            val isClosing = match.groupValues[1] == "/"
            val rule = match.groupValues[2]
            if (isClosing) {
                val openTag = tagStack.removeLastOrNull()
                if (openTag != null && plainText.isNotEmpty()) {
                    annotations += TajweedAnnotation(
                        start = openTag.start,
                        end = plainText.length - 1,
                        rule = openTag.rule,
                    )
                }
            } else if (rule.isNotBlank()) {
                tagStack.addLast(OpenTajweedTag(rule = rule, start = plainText.length))
            }

            cursor = match.range.last + 1
        }

        plainText.append(
            HtmlCompat.fromHtml(markup.substring(cursor), HtmlCompat.FROM_HTML_MODE_LEGACY)
                .toString()
                .replace(">", ""),
        )

        return ParsedTajweedMarkup(
            plainText = plainText.toString(),
            annotations = annotations.filter { it.start <= it.end },
        )
    }

    private fun alignTajweedAnnotations(
        apiText: String,
        localText: String,
        annotations: List<TajweedAnnotation>,
    ): List<TajweedAnnotation> {
        if (apiText.isBlank() || localText.isBlank() || annotations.isEmpty()) return emptyList()

        val apiClusters = buildArabicClusters(apiText)
        val localClusters = buildArabicClusters(localText)
        if (apiClusters.isEmpty() || localClusters.isEmpty()) return emptyList()

        val apiFiltered = apiClusters.mapIndexedNotNull { index, cluster ->
            val token = normalizeArabicCluster(cluster.text)
            if (token.isEmpty()) null else index to token
        }
        val localFiltered = localClusters.mapIndexedNotNull { index, cluster ->
            val token = normalizeArabicCluster(cluster.text)
            if (token.isEmpty()) null else index to token
        }

        if (apiFiltered.size != localFiltered.size) return emptyList()
        if (apiFiltered.indices.any { apiFiltered[it].second != localFiltered[it].second }) return emptyList()

        val apiFilteredIndices = apiFiltered.map { it.first }

        return annotations.mapNotNull { annotation ->
            val startCluster = apiClusters.indexOfLast { annotation.start in it.start until it.endExclusive }
                .takeIf { it >= 0 } ?: return@mapNotNull null
            val endCluster = apiClusters.indexOfLast { annotation.end in it.start until it.endExclusive }
                .takeIf { it >= 0 } ?: startCluster

            val startFilteredIndex = apiFilteredIndices.indexOf(startCluster)
                .takeIf { it >= 0 }
                ?: apiFilteredIndices.indexOfLast { it < startCluster }.takeIf { it >= 0 }
                ?: apiFilteredIndices.indexOfFirst { it > startCluster }.takeIf { it >= 0 }
                ?: return@mapNotNull null
            val endFilteredIndex = apiFilteredIndices.indexOf(endCluster)
                .takeIf { it >= 0 }
                ?: apiFilteredIndices.indexOfLast { it < endCluster }.takeIf { it >= 0 }
                ?: startFilteredIndex

            val localStartCluster = localFiltered[startFilteredIndex].first
            val localEndCluster = localFiltered[endFilteredIndex].first

            TajweedAnnotation(
                start = localClusters[localStartCluster].start,
                end = localClusters[localEndCluster].endExclusive - 1,
                rule = annotation.rule,
            )
        }
    }

    private fun buildArabicClusters(text: String): List<ArabicCluster> {
        if (text.isEmpty()) return emptyList()
        val clusters = mutableListOf<ArabicCluster>()
        var index = 0
        while (index < text.length) {
            val start = index
            index += 1
            while (index < text.length && Character.getType(text[index]).let {
                    it == Character.NON_SPACING_MARK.toInt() ||
                        it == Character.COMBINING_SPACING_MARK.toInt() ||
                        it == Character.ENCLOSING_MARK.toInt()
                }) {
                index += 1
            }
            clusters += ArabicCluster(start = start, endExclusive = index, text = text.substring(start, index))
        }
        return clusters
    }

    private fun normalizeArabicCluster(text: String): String {
        val strippedBase = buildString {
            text.forEach { char ->
                val codePoint = char.code
                when {
                    Character.getType(char).let {
                        it == Character.NON_SPACING_MARK.toInt() ||
                            it == Character.COMBINING_SPACING_MARK.toInt() ||
                            it == Character.ENCLOSING_MARK.toInt()
                    } -> Unit
                    codePoint in 0x06D6..0x06ED -> Unit
                    else -> append(char)
                }
            }
        }
        if (strippedBase == "ء") return ""
        if ((text.startsWith("ى") || text.startsWith("ٮ")) && text.contains('\u0670')) return ""

        return buildString {
            text.forEach { char ->
                val codePoint = char.code
                when {
                    Character.getType(char) == Character.FORMAT.toInt() -> Unit
                    char.isWhitespace() || char == '\u00A0' -> Unit
                    char in '\u0660'..'\u0669' -> Unit
                    char == '\u0640' -> Unit
                    char == '\u0672' -> Unit
                    codePoint in 0x06D6..0x06ED -> Unit
                    Character.getType(char).let {
                        it == Character.NON_SPACING_MARK.toInt() ||
                            it == Character.COMBINING_SPACING_MARK.toInt() ||
                            it == Character.ENCLOSING_MARK.toInt()
                    } -> Unit
                    char == 'ى' -> append('ي')
                    else -> append(char)
                }
            }
        }
    }

    private fun parsePageStarts(xml: String): List<PageStart> {
        val parser = XmlPullParserFactory.newInstance().newPullParser().apply {
            setInput(xml.reader())
        }
        val pageStarts = mutableListOf<PageStart>()
        var eventType = parser.eventType

        while (eventType != XmlPullParser.END_DOCUMENT) {
            if (eventType == XmlPullParser.START_TAG && parser.name == "page") {
                pageStarts += PageStart(
                    page = parser.getAttributeValue(null, "index")?.toIntOrNull() ?: 1,
                    surah = parser.getAttributeValue(null, "sura")?.toIntOrNull() ?: 1,
                    ayah = parser.getAttributeValue(null, "aya")?.toIntOrNull() ?: 1,
                )
            }
            eventType = parser.next()
        }

        return pageStarts.sortedBy { it.page }
    }

    private fun buildPageIndex(
        verseKeysBySurah: Map<Int, List<String>>,
        pageStarts: List<PageStart>,
    ): Map<String, Int> {
        if (pageStarts.isEmpty()) return emptyMap()

        val pageByVerse = mutableMapOf<String, Int>()
        val sortedVerseKeys = verseKeysBySurah
            .toSortedMap()
            .values
            .flatten()
            .sortedWith(verseKeyComparator)

        var pageStartIndex = 0
        var currentPage = pageStarts.first().page

        for (verseKey in sortedVerseKeys) {
            while (
                pageStartIndex + 1 < pageStarts.size &&
                compareVerseKey(
                    verseKey,
                    "${pageStarts[pageStartIndex + 1].surah}:${pageStarts[pageStartIndex + 1].ayah}",
                ) >= 0
            ) {
                pageStartIndex += 1
                currentPage = pageStarts[pageStartIndex].page
            }
            pageByVerse[verseKey] = currentPage
        }

        return pageByVerse
    }

    private fun normalizeTafsir(rawHtml: String): String {
        val preparedHtml = rawHtml
            .replace(Regex("(?i)<br\\s*/?>"), "\n")
            .replace(Regex("(?i)</p>"), "</p>\n")
            .replace(Regex("(?i)</div>"), "</div>\n")
            .replace(Regex("(?i)</h[1-6]>"), "\n")
            .replace(Regex("(?i)<li[^>]*>"), "• ")
            .replace(Regex("(?i)</li>"), "\n")
        val spanned = HtmlCompat.fromHtml(preparedHtml, HtmlCompat.FROM_HTML_MODE_LEGACY)
        return spanned.toString()
            .replace("\u00A0", " ")
            .replace(Regex("[ \t]+\n"), "\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    private fun fetchAvailableTafsirSources(): List<TafsirSourceUiModel> {
        val json = getJson("$workerBaseUrl/proxy/content/api/v4/resources/tafsirs?language=en")
        val tafsirs = json.optJSONArray("tafsirs") ?: return emptyList()

        val remoteSources = desiredTafsirs.mapNotNull { desired ->
            val matchingEntry = buildList {
                for (index in 0 until tafsirs.length()) {
                    val item = tafsirs.optJSONObject(index) ?: continue
                    val searchable = listOf(
                        item.optString("name"),
                        item.optJSONObject("translated_name")?.optString("name").orEmpty(),
                        item.optString("language_name"),
                    ).joinToString(" ")
                    if (desired.matcher.containsMatchIn(searchable)) {
                        add(item)
                    }
                }
            }.sortedWith(
                compareByDescending<JSONObject> { desired.preferredLanguage?.equals(it.optString("language_name"), ignoreCase = true) == true }
                    .thenBy { it.optInt("id") },
            ).firstOrNull()
                ?: return@mapNotNull null

            TafsirSourceUiModel(
                id = matchingEntry.optInt("id"),
                name = desired.displayName,
            )
        }

        return remoteSources + TafsirSourceUiModel(
            id = MUKHTASAR_TAFSIR_ID,
            name = "Mukhtasar",
        )
    }

    private fun fetchRemoteTafsir(verseKey: String, tafsirId: Int): String {
        val json = getJson(
            "$workerBaseUrl/proxy/content/api/v4/verses/by_key/$verseKey?language=en&tafsirs=$tafsirId",
        )
        val tafsirArray = json.optJSONObject("verse")
            ?.optJSONArray("tafsirs")
            ?: return ""

        for (index in 0 until tafsirArray.length()) {
            val item = tafsirArray.optJSONObject(index) ?: continue
            if (item.optInt("resource_id") == tafsirId) {
                return normalizeTafsir(item.optString("text"))
            }
        }

        return ""
    }

    private fun getJson(url: String): JSONObject {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = 15_000
        connection.readTimeout = 20_000
        connection.setRequestProperty("Accept", "application/json")

        return try {
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            JSONObject(body)
        } finally {
            connection.disconnect()
        }
    }

    private fun trimTafsirToVerse(entry: TafsirEntry, verseKey: String): String {
        if (entry.text.isBlank()) return ""

        val ayahNumber = verseKey.substringAfter(':').toIntOrNull() ?: return entry.text
        var trimmedHtml = trimLeadingContentBeforeVerse(entry.text, ayahNumber)

        if (entry.ayahKeys.size > 1) {
            trimmedHtml = trimOpeningTranslationParagraph(trimmedHtml, ayahNumber)
        }

        return trimmedHtml
    }

    private fun trimLeadingContentBeforeVerse(html: String, ayahNumber: Int): String {
        val ayahPatterns = listOf(
            Regex("""<span[^>]*>\($ayahNumber\)</span>""", RegexOption.IGNORE_CASE),
            Regex("""Ayah\s+\d+:$ayahNumber""", RegexOption.IGNORE_CASE),
        )

        val markerIndex = ayahPatterns
            .mapNotNull { regex -> regex.find(html)?.range?.first }
            .minOrNull()
            ?: return html

        val blockStart = listOf(
            html.lastIndexOf("<p", startIndex = markerIndex),
            html.lastIndexOf("<div", startIndex = markerIndex),
        ).filter { it >= 0 }.maxOrNull() ?: return html

        return html.substring(blockStart)
    }

    private fun trimOpeningTranslationParagraph(html: String, ayahNumber: Int): String {
        val match = TRANSLATION_PARAGRAPH_REGEX.find(html) ?: return html
        val paragraphAttributes = match.groupValues[1] + match.groupValues[2]
        val paragraphContent = match.groupValues[3]
        val ayahMatches = AYAH_MARKER_REGEX.findAll(paragraphContent).toList()
        if (ayahMatches.size <= 1) return html

        val selectedIndex = ayahMatches.indexOfFirst { it.groupValues[1].toIntOrNull() == ayahNumber }
        if (selectedIndex == -1) return html

        val segmentStart = if (selectedIndex == 0) 0 else ayahMatches[selectedIndex - 1].range.last + 1
        val segmentEnd = ayahMatches[selectedIndex].range.last + 1
        val selectedSegment = paragraphContent.substring(segmentStart, segmentEnd).trim()
        if (selectedSegment.isBlank()) return html

        val replacement = "<p$paragraphAttributes>$selectedSegment</p>"
        return html.replaceRange(match.range, replacement)
    }

    private fun stripTrailingVerseNumber(text: String): String {
        val trimmed = text.replace(Regex("[\\u00A0\\s]*[٠-٩]+$"), "").trim()
        return trimmed.ifBlank { text.trim() }
    }

    private fun readAsset(name: String): String =
        context.assets.open(name).bufferedReader(Charsets.UTF_8).use { it.readText() }

    private fun tajweedCacheFile(surahNumber: Int): File =
        File(context.filesDir, "tajweed_cache/surah_$surahNumber.json")

    private fun tajweedReadyMarkerFile(): File =
        File(context.filesDir, "tajweed_cache/ready.json")

    private fun JSONArray.toTajweedAnnotations(): List<TajweedAnnotation> = buildList {
        for (index in 0 until length()) {
            val item = optJSONObject(index) ?: continue
            add(
                TajweedAnnotation(
                    start = item.optInt("start"),
                    end = item.optInt("end"),
                    rule = item.optString("rule"),
                ),
            )
        }
    }

    private data class QuranAssets(
        val arabic: JSONObject,
        val translations: JSONObject,
        val tajweedByVerse: Map<String, List<TajweedAnnotation>>,
        val verseKeysBySurah: Map<Int, List<String>> = emptyMap(),
        val pageByVerse: Map<String, Int> = emptyMap(),
    )

    private data class PageStart(
        val page: Int,
        val surah: Int,
        val ayah: Int,
    )

    private data class TafsirEntry(
        val text: String,
        val ayahKeys: List<String> = emptyList(),
    )

    private data class ParsedTajweedMarkup(
        val plainText: String,
        val annotations: List<TajweedAnnotation>,
    )

    private data class OpenTajweedTag(
        val rule: String,
        val start: Int,
    )

    private data class ArabicCluster(
        val start: Int,
        val endExclusive: Int,
        val text: String,
    )

    private data class BundledTajweedManifest(
        val failedVerses: List<String>,
    )


    private companion object {
        const val MUKHTASAR_TAFSIR_ID = -1
        const val TAJWEED_CACHE_VERSION = 1
        const val BUNDLED_TAJWEED_VERSION = 1
        const val TOTAL_VERSE_COUNT = 6236
        const val TOTAL_SURAH_COUNT = 114
        const val workerBaseUrl = "https://quran-proxy.aliabuhassan1995-054.workers.dev"
        val assetMutex = Mutex()
        val surahMutex = Mutex()
        val tafsirMutex = Mutex()
        val tafsirSourcesMutex = Mutex()
        val tafsirContentMutex = Mutex()
        val tajweedContentMutex = Mutex()
        var sharedAssets: QuranAssets? = null
        var sharedTafsir: JSONObject? = null
        var bundledTajweedManifest: BundledTajweedManifest? = null
        var cachedTafsirSources: List<TafsirSourceUiModel>? = null
        val cachedRemoteTafsir = mutableMapOf<String, String>()
        val cachedRemoteTajweed = mutableMapOf<String, List<TajweedAnnotation>>()
        val bundledTajweedBySurah = mutableMapOf<Int, Map<String, List<TajweedAnnotation>>>()
        val surahCache = mutableMapOf<Int, List<AyahContent>>()
        val VERSE_KEY_REGEX = Regex("""\d+:\d+""")
        val TRANSLATION_PARAGRAPH_REGEX = Regex(
            """(?is)<p([^>]*)class="[^"]*\btranslation\b[^"]*"([^>]*)>(.*?)</p>""",
        )
        val AYAH_MARKER_REGEX = Regex("""(?is)<span[^>]*>\((\d+)\)</span>""")
        val desiredTafsirs = listOf(
            DesiredTafsir(
                displayName = "Ibn Kathir",
                matcher = Regex("ibn kathir", RegexOption.IGNORE_CASE),
                preferredLanguage = "english",
            ),
            DesiredTafsir(
                displayName = "Al-Tabari",
                matcher = Regex("tabari", RegexOption.IGNORE_CASE),
                preferredLanguage = "arabic",
            ),
            DesiredTafsir(
                displayName = "Al-Qurtubi",
                matcher = Regex("qurtubi", RegexOption.IGNORE_CASE),
                preferredLanguage = "arabic",
            ),
        )
        val verseKeyComparator = compareBy<String>(
            { it.substringBefore(':').toInt() },
            { it.substringAfter(':').toInt() },
        )

        fun compareVerseKey(left: String, right: String): Int {
            val leftSurah = left.substringBefore(':').toInt()
            val rightSurah = right.substringBefore(':').toInt()
            if (leftSurah != rightSurah) return leftSurah.compareTo(rightSurah)
            return left.substringAfter(':').toInt().compareTo(right.substringAfter(':').toInt())
        }
    }

    private data class DesiredTafsir(
        val displayName: String,
        val matcher: Regex,
        val preferredLanguage: String? = null,
    )
}
