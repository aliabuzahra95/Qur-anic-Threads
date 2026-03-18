package com.example.quranicthreads.data.supabase

import com.example.quranicthreads.data.model.StudyDeletedItem
import com.example.quranicthreads.data.model.StudyInlineStyle
import com.example.quranicthreads.data.model.StudyLinkedAyahBlock
import com.example.quranicthreads.data.model.StudyStyleMark
import com.example.quranicthreads.data.model.StudySyncCollection
import com.example.quranicthreads.data.model.StudySyncNote
import com.example.quranicthreads.data.model.StudySyncSection
import com.example.quranicthreads.data.model.StudySyncSnapshot
import com.example.quranicthreads.data.repository.StudyRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL

class SupabaseStudySyncRepository(
    private val authRepository: SupabaseAuthRepository,
) {
    companion object {
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 20_000
    }

    suspend fun syncStudyWorkspace(studyRepository: StudyRepository): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val session = authRepository.getValidSession().getOrThrow()
            val remoteSnapshot = downloadSnapshot(session)
            val mergedSnapshot = studyRepository.mergeRemoteSnapshot(remoteSnapshot)
            uploadSnapshot(session, mergedSnapshot)
        }
    }

    suspend fun pushStudyWorkspace(studyRepository: StudyRepository): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val session = authRepository.getValidSession().getOrThrow()
            val localSnapshot = studyRepository.getSyncSnapshot()
            uploadSnapshot(session, localSnapshot)
        }
    }

    private fun downloadSnapshot(session: SupabaseSession): StudySyncSnapshot {
        val userIdFilter = encodedEq(session.userId)
        val collections = request(
            path = "/rest/v1/study_collections?select=id,title,created_at,updated_at,deleted_at&user_id=$userIdFilter",
            method = "GET",
            accessToken = session.accessToken,
        ).requireSuccess().body.toJsonArray()
        val sections = request(
            path = "/rest/v1/study_sections?select=id,collection_id,title,created_at,updated_at,deleted_at&user_id=$userIdFilter",
            method = "GET",
            accessToken = session.accessToken,
        ).requireSuccess().body.toJsonArray()
        val notes = request(
            path = "/rest/v1/study_notes?select=id,collection_id,section_id,title,body,linked_ayah_keys_json,style_marks_json,is_pinned,created_at,updated_at,deleted_at&user_id=$userIdFilter",
            method = "GET",
            accessToken = session.accessToken,
        ).requireSuccess().body.toJsonArray()

        return StudySyncSnapshot(
            collections = collections.filterNotDeleted().map { row ->
                StudySyncCollection(
                    id = row.optLong("id"),
                    title = row.optString("title"),
                    createdAt = row.optLong("created_at"),
                    updatedAt = row.optLong("updated_at"),
                )
            },
            sections = sections.filterNotDeleted().map { row ->
                StudySyncSection(
                    id = row.optLong("id"),
                    collectionId = row.optLong("collection_id"),
                    title = row.optString("title"),
                    createdAt = row.optLong("created_at"),
                    updatedAt = row.optLong("updated_at"),
                )
            },
            notes = notes.filterNotDeleted().map { row ->
                StudySyncNote(
                    id = row.optLong("id"),
                    collectionId = row.optLong("collection_id"),
                    sectionId = row.optNullableLong("section_id"),
                    title = row.optString("title"),
                    body = row.optString("body"),
                    linkedAyahBlocks = row.optString("linked_ayah_keys_json").toLinkedAyahBlocks(),
                    styleMarks = row.optString("style_marks_json").toStyleMarks(),
                    isPinned = row.optBoolean("is_pinned", false),
                    createdAt = row.optLong("created_at"),
                    updatedAt = row.optLong("updated_at"),
                )
            },
            deletedCollections = collections.toDeletedItems(),
            deletedSections = sections.toDeletedItems(),
            deletedNotes = notes.toDeletedItems(),
        )
    }

    private fun uploadSnapshot(
        session: SupabaseSession,
        snapshot: StudySyncSnapshot,
    ) {
        upsertCollections(session, snapshot.collections)
        upsertSections(session, snapshot.sections)
        upsertNotes(session, snapshot.notes)
        applyDeletes(session, "study_notes", snapshot.deletedNotes)
        applyDeletes(session, "study_sections", snapshot.deletedSections)
        applyDeletes(session, "study_collections", snapshot.deletedCollections)
    }

    private fun upsertCollections(session: SupabaseSession, collections: List<StudySyncCollection>) {
        if (collections.isEmpty()) return
        val payload = JSONArray().apply {
            collections.forEach { collection ->
                put(JSONObject().apply {
                    put("user_id", session.userId)
                    put("id", collection.id)
                    put("title", collection.title)
                    put("created_at", collection.createdAt)
                    put("updated_at", collection.updatedAt)
                    put("deleted_at", JSONObject.NULL)
                })
            }
        }
        request(
            path = "/rest/v1/study_collections?on_conflict=user_id,id",
            method = "POST",
            accessToken = session.accessToken,
            body = payload.toString(),
            prefer = "resolution=merge-duplicates,return=minimal",
        ).requireSuccess()
    }

    private fun upsertSections(session: SupabaseSession, sections: List<StudySyncSection>) {
        if (sections.isEmpty()) return
        val payload = JSONArray().apply {
            sections.forEach { section ->
                put(JSONObject().apply {
                    put("user_id", session.userId)
                    put("id", section.id)
                    put("collection_id", section.collectionId)
                    put("title", section.title)
                    put("created_at", section.createdAt)
                    put("updated_at", section.updatedAt)
                    put("deleted_at", JSONObject.NULL)
                })
            }
        }
        request(
            path = "/rest/v1/study_sections?on_conflict=user_id,id",
            method = "POST",
            accessToken = session.accessToken,
            body = payload.toString(),
            prefer = "resolution=merge-duplicates,return=minimal",
        ).requireSuccess()
    }

    private fun upsertNotes(session: SupabaseSession, notes: List<StudySyncNote>) {
        if (notes.isEmpty()) return
        val payload = JSONArray().apply {
            notes.forEach { note ->
                put(JSONObject().apply {
                    put("user_id", session.userId)
                    put("id", note.id)
                    put("collection_id", note.collectionId)
                    if (note.sectionId == null) {
                        put("section_id", JSONObject.NULL)
                    } else {
                        put("section_id", note.sectionId)
                    }
                    put("title", note.title)
                    put("body", note.body)
                    put(
                        "linked_ayah_keys_json",
                        JSONArray(note.linkedAyahBlocks.map { block ->
                            JSONObject().apply {
                                put("tokenId", block.tokenId)
                                put("surahNumber", block.surahNumber)
                                put("ayahNumber", block.ayahNumber)
                            }
                        }).toString(),
                    )
                    put("style_marks_json", JSONArray(note.styleMarks.map { mark ->
                        JSONObject().apply {
                            put("start", mark.start)
                            put("end", mark.end)
                            put("style", mark.style.name)
                        }
                    }).toString())
                    put("is_pinned", note.isPinned)
                    put("created_at", note.createdAt)
                    put("updated_at", note.updatedAt)
                    put("deleted_at", JSONObject.NULL)
                })
            }
        }
        request(
            path = "/rest/v1/study_notes?on_conflict=user_id,id",
            method = "POST",
            accessToken = session.accessToken,
            body = payload.toString(),
            prefer = "resolution=merge-duplicates,return=minimal",
        ).requireSuccess()
    }

    private fun applyDeletes(
        session: SupabaseSession,
        table: String,
        tombstones: List<StudyDeletedItem>,
    ) {
        tombstones.forEach { deleted ->
            request(
                path = "/rest/v1/$table?id=${encodedEq(deleted.id.toString())}&user_id=${encodedEq(session.userId)}",
                method = "PATCH",
                accessToken = session.accessToken,
                body = JSONObject().apply {
                    put("deleted_at", deleted.deletedAt)
                }.toString(),
            ).requireSuccess()
        }
    }

    private fun request(
        path: String,
        method: String,
        accessToken: String,
        body: String? = null,
        prefer: String? = null,
    ): HttpResponse {
        val connection = (URL("${SupabaseConfig.PROJECT_URL}$path").openConnection() as HttpURLConnection).apply {
            requestMethod = method
            setRequestProperty("apikey", SupabaseConfig.PUBLISHABLE_KEY)
            setRequestProperty("Authorization", "Bearer $accessToken")
            setRequestProperty("Content-Type", "application/json")
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            if (!prefer.isNullOrBlank()) {
                setRequestProperty("Prefer", prefer)
            }
            doInput = true
            if (body != null) {
                doOutput = true
                outputStream.bufferedWriter().use { it.write(body) }
            }
        }
        val responseCode = connection.responseCode
        val stream = if (responseCode in 200..299) connection.inputStream else connection.errorStream
        val responseBody = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        connection.disconnect()
        return HttpResponse(responseCode, responseBody)
    }

    private data class HttpResponse(
        val code: Int,
        val body: String,
    ) {
        fun requireSuccess(): HttpResponse {
            if (code !in 200..299) {
                val errorJson = runCatching { JSONObject(body) }.getOrNull()
                val message = errorJson?.optString("message")?.takeIf { it.isNotBlank() }
                    ?: errorJson?.optString("msg")?.takeIf { it.isNotBlank() }
                    ?: body.ifBlank { "Supabase Study sync failed." }
                error(message)
            }
            return this
        }
    }

    private fun String.toJsonStringList(): List<String> {
        if (isBlank()) return emptyList()
        return runCatching {
            JSONArray(this).let { array ->
                buildList(array.length()) {
                    for (index in 0 until array.length()) {
                        add(array.optString(index))
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun String.toLinkedAyahBlocks(): List<StudyLinkedAyahBlock> {
        if (isBlank()) return emptyList()
        val parsed = runCatching { JSONArray(this) }.getOrElse { return emptyList() }
        return buildList(parsed.length()) {
            for (index in 0 until parsed.length()) {
                when (val item = parsed.opt(index)) {
                    is JSONObject -> {
                        val tokenId = item.optString("tokenId").takeIf { it.isNotBlank() } ?: continue
                        val surahNumber = item.optInt("surahNumber")
                        val ayahNumber = item.optInt("ayahNumber")
                        if (surahNumber <= 0 || ayahNumber <= 0) continue
                        add(
                            StudyLinkedAyahBlock(
                                tokenId = tokenId,
                                surahNumber = surahNumber,
                                ayahNumber = ayahNumber,
                            ),
                        )
                    }
                    is String -> {
                        val parts = item.split(':', limit = 2)
                        val surahNumber = parts.getOrNull(0)?.toIntOrNull() ?: continue
                        val ayahNumber = parts.getOrNull(1)?.toIntOrNull() ?: continue
                        add(
                            StudyLinkedAyahBlock(
                                tokenId = "legacy-$surahNumber-$ayahNumber-$index",
                                surahNumber = surahNumber,
                                ayahNumber = ayahNumber,
                            ),
                        )
                    }
                }
            }
        }
    }

    private fun String.toStyleMarks(): List<StudyStyleMark> {
        if (isBlank()) return emptyList()
        return runCatching {
            JSONArray(this).let { array ->
                buildList(array.length()) {
                    for (index in 0 until array.length()) {
                        val item = array.getJSONObject(index)
                        add(
                            StudyStyleMark(
                                start = item.optInt("start"),
                                end = item.optInt("end"),
                                style = runCatching {
                                    StudyInlineStyle.valueOf(item.optString("style"))
                                }.getOrDefault(StudyInlineStyle.Bold),
                            ),
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun String.toJsonArray(): List<JSONObject> {
        val array = runCatching { JSONArray(this) }.getOrElse { return emptyList() }
        return buildList(array.length()) {
            for (index in 0 until array.length()) {
                add(array.getJSONObject(index))
            }
        }
    }

    private fun List<JSONObject>.filterNotDeleted(): List<JSONObject> {
        return filter { it.optNullableLong("deleted_at") == null }
    }

    private fun List<JSONObject>.toDeletedItems(): List<StudyDeletedItem> {
        return mapNotNull { row ->
            row.optNullableLong("deleted_at")?.let { deletedAt ->
                StudyDeletedItem(
                    id = row.optLong("id"),
                    deletedAt = deletedAt,
                )
            }
        }
    }

    private fun JSONObject.optNullableLong(key: String): Long? {
        if (!has(key) || isNull(key)) return null
        return optLong(key)
    }

    private fun encodedEq(value: String): String {
        return URLEncoder.encode("eq.$value", Charsets.UTF_8.name())
    }
}
