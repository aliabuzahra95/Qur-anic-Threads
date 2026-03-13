package com.example.quranicthreads.data.repository

import android.content.Context
import android.util.Log
import com.example.quranicthreads.data.model.AudioReciterUiModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

class QuranAudioRepository(
    private val context: Context,
) {
    val surahDownloadStates: StateFlow<Map<String, SurahDownloadState>> = _surahDownloadStates.asStateFlow()

    suspend fun getSupportedReciters(): List<AudioReciterUiModel> = withContext(Dispatchers.IO) {
        recitersMutex.withLock {
            cachedReciters ?: fetchSupportedReciters().also { cachedReciters = it }
        }
    }

    suspend fun getChapterAudio(
        reciter: AudioReciterUiModel,
        surahNumber: Int,
    ): ChapterAudioMetadata = withContext(Dispatchers.IO) {
        val cacheKey = "${reciter.id}:$surahNumber"
        metadataMutex.withLock {
            chapterMetadataCache[cacheKey] ?: loadLocalChapterMetadata(reciter, surahNumber) ?: fetchChapterAudio(reciter, surahNumber).also {
                chapterMetadataCache[cacheKey] = it
            }
        }
    }

    fun isChapterCached(metadata: ChapterAudioMetadata): Boolean {
        return when (metadata.mode) {
            PlaybackMode.FullSurah -> metadata.localSurahFile.exists()
            PlaybackMode.VerseByVerse -> metadata.verseAudioUrls.isNotEmpty() &&
                metadata.verseAudioUrls.keys.all { verseKey ->
                    verseAudioFile(metadata.reciter.id, metadata.surahNumber, verseKey).exists()
                }
        }
    }

    suspend fun downloadChapterAudio(
        metadata: ChapterAudioMetadata,
        onProgress: (Int) -> Unit = {},
    ) = withContext(Dispatchers.IO) {
        completionMarkerFile(metadata.reciter.id, metadata.surahNumber).delete()
        when (metadata.mode) {
            PlaybackMode.FullSurah -> {
                val audioUrl = metadata.audioUrl ?: error("Missing surah audio URL.")
                Log.d(
                    TAG,
                    "Downloading full surah reciter=${metadata.reciter.name}(${metadata.reciter.id}) surah=${metadata.surahNumber} url=$audioUrl path=${metadata.localSurahFile.absolutePath}",
                )
                downloadToFile(audioUrl, metadata.localSurahFile) { progress ->
                    onProgress(progress)
                }
            }

            PlaybackMode.VerseByVerse -> {
                val totalFiles = metadata.verseAudioUrls.size.coerceAtLeast(1)
                metadata.verseAudioUrls.entries.forEachIndexed { index, entry ->
                    val destination = verseAudioFile(metadata.reciter.id, metadata.surahNumber, entry.key)
                    Log.d(
                        TAG,
                        "Downloading verse audio verseKey=${entry.key} reciter=${metadata.reciter.name}(${metadata.reciter.id}) surah=${metadata.surahNumber} url=${entry.value} path=${destination.absolutePath}",
                    )
                    downloadToFile(entry.value, destination) { fileProgress ->
                        val overall = (((index + (fileProgress / 100f)) / totalFiles.toFloat()) * 100f).toInt()
                        onProgress(overall.coerceIn(0, 100))
                    }
                }
            }
        }
        onProgress(100)
        writeCompletionMarker(metadata.reciter.id, metadata.surahNumber)
        persistChapterMetadata(metadata)
    }

    fun currentDownloadState(reciterId: Int, surahNumber: Int): SurahDownloadState {
        val key = downloadKey(reciterId, surahNumber)
        return surahDownloadStates.value[key]
            ?: if (completionMarkerFile(reciterId, surahNumber).exists()) SurahDownloadState.Downloaded else SurahDownloadState.NotDownloaded
    }

    suspend fun refreshSurahDownloadState(
        reciter: AudioReciterUiModel,
        surahNumber: Int,
    ): SurahDownloadState = withContext(Dispatchers.IO) {
        val key = downloadKey(reciter.id, surahNumber)
        val activeState = surahDownloadStates.value[key]
        if (activeState is SurahDownloadState.Downloading || activeState is SurahDownloadState.Failed) {
            return@withContext activeState
        }

        if (completionMarkerFile(reciter.id, surahNumber).exists()) {
            setDownloadState(reciter.id, surahNumber, SurahDownloadState.Downloaded)
            return@withContext SurahDownloadState.Downloaded
        }

        val metadata = runCatching { getChapterAudio(reciter, surahNumber) }.getOrNull()
        val resolvedState = if (metadata != null && isChapterCached(metadata)) {
            writeCompletionMarker(reciter.id, surahNumber)
            SurahDownloadState.Downloaded
        } else {
            SurahDownloadState.NotDownloaded
        }
        setDownloadState(reciter.id, surahNumber, resolvedState)
        resolvedState
    }

    suspend fun downloadSurah(
        reciter: AudioReciterUiModel,
        surahNumber: Int,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val existingState = currentDownloadState(reciter.id, surahNumber)
            if (existingState is SurahDownloadState.Downloading || existingState is SurahDownloadState.Downloaded) {
            return@withContext Result.success(Unit)
        }

        setDownloadState(reciter.id, surahNumber, SurahDownloadState.Downloading(0))

        runCatching {
            val metadata = getChapterAudio(reciter, surahNumber)
            if (isChapterCached(metadata)) {
                writeCompletionMarker(reciter.id, surahNumber)
                persistChapterMetadata(metadata)
                setDownloadState(reciter.id, surahNumber, SurahDownloadState.Downloaded)
            } else {
                downloadChapterAudio(metadata) { progress ->
                    setDownloadState(reciter.id, surahNumber, SurahDownloadState.Downloading(progress))
                }
                setDownloadState(reciter.id, surahNumber, SurahDownloadState.Downloaded)
            }
        }.onFailure { throwable ->
            completionMarkerFile(reciter.id, surahNumber).delete()
            setDownloadState(
                reciter.id,
                surahNumber,
                SurahDownloadState.Failed(throwable.message ?: "Download failed."),
            )
        }
    }

    fun localPlaybackFile(metadata: ChapterAudioMetadata, verseKey: String): File {
        val file = when (metadata.mode) {
            PlaybackMode.FullSurah -> metadata.localSurahFile
            PlaybackMode.VerseByVerse -> verseAudioFile(metadata.reciter.id, metadata.surahNumber, verseKey)
        }
        Log.d(
            TAG,
            "Resolved local playback file verseKey=$verseKey reciter=${metadata.reciter.name}(${metadata.reciter.id}) mode=${metadata.mode} path=${file.absolutePath}",
        )
        return file
    }

    private fun fetchSupportedReciters(): List<AudioReciterUiModel> {
        val json = getJson("$workerBaseUrl/proxy/content/api/v4/resources/recitations?language=en")
        val recitations = json.optJSONArray("recitations") ?: return emptyList()

        return desiredReciters.mapNotNull { desired ->
            val matches = buildList {
                for (index in 0 until recitations.length()) {
                    val item = recitations.optJSONObject(index) ?: continue
                    val searchableName = listOf(
                        item.optString("reciter_name"),
                        item.optJSONObject("translated_name")?.optString("name").orEmpty(),
                        item.optString("style"),
                    ).joinToString(" ")
                    if (desired.matcher.containsMatchIn(searchableName)) {
                        add(item)
                    }
                }
            }

            val selected = matches
                .sortedWith(compareByDescending<JSONObject> { it.optString("style") == desired.preferredStyle }
                    .thenBy { it.optInt("id") })
                .firstOrNull()
                ?: return@mapNotNull null

            AudioReciterUiModel(
                id = selected.optInt("id"),
                name = desired.displayName,
            )
        }
    }

    private fun fetchChapterAudio(
        reciter: AudioReciterUiModel,
        surahNumber: Int,
    ): ChapterAudioMetadata {
        Log.d(TAG, "Fetching chapter audio metadata reciter=${reciter.name}(${reciter.id}) surah=$surahNumber")
        val timingsJson = getJson(
            "$workerBaseUrl/proxy/content/api/v4/chapter_recitations/${reciter.id}/$surahNumber?segments=true",
        )

        val audioFile = timingsJson.optJSONObject("audio_file")
        val fullAudioUrl = audioFile?.optString("audio_url").orEmpty()
            .takeIf { it.isNotBlank() }
            ?.let(::resolveAudioUrl)
        val timestamps = parseTimestamps(audioFile)
        val verseUrls = fetchVerseAudioUrls(reciter.id, surahNumber)
        Log.d(
            TAG,
            "Metadata fetched reciter=${reciter.name}(${reciter.id}) surah=$surahNumber fullAudioUrl=$fullAudioUrl timestamps=${timestamps.size} verseUrls=${verseUrls.size}",
        )

        // Prefer verse-by-verse playback when available so ayah playback always starts
        // from the exact beginning of the selected verse.
        if (verseUrls.isNotEmpty()) {
            return ChapterAudioMetadata(
                reciter = reciter,
                surahNumber = surahNumber,
                mode = PlaybackMode.VerseByVerse,
                audioUrl = fullAudioUrl,
                timestamps = timestamps,
                verseAudioUrls = verseUrls,
                localSurahFile = surahAudioFile(reciter.id, surahNumber),
            )
        }

        if (fullAudioUrl != null && timestamps.isNotEmpty()) {
            return ChapterAudioMetadata(
                reciter = reciter,
                surahNumber = surahNumber,
                mode = PlaybackMode.FullSurah,
                audioUrl = fullAudioUrl,
                timestamps = timestamps,
                verseAudioUrls = emptyMap(),
                localSurahFile = surahAudioFile(reciter.id, surahNumber),
            )
        }

        if (fullAudioUrl != null) {
            return ChapterAudioMetadata(
                reciter = reciter,
                surahNumber = surahNumber,
                mode = PlaybackMode.FullSurah,
                audioUrl = fullAudioUrl,
                timestamps = emptyMap(),
                verseAudioUrls = emptyMap(),
                localSurahFile = surahAudioFile(reciter.id, surahNumber),
            )
        }

        error("No playable audio metadata found for reciter ${reciter.id} surah $surahNumber")
    }

    private fun fetchVerseAudioUrls(reciterId: Int, surahNumber: Int): Map<String, String> {
        var page = 1
        val urlsByVerse = linkedMapOf<String, String>()

        while (true) {
            val json = getJson(
                "$workerBaseUrl/proxy/content/api/v4/verses/by_chapter/$surahNumber?language=en&audio=$reciterId&fields=verse_key&per_page=50&page=$page",
            )
            val verses = json.optJSONArray("verses") ?: break
            if (verses.length() == 0) break

            for (index in 0 until verses.length()) {
                val item = verses.optJSONObject(index) ?: continue
                val verseKey = item.optString("verse_key")
                val audioUrl = item.optJSONObject("audio")?.optString("url").orEmpty()
                if (verseKey.isNotBlank() && audioUrl.isNotBlank()) {
                    urlsByVerse[verseKey] = resolveAudioUrl(audioUrl)
                }
            }

            val nextPage = json.optJSONObject("pagination")?.optInt("next_page") ?: 0
            if (nextPage <= 0 || nextPage == page) break
            page = nextPage
        }

        Log.d(
            TAG,
            "Resolved verse audio urls reciterId=$reciterId surah=$surahNumber count=${urlsByVerse.size} firstVerse=${urlsByVerse.keys.firstOrNull()}",
        )
        return urlsByVerse
    }

    private fun parseTimestamps(audioFile: JSONObject?): Map<String, Long> {
        val timestamps = audioFile?.optJSONArray("timestamps") ?: return emptyMap()
        return buildMap {
            for (index in 0 until timestamps.length()) {
                val item = timestamps.optJSONObject(index) ?: continue
                val verseKey = item.optString("verse_key")
                if (verseKey.isBlank()) continue
                put(verseKey, item.optLong("timestamp_from"))
            }
        }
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

    private fun downloadToFile(url: String, destination: File, onProgress: (Int) -> Unit = {}) {
        destination.parentFile?.mkdirs()
        val tempFile = File(destination.parentFile, "${destination.name}.part")
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = 20_000
        connection.readTimeout = 60_000

        try {
            val totalBytes = connection.contentLengthLong.takeIf { it > 0 } ?: -1L
            connection.inputStream.use { input ->
                tempFile.outputStream().use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var downloadedBytes = 0L
                    var read = input.read(buffer)
                    while (read >= 0) {
                        output.write(buffer, 0, read)
                        downloadedBytes += read
                        if (totalBytes > 0) {
                            onProgress(((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100))
                        }
                        read = input.read(buffer)
                    }
                }
            }
            if (destination.exists()) destination.delete()
            tempFile.renameTo(destination)
            onProgress(100)
        } finally {
            connection.disconnect()
            if (tempFile.exists() && !destination.exists()) {
                tempFile.delete()
            }
        }
    }

    private fun surahAudioFile(reciterId: Int, surahNumber: Int): File {
        val directory = File(context.filesDir, "audio/$reciterId")
        return File(directory, "surah_$surahNumber.mp3")
    }

    private fun verseAudioFile(reciterId: Int, surahNumber: Int, verseKey: String): File {
        val directory = File(context.filesDir, "audio/$reciterId/surah_$surahNumber")
        return File(directory, "${verseKey.replace(':', '_')}.mp3")
    }

    private fun chapterMetadataFile(reciterId: Int, surahNumber: Int): File {
        val directory = File(context.filesDir, "audio/$reciterId")
        return File(directory, "surah_$surahNumber.metadata.json")
    }

    private fun completionMarkerFile(reciterId: Int, surahNumber: Int): File {
        val directory = File(context.filesDir, "audio/$reciterId")
        return File(directory, "surah_$surahNumber.complete")
    }

    private fun writeCompletionMarker(reciterId: Int, surahNumber: Int) {
        val marker = completionMarkerFile(reciterId, surahNumber)
        marker.parentFile?.mkdirs()
        marker.writeText("complete")
    }

    private fun persistChapterMetadata(metadata: ChapterAudioMetadata) {
        val file = chapterMetadataFile(metadata.reciter.id, metadata.surahNumber)
        file.parentFile?.mkdirs()
        val json = JSONObject().apply {
            put("reciterId", metadata.reciter.id)
            put("reciterName", metadata.reciter.name)
            put("surahNumber", metadata.surahNumber)
            put("mode", metadata.mode.name)
            put("audioUrl", metadata.audioUrl ?: "")
            put("timestamps", JSONObject().apply {
                metadata.timestamps.forEach { (verseKey, timestamp) ->
                    put(verseKey, timestamp)
                }
            })
            put("verseAudioUrls", JSONObject().apply {
                metadata.verseAudioUrls.forEach { (verseKey, url) ->
                    put(verseKey, url)
                }
            })
        }
        file.writeText(json.toString())
    }

    private fun loadLocalChapterMetadata(
        reciter: AudioReciterUiModel,
        surahNumber: Int,
    ): ChapterAudioMetadata? {
        val marker = completionMarkerFile(reciter.id, surahNumber)
        val metadataFile = chapterMetadataFile(reciter.id, surahNumber)
        if (!marker.exists() || !metadataFile.exists()) return null

        return runCatching {
            val json = JSONObject(metadataFile.readText())
            ChapterAudioMetadata(
                reciter = reciter,
                surahNumber = surahNumber,
                mode = PlaybackMode.valueOf(json.optString("mode", PlaybackMode.FullSurah.name)),
                audioUrl = json.optString("audioUrl").takeIf { it.isNotBlank() },
                timestamps = json.optJSONObject("timestamps").toLongMap(),
                verseAudioUrls = json.optJSONObject("verseAudioUrls").toStringMap(),
                localSurahFile = surahAudioFile(reciter.id, surahNumber),
            )
        }.getOrNull()
    }

    private fun setDownloadState(reciterId: Int, surahNumber: Int, state: SurahDownloadState) {
        _surahDownloadStates.update { current ->
            current + (downloadKey(reciterId, surahNumber) to state)
        }
    }

    private fun downloadKey(reciterId: Int, surahNumber: Int): String = "$reciterId:$surahNumber"

    private fun JSONObject?.toLongMap(): Map<String, Long> {
        val source = this ?: return emptyMap()
        val keys = source.keys()
        val mapped = linkedMapOf<String, Long>()
        while (keys.hasNext()) {
            val key = keys.next()
            mapped[key] = source.optLong(key)
        }
        return mapped
    }

    private fun JSONObject?.toStringMap(): Map<String, String> {
        val source = this ?: return emptyMap()
        val keys = source.keys()
        val mapped = linkedMapOf<String, String>()
        while (keys.hasNext()) {
            val key = keys.next()
            mapped[key] = source.optString(key)
        }
        return mapped
    }

    private fun resolveAudioUrl(rawUrl: String): String {
        return when {
            rawUrl.startsWith("http://") || rawUrl.startsWith("https://") -> rawUrl
            rawUrl.startsWith("//") -> "https:$rawUrl"
            else -> "$verseAudioBaseUrl/$rawUrl"
        }
    }

    data class ChapterAudioMetadata(
        val reciter: AudioReciterUiModel,
        val surahNumber: Int,
        val mode: PlaybackMode,
        val audioUrl: String?,
        val timestamps: Map<String, Long>,
        val verseAudioUrls: Map<String, String>,
        val localSurahFile: File,
    )

    enum class PlaybackMode {
        FullSurah,
        VerseByVerse,
    }

    sealed interface SurahDownloadState {
        data object NotDownloaded : SurahDownloadState
        data class Downloading(val progressPercent: Int) : SurahDownloadState
        data object Downloaded : SurahDownloadState
        data class Failed(val message: String) : SurahDownloadState
    }

    private data class DesiredReciter(
        val displayName: String,
        val matcher: Regex,
        val preferredStyle: String? = null,
    )

    private companion object {
        const val TAG = "QuranAudioRepository"
        const val workerBaseUrl = "https://quran-proxy.aliabuhassan1995-054.workers.dev"
        const val verseAudioBaseUrl = "https://verses.quran.com"

        val desiredReciters = listOf(
            DesiredReciter(
                displayName = "Abdul Basit (Mujawwad)",
                matcher = Regex("abdul.?bas(et|it)", RegexOption.IGNORE_CASE),
                preferredStyle = "Mujawwad",
            ),
            DesiredReciter(
                displayName = "Abdul Basit (Murattal)",
                matcher = Regex("abdul.?bas(et|it)", RegexOption.IGNORE_CASE),
                preferredStyle = "Murattal",
            ),
            DesiredReciter(
                displayName = "Abdur-Rahman as-Sudais",
                matcher = Regex("sudais", RegexOption.IGNORE_CASE),
            ),
            DesiredReciter(
                displayName = "Abu Bakr al-Shatri",
                matcher = Regex("shatri", RegexOption.IGNORE_CASE),
            ),
            DesiredReciter(
                displayName = "Hani ar-Rifai",
                matcher = Regex("rifai", RegexOption.IGNORE_CASE),
            ),
            DesiredReciter(
                displayName = "Husary",
                matcher = Regex("husary", RegexOption.IGNORE_CASE),
            ),
            DesiredReciter(
                displayName = "Husary (Muallim)",
                matcher = Regex("husary", RegexOption.IGNORE_CASE),
                preferredStyle = "Muallim",
            ),
            DesiredReciter(
                displayName = "Mishary al-Afasy",
                matcher = Regex("mishari|mishary|afasy", RegexOption.IGNORE_CASE),
            ),
            DesiredReciter(
                displayName = "Mohamed Siddiq al-Minshawi (Mujawwad)",
                matcher = Regex("minshawi", RegexOption.IGNORE_CASE),
                preferredStyle = "Mujawwad",
            ),
            DesiredReciter(
                displayName = "Mohamed Siddiq al-Minshawi (Murattal)",
                matcher = Regex("minshawi", RegexOption.IGNORE_CASE),
                preferredStyle = "Murattal",
            ),
            DesiredReciter(
                displayName = "Sa`ud ash-Shuraym",
                matcher = Regex("shuraym|shuraim", RegexOption.IGNORE_CASE),
            ),
            DesiredReciter(
                displayName = "Mohamed al-Tablawi",
                matcher = Regex("tablawi", RegexOption.IGNORE_CASE),
            ),
        )

        val recitersMutex = Mutex()
        val metadataMutex = Mutex()
        var cachedReciters: List<AudioReciterUiModel>? = null
        val chapterMetadataCache = mutableMapOf<String, ChapterAudioMetadata>()
        val _surahDownloadStates = MutableStateFlow<Map<String, SurahDownloadState>>(emptyMap())
    }
}
