package com.example.quranicthreads.data.repository

import android.content.Context
import com.example.quranicthreads.data.model.StudyCollectionUi
import com.example.quranicthreads.data.model.StudyDeletedItem
import com.example.quranicthreads.data.model.StudyEditorRequest
import com.example.quranicthreads.data.model.StudyInlineStyle
import com.example.quranicthreads.data.model.StudyLinkedAyahBlock
import com.example.quranicthreads.data.model.StudyLinkedNoteReference
import com.example.quranicthreads.data.model.StudyNoteUi
import com.example.quranicthreads.data.model.StudySectionUi
import com.example.quranicthreads.data.model.StudyStyleMark
import com.example.quranicthreads.data.model.StudySyncCollection
import com.example.quranicthreads.data.model.StudySyncNote
import com.example.quranicthreads.data.model.StudySyncSection
import com.example.quranicthreads.data.model.StudySyncSnapshot
import com.example.quranicthreads.data.model.StudyWorkspace
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

class StudyRepository private constructor(
    private val context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val storageFile = File(context.filesDir, "study_workspace.json")
    private val loaded = CompletableDeferred<Unit>()
    private val workspaceState = MutableStateFlow(StudyWorkspace())
    private val editorRequestState = MutableStateFlow<StudyEditorRequest?>(null)

    val workspace: StateFlow<StudyWorkspace> = workspaceState.asStateFlow()
    val editorRequest: StateFlow<StudyEditorRequest?> = editorRequestState.asStateFlow()

    init {
        scope.launch {
            workspaceState.value = loadWorkspace()
            loaded.complete(Unit)
        }
    }

    suspend fun getCurrentWorkspace(): StudyWorkspace {
        loaded.await()
        return workspaceState.value
    }

    suspend fun hasMeaningfulStudyData(): Boolean {
        return getCurrentWorkspace().collections.isNotEmpty()
    }

    suspend fun createCollection(title: String): Long {
        val trimmed = title.trim()
        require(trimmed.isNotBlank()) { "Collection name is required." }
        var newId = 0L
        updateWorkspace { workspace ->
            val now = System.currentTimeMillis()
            newId = nextCollectionId(workspace)
            workspace.copy(
                collections = workspace.collections + StudyCollectionUi(
                    id = newId,
                    title = trimmed,
                    createdAt = now,
                    updatedAt = now,
                    notes = emptyList(),
                    sections = emptyList(),
                ),
            )
        }
        return newId
    }

    suspend fun getOrCreateCollection(title: String): Long {
        val trimmed = title.trim()
        require(trimmed.isNotBlank()) { "Collection name is required." }
        loaded.await()
        workspaceState.value.collections.firstOrNull {
            it.title.equals(trimmed, ignoreCase = true)
        }?.let { return it.id }
        return createCollection(trimmed)
    }

    suspend fun renameCollection(collectionId: Long, title: String) {
        val trimmed = title.trim()
        require(trimmed.isNotBlank()) { "Collection name is required." }
        updateWorkspace { workspace ->
            workspace.copy(
                collections = workspace.collections.map { collection ->
                    if (collection.id == collectionId) {
                        collection.copy(
                            title = trimmed,
                            updatedAt = System.currentTimeMillis(),
                        )
                    } else {
                        collection
                    }
                },
            )
        }
    }

    suspend fun deleteCollection(collectionId: Long) {
        updateWorkspace { workspace ->
            val now = System.currentTimeMillis()
            val deletedCollection = workspace.collections.firstOrNull { it.id == collectionId }
            workspace.copy(
                collections = workspace.collections.filterNot { it.id == collectionId },
                deletedCollections = workspace.deletedCollections.replaceWithTombstone(
                    deletedCollection?.let { StudyDeletedItem(collectionId, now) },
                ),
                deletedSections = workspace.deletedSections.addAllTombstones(
                    deletedCollection?.sections.orEmpty().map { section -> StudyDeletedItem(section.id, now) },
                ),
                deletedNotes = workspace.deletedNotes.addAllTombstones(
                    buildList {
                        deletedCollection?.notes?.forEach { add(StudyDeletedItem(it.id, now)) }
                        deletedCollection?.sections.orEmpty().forEach { section ->
                            section.notes.forEach { note -> add(StudyDeletedItem(note.id, now)) }
                        }
                    },
                ),
            )
        }
    }

    suspend fun createSection(collectionId: Long, title: String): Long {
        val trimmed = title.trim()
        require(trimmed.isNotBlank()) { "Section name is required." }
        var newId = 0L
        updateWorkspace { workspace ->
            val now = System.currentTimeMillis()
            newId = nextSectionId(workspace)
            workspace.copy(
                collections = workspace.collections.map { collection ->
                    if (collection.id == collectionId) {
                        collection.copy(
                            updatedAt = now,
                            sections = collection.sections + StudySectionUi(
                                id = newId,
                                collectionId = collectionId,
                                title = trimmed,
                                createdAt = now,
                                updatedAt = now,
                                notes = emptyList(),
                            ),
                        )
                    } else {
                        collection
                    }
                },
            )
        }
        return newId
    }

    suspend fun renameSection(sectionId: Long, title: String) {
        val trimmed = title.trim()
        require(trimmed.isNotBlank()) { "Section name is required." }
        updateWorkspace { workspace ->
            val now = System.currentTimeMillis()
            workspace.copy(
                collections = workspace.collections.map { collection ->
                    collection.copy(
                        sections = collection.sections.map { section ->
                            if (section.id == sectionId) {
                                section.copy(title = trimmed, updatedAt = now)
                            } else {
                                section
                            }
                        },
                    )
                },
            )
        }
    }

    suspend fun deleteSection(sectionId: Long) {
        updateWorkspace { workspace ->
            val now = System.currentTimeMillis()
            val deletedSection = workspace.collections.flatMap { it.sections }.firstOrNull { it.id == sectionId }
            workspace.copy(
                collections = workspace.collections.map { collection ->
                    collection.copy(
                        sections = collection.sections.filterNot { it.id == sectionId },
                    )
                },
                deletedSections = workspace.deletedSections.replaceWithTombstone(
                    deletedSection?.let { StudyDeletedItem(sectionId, now) },
                ),
                deletedNotes = workspace.deletedNotes.addAllTombstones(
                    deletedSection?.notes.orEmpty().map { note -> StudyDeletedItem(note.id, now) },
                ),
            )
        }
    }

    suspend fun saveNote(
        noteId: Long?,
        collectionId: Long,
        sectionId: Long?,
        title: String,
        body: String,
        linkedAyahBlocks: List<StudyLinkedAyahBlock>,
        styleMarks: List<StudyStyleMark>,
    ): Long? {
        val normalizedBlocks = linkedAyahBlocks.distinctBy { it.tokenId }
        val normalizedBody = body.withInlineAyahBlocks(normalizedBlocks)
        val trimmedTitle = title.trim()
        val trimmedBody = normalizedBody.trim()
        if (trimmedTitle.isBlank() && trimmedBody.isBlank()) return noteId

        var resolvedId = noteId ?: 0L
        updateWorkspace { workspace ->
            val now = System.currentTimeMillis()
            val existingNote = workspace.collections
                .flatMap { collection ->
                    collection.notes + collection.sections.flatMap { it.notes }
                }
                .firstOrNull { it.id == noteId }
            val destinationCollectionId = workspace.collections
                .firstOrNull { it.id == collectionId }
                ?.id
                ?: existingNote?.collectionId
                ?: collectionId
            val destinationSectionId = sectionId?.takeIf { requestedSectionId ->
                workspace.collections
                    .firstOrNull { it.id == destinationCollectionId }
                    ?.sections
                    ?.any { it.id == requestedSectionId } == true
            }

            if (existingNote == null) {
                resolvedId = nextNoteId(workspace)
                workspace.copy(
                    collections = workspace.collections.map { collection ->
                        if (collection.id != destinationCollectionId) {
                            collection
                        } else if (destinationSectionId == null) {
                            collection.copy(
                                updatedAt = now,
                                notes = collection.notes + StudyNoteUi(
                                    id = resolvedId,
                                    collectionId = destinationCollectionId,
                                    sectionId = null,
                                    title = trimmedTitle,
                                    body = normalizedBody,
                                    linkedAyahBlocks = normalizedBlocks,
                                    styleMarks = styleMarks,
                                    isPinned = false,
                                    createdAt = now,
                                    updatedAt = now,
                                ),
                            )
                        } else {
                            collection.copy(
                                updatedAt = now,
                                sections = collection.sections.map { section ->
                                    if (section.id == destinationSectionId) {
                                        section.copy(
                                            updatedAt = now,
                                            notes = section.notes + StudyNoteUi(
                                                id = resolvedId,
                                                collectionId = destinationCollectionId,
                                                sectionId = destinationSectionId,
                                                title = trimmedTitle,
                                                body = normalizedBody,
                                                linkedAyahBlocks = normalizedBlocks,
                                                styleMarks = styleMarks,
                                                isPinned = false,
                                                createdAt = now,
                                                updatedAt = now,
                                            ),
                                        )
                                    } else {
                                        section
                                    }
                                },
                            )
                        }
                    },
                    deletedNotes = workspace.deletedNotes.filterNot { it.id == resolvedId },
                )
            } else {
                resolvedId = existingNote.id
                workspace.copy(
                    collections = workspace.collections.map { collection ->
                        when {
                            collection.id == destinationCollectionId && destinationSectionId == null -> {
                                collection.copy(
                                    updatedAt = now,
                                    notes = (collection.notes.filterNot { it.id == existingNote.id } + existingNote.copy(
                                        collectionId = destinationCollectionId,
                                        sectionId = null,
                                        title = trimmedTitle,
                                        body = normalizedBody,
                                        linkedAyahBlocks = normalizedBlocks,
                                        styleMarks = styleMarks,
                                        updatedAt = now,
                                    )),
                                    sections = collection.sections.map { section ->
                                        section.copy(
                                            updatedAt = if (section.notes.any { it.id == existingNote.id }) now else section.updatedAt,
                                            notes = section.notes.filterNot { it.id == existingNote.id },
                                        )
                                    },
                                )
                            }
                            collection.id == destinationCollectionId && destinationSectionId != null -> {
                                collection.copy(
                                    updatedAt = now,
                                    notes = collection.notes.filterNot { it.id == existingNote.id },
                                    sections = collection.sections.map { section ->
                                        when {
                                            section.id == destinationSectionId -> {
                                                section.copy(
                                                    updatedAt = now,
                                                    notes = section.notes.filterNot { it.id == existingNote.id } + existingNote.copy(
                                                        collectionId = destinationCollectionId,
                                                        sectionId = destinationSectionId,
                                                        title = trimmedTitle,
                                                        body = normalizedBody,
                                                        linkedAyahBlocks = normalizedBlocks,
                                                        styleMarks = styleMarks,
                                                        updatedAt = now,
                                                    ),
                                                )
                                            }
                                            section.notes.any { it.id == existingNote.id } -> {
                                                section.copy(
                                                    updatedAt = now,
                                                    notes = section.notes.filterNot { it.id == existingNote.id },
                                                )
                                            }
                                            else -> section
                                        }
                                    },
                                )
                            }
                            else -> {
                                collection.copy(
                                    updatedAt = if (collection.notes.any { it.id == existingNote.id } || collection.sections.any { section -> section.notes.any { it.id == existingNote.id } }) now else collection.updatedAt,
                                    notes = collection.notes.filterNot { it.id == existingNote.id },
                                    sections = collection.sections.map { section ->
                                        if (section.notes.any { it.id == existingNote.id }) {
                                            section.copy(
                                                updatedAt = now,
                                                notes = section.notes.filterNot { it.id == existingNote.id },
                                            )
                                        } else {
                                            section
                                        }
                                    },
                                )
                            }
                        }
                    },
                    deletedNotes = workspace.deletedNotes.filterNot { it.id == existingNote.id },
                )
            }
        }
        return resolvedId
    }

    suspend fun createEmptyNote(
        collectionId: Long,
        sectionId: Long? = null,
    ): Long {
        var newId = 0L
        updateWorkspace { workspace ->
            val now = System.currentTimeMillis()
            newId = nextNoteId(workspace)
            workspace.copy(
                collections = workspace.collections.map { collection ->
                    if (collection.id != collectionId) {
                        collection
                    } else if (sectionId == null) {
                        collection.copy(
                            updatedAt = now,
                            notes = collection.notes + StudyNoteUi(
                                id = newId,
                                collectionId = collectionId,
                                sectionId = null,
                                title = "",
                                body = "",
                                linkedAyahBlocks = emptyList(),
                                styleMarks = emptyList(),
                                isPinned = false,
                                createdAt = now,
                                updatedAt = now,
                            ),
                        )
                    } else {
                        collection.copy(
                            updatedAt = now,
                            sections = collection.sections.map { section ->
                                if (section.id == sectionId) {
                                    section.copy(
                                        updatedAt = now,
                                        notes = section.notes + StudyNoteUi(
                                            id = newId,
                                            collectionId = collectionId,
                                            sectionId = sectionId,
                                            title = "",
                                            body = "",
                                            linkedAyahBlocks = emptyList(),
                                            styleMarks = emptyList(),
                                            isPinned = false,
                                            createdAt = now,
                                            updatedAt = now,
                                        ),
                                    )
                                } else {
                                    section
                                }
                            },
                        )
                    }
                },
            )
        }
        return newId
    }

    suspend fun renameNote(noteId: Long, title: String) {
        val trimmed = title.trim()
        require(trimmed.isNotBlank()) { "Note name is required." }
        updateNote(noteId) { note ->
            note.copy(title = trimmed, updatedAt = System.currentTimeMillis())
        }
    }

    suspend fun deleteNote(noteId: Long) {
        updateWorkspace { workspace ->
            val now = System.currentTimeMillis()
            workspace.copy(
                collections = workspace.collections.map { collection ->
                    collection.copy(
                        updatedAt = if (
                            collection.notes.any { it.id == noteId } ||
                            collection.sections.any { section -> section.notes.any { it.id == noteId } }
                        ) now else collection.updatedAt,
                        notes = collection.notes.filterNot { it.id == noteId },
                        sections = collection.sections.map { section ->
                            section.copy(
                                updatedAt = if (section.notes.any { it.id == noteId }) now else section.updatedAt,
                                notes = section.notes.filterNot { it.id == noteId },
                            )
                        },
                    )
                },
                deletedNotes = workspace.deletedNotes.replaceWithTombstone(
                    StudyDeletedItem(noteId, now),
                ),
            )
        }
    }

    suspend fun moveNote(noteId: Long, destinationCollectionId: Long, destinationSectionId: Long?) {
        updateWorkspace { workspace ->
            val now = System.currentTimeMillis()
            val noteToMove = workspace.collections
                .flatMap { collection ->
                    collection.notes + collection.sections.flatMap { it.notes }
                }
                .firstOrNull { it.id == noteId }
                ?: return@updateWorkspace workspace
            val resolvedCollectionId = workspace.collections
                .firstOrNull { it.id == destinationCollectionId }
                ?.id
                ?: noteToMove.collectionId
            val resolvedSectionId = destinationSectionId?.takeIf { requestedSectionId ->
                workspace.collections
                    .firstOrNull { it.id == resolvedCollectionId }
                    ?.sections
                    ?.any { it.id == requestedSectionId } == true
            }

            workspace.copy(
                collections = workspace.collections.map { collection ->
                    when {
                        collection.id == resolvedCollectionId && resolvedSectionId == null -> {
                            collection.copy(
                                updatedAt = now,
                                notes = collection.notes.filterNot { it.id == noteId } + noteToMove.copy(
                                    collectionId = resolvedCollectionId,
                                    sectionId = null,
                                    updatedAt = now,
                                ),
                                sections = collection.sections.map { section ->
                                    if (section.notes.any { it.id == noteId }) {
                                        section.copy(updatedAt = now, notes = section.notes.filterNot { it.id == noteId })
                                    } else section
                                },
                            )
                        }
                        collection.id == resolvedCollectionId && resolvedSectionId != null -> {
                            collection.copy(
                                updatedAt = now,
                                notes = collection.notes.filterNot { it.id == noteId },
                                sections = collection.sections.map { section ->
                                    when {
                                        section.id == resolvedSectionId -> {
                                            section.copy(
                                                updatedAt = now,
                                                notes = section.notes.filterNot { it.id == noteId } + noteToMove.copy(
                                                    collectionId = resolvedCollectionId,
                                                    sectionId = resolvedSectionId,
                                                    updatedAt = now,
                                                ),
                                            )
                                        }
                                        section.notes.any { it.id == noteId } -> {
                                            section.copy(updatedAt = now, notes = section.notes.filterNot { it.id == noteId })
                                        }
                                        else -> section
                                    }
                                },
                            )
                        }
                        else -> {
                            collection.copy(
                                updatedAt = if (collection.notes.any { it.id == noteId } || collection.sections.any { section -> section.notes.any { it.id == noteId } }) now else collection.updatedAt,
                                notes = collection.notes.filterNot { it.id == noteId },
                                sections = collection.sections.map { section ->
                                    if (section.notes.any { it.id == noteId }) {
                                        section.copy(updatedAt = now, notes = section.notes.filterNot { it.id == noteId })
                                    } else {
                                        section
                                    }
                                },
                            )
                        }
                    }
                },
            )
        }
    }

    suspend fun togglePin(noteId: Long) {
        updateNote(noteId) { note ->
            note.copy(
                isPinned = !note.isPinned,
                updatedAt = System.currentTimeMillis(),
            )
        }
    }

    suspend fun replaceWorkspace(workspace: StudyWorkspace) {
        loaded.await()
        mutex.withLock {
            val normalized = normalizeWorkspace(workspace)
            workspaceState.value = normalized
            writeWorkspace(normalized)
        }
    }

    fun observeLinkedNotesForSurah(surahNumber: Int): Flow<Map<Int, List<StudyLinkedNoteReference>>> {
        return workspace.map { currentWorkspace ->
            val groupedNotes = linkedMapOf<Int, MutableList<StudyLinkedNoteReference>>()
            currentWorkspace.collections.forEach { collection ->
                collection.notes.forEach { note ->
                    note.linkedAyahBlocks
                        .filter { it.surahNumber == surahNumber }
                        .forEach { block ->
                            val reference = StudyLinkedNoteReference(
                                collectionId = collection.id,
                                sectionId = null,
                                noteId = note.id,
                                noteTitle = note.title.ifBlank { "Untitled note" },
                                parentLabel = collection.title,
                                preview = note.body.toDisplayBody().trim().take(140),
                            )
                            groupedNotes.getOrPut(block.ayahNumber) { mutableListOf() }.add(reference)
                        }
                }
                collection.sections.forEach { section ->
                    section.notes.forEach { note ->
                        note.linkedAyahBlocks
                            .filter { it.surahNumber == surahNumber }
                            .forEach { block ->
                                val reference = StudyLinkedNoteReference(
                                    collectionId = collection.id,
                                    sectionId = section.id,
                                    noteId = note.id,
                                    noteTitle = note.title.ifBlank { "Untitled note" },
                                    parentLabel = "${collection.title} • ${section.title}",
                                    preview = note.body.toDisplayBody().trim().take(140),
                                )
                                groupedNotes.getOrPut(block.ayahNumber) { mutableListOf() }.add(reference)
                            }
                    }
                }
            }
            groupedNotes.mapValues { (_, notes) -> notes.distinctBy { it.noteId } }
        }
    }

    suspend fun getSyncSnapshot(): StudySyncSnapshot {
        loaded.await()
        return workspaceState.value.toSyncSnapshot()
    }

    suspend fun mergeRemoteSnapshot(remote: StudySyncSnapshot): StudySyncSnapshot {
        loaded.await()
        return mutex.withLock {
            val merged = mergeSyncSnapshots(
                local = workspaceState.value.toSyncSnapshot(),
                remote = remote,
            )
            val normalizedWorkspace = normalizeWorkspace(merged.toWorkspace())
            workspaceState.value = normalizedWorkspace
            writeWorkspace(normalizedWorkspace)
            normalizedWorkspace.toSyncSnapshot()
        }
    }

    fun requestOpenEditor(
        collectionId: Long,
        sectionId: Long?,
        noteId: Long,
    ) {
        editorRequestState.value = StudyEditorRequest(
            collectionId = collectionId,
            sectionId = sectionId,
            noteId = noteId,
        )
    }

    fun consumeEditorRequest() {
        editorRequestState.value = null
    }

    private suspend fun updateNote(
        noteId: Long,
        transform: (StudyNoteUi) -> StudyNoteUi,
    ) {
        updateWorkspace { workspace ->
            workspace.copy(
                collections = workspace.collections.map { collection ->
                    collection.copy(
                        updatedAt = if (collection.notes.any { it.id == noteId } || collection.sections.any { section -> section.notes.any { it.id == noteId } }) {
                            System.currentTimeMillis()
                        } else {
                            collection.updatedAt
                        },
                        notes = collection.notes.map { note ->
                            if (note.id == noteId) transform(note) else note
                        },
                        sections = collection.sections.map { section ->
                            if (section.notes.any { it.id == noteId }) {
                                section.copy(
                                    updatedAt = System.currentTimeMillis(),
                                    notes = section.notes.map { note ->
                                        if (note.id == noteId) transform(note) else note
                                    },
                                )
                            } else {
                                section
                            }
                        },
                    )
                },
            )
        }
    }

    private suspend fun updateWorkspace(
        transform: (StudyWorkspace) -> StudyWorkspace,
    ) {
        loaded.await()
        mutex.withLock {
            val updated = normalizeWorkspace(transform(workspaceState.value))
            workspaceState.value = updated
            writeWorkspace(updated)
        }
    }

    private suspend fun loadWorkspace(): StudyWorkspace = withContext(Dispatchers.IO) {
        if (!storageFile.exists()) {
            val seeded = createSeedWorkspace()
            writeWorkspace(seeded)
            return@withContext seeded
        }

        runCatching { parseWorkspace(JSONObject(storageFile.readText())) }
            .getOrElse {
                preserveCorruptWorkspace()
                val seeded = createSeedWorkspace()
                writeWorkspace(seeded)
                seeded
            }
    }

    private fun writeWorkspace(workspace: StudyWorkspace) {
        storageFile.parentFile?.mkdirs()
        val tempFile = File(storageFile.parentFile, "${storageFile.name}.tmp")
        tempFile.writeText(workspace.toJson().toString())
        moveFileAtomically(tempFile, storageFile)
    }

    private fun preserveCorruptWorkspace() {
        if (!storageFile.exists()) return
        val corruptFile = File(
            storageFile.parentFile,
            "${storageFile.nameWithoutExtension}.corrupt-${System.currentTimeMillis()}.${storageFile.extension.ifBlank { "json" }}",
        )
        runCatching {
            moveFileAtomically(storageFile, corruptFile)
        }
    }

    private fun moveFileAtomically(source: File, destination: File) {
        destination.parentFile?.mkdirs()
        runCatching {
            Files.move(
                source.toPath(),
                destination.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE,
            )
        }.recoverCatching {
            Files.move(
                source.toPath(),
                destination.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
            )
        }.getOrElse { error ->
            if (source.exists() && !source.delete()) {
                source.deleteOnExit()
            }
            throw error
        }
    }

    private fun parseWorkspace(root: JSONObject): StudyWorkspace {
        val collections = root.optJSONArray("collections").toJsonArray().map { collectionJson ->
            val collectionId = collectionJson.getLong("id")
            StudyCollectionUi(
                id = collectionId,
                title = collectionJson.optString("title"),
                createdAt = collectionJson.optLong("createdAt"),
                updatedAt = collectionJson.optLong("updatedAt"),
                notes = collectionJson.optJSONArray("notes").toJsonArray().map { noteJson ->
                    noteJson.toStudyNote(collectionId = collectionId, sectionId = null)
                },
                sections = collectionJson.optJSONArray("sections").toJsonArray().map { sectionJson ->
                    val sectionId = sectionJson.getLong("id")
                    StudySectionUi(
                        id = sectionId,
                        collectionId = collectionId,
                        title = sectionJson.optString("title"),
                        createdAt = sectionJson.optLong("createdAt"),
                        updatedAt = sectionJson.optLong("updatedAt"),
                        notes = sectionJson.optJSONArray("notes").toJsonArray().map { noteJson ->
                            noteJson.toStudyNote(collectionId = collectionId, sectionId = sectionId)
                        },
                    )
                },
            )
        }
        return normalizeWorkspace(
            StudyWorkspace(
                collections = collections,
                deletedCollections = root.optJSONArray("deletedCollections").toDeletedItems(),
                deletedSections = root.optJSONArray("deletedSections").toDeletedItems(),
                deletedNotes = root.optJSONArray("deletedNotes").toDeletedItems(),
            ),
        )
    }

    private fun StudyWorkspace.toJson(): JSONObject {
        return JSONObject().apply {
            put(
                "collections",
                JSONArray(collections.map { collection ->
                    JSONObject().apply {
                        put("id", collection.id)
                        put("title", collection.title)
                        put("createdAt", collection.createdAt)
                        put("updatedAt", collection.updatedAt)
                        put(
                            "notes",
                            JSONArray(collection.notes.map { note -> note.toJson() }),
                        )
                        put(
                            "sections",
                            JSONArray(collection.sections.map { section ->
                                JSONObject().apply {
                                    put("id", section.id)
                                    put("title", section.title)
                                    put("createdAt", section.createdAt)
                                    put("updatedAt", section.updatedAt)
                                    put(
                                        "notes",
                                        JSONArray(section.notes.map { note ->
                                            JSONObject().apply {
                                                put("id", note.id)
                                                put("title", note.title)
                                                put("body", note.body)
                                                put("linkedAyahBlocks", JSONArray(note.linkedAyahBlocks.map { block ->
                                                    JSONObject().apply {
                                                        put("tokenId", block.tokenId)
                                                        put("surahNumber", block.surahNumber)
                                                        put("ayahNumber", block.ayahNumber)
                                                    }
                                                }))
                                                put(
                                                    "styleMarks",
                                                    JSONArray(note.styleMarks.map { mark ->
                                                        JSONObject().apply {
                                                            put("start", mark.start)
                                                            put("end", mark.end)
                                                            put("style", mark.style.name)
                                                        }
                                                    }),
                                                )
                                                put("isPinned", note.isPinned)
                                                put("createdAt", note.createdAt)
                                                put("updatedAt", note.updatedAt)
                                            }
                                        }),
                                    )
                                }
                            }),
                        )
                    }
                }),
            )
            put(
                "deletedCollections",
                JSONArray(deletedCollections.map { deleted ->
                    JSONObject().apply {
                        put("id", deleted.id)
                        put("deletedAt", deleted.deletedAt)
                    }
                }),
            )
            put(
                "deletedSections",
                JSONArray(deletedSections.map { deleted ->
                    JSONObject().apply {
                        put("id", deleted.id)
                        put("deletedAt", deleted.deletedAt)
                    }
                }),
            )
            put(
                "deletedNotes",
                JSONArray(deletedNotes.map { deleted ->
                    JSONObject().apply {
                        put("id", deleted.id)
                        put("deletedAt", deleted.deletedAt)
                    }
                }),
            )
        }
    }

    private fun createSeedWorkspace(): StudyWorkspace {
        return StudyWorkspace()
    }

    private fun nextCollectionId(workspace: StudyWorkspace): Long {
        return workspace.collections.maxOfOrNull { it.id }?.plus(1) ?: 1L
    }

    private fun nextSectionId(workspace: StudyWorkspace): Long {
        return workspace.collections.flatMap { it.sections }.maxOfOrNull { it.id }?.plus(1) ?: 1L
    }

    private fun nextNoteId(workspace: StudyWorkspace): Long {
        return workspace.collections
            .flatMap { collection -> collection.notes + collection.sections.flatMap { it.notes } }
            .maxOfOrNull { it.id }
            ?.plus(1)
            ?: 1L
    }

    private fun JSONObject.toStudyNote(collectionId: Long, sectionId: Long?): StudyNoteUi {
        return StudyNoteUi(
            id = getLong("id"),
            collectionId = collectionId,
            sectionId = sectionId,
            title = optString("title"),
            body = optString("body"),
            linkedAyahBlocks = optJSONArray("linkedAyahBlocks").toLinkedAyahBlocks().ifEmpty {
                optJSONArray("linkedAyahKeys").toLegacyLinkedAyahBlocks()
            },
            styleMarks = optJSONArray("styleMarks").toJsonArray().map { markJson ->
                StudyStyleMark(
                    start = markJson.optInt("start"),
                    end = markJson.optInt("end"),
                    style = runCatching {
                        StudyInlineStyle.valueOf(markJson.optString("style"))
                    }.getOrDefault(StudyInlineStyle.Bold),
                )
            },
            isPinned = optBoolean("isPinned", false),
            createdAt = optLong("createdAt"),
            updatedAt = optLong("updatedAt"),
        )
    }

    private fun StudyNoteUi.toJson(): JSONObject {
        return JSONObject().apply {
            put("id", id)
            put("title", title)
            put("body", body)
            put("linkedAyahBlocks", JSONArray(linkedAyahBlocks.map { block ->
                JSONObject().apply {
                    put("tokenId", block.tokenId)
                    put("surahNumber", block.surahNumber)
                    put("ayahNumber", block.ayahNumber)
                }
            }))
            put(
                "styleMarks",
                JSONArray(styleMarks.map { mark ->
                    JSONObject().apply {
                        put("start", mark.start)
                        put("end", mark.end)
                        put("style", mark.style.name)
                    }
                }),
            )
            put("isPinned", isPinned)
            put("createdAt", createdAt)
            put("updatedAt", updatedAt)
        }
    }

    private fun JSONArray?.toJsonArray(): List<JSONObject> {
        if (this == null) return emptyList()
        return buildList(length()) {
            for (index in 0 until length()) {
                add(getJSONObject(index))
            }
        }
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return buildList(length()) {
            for (index in 0 until length()) {
                add(optString(index))
            }
        }
    }

    private fun JSONArray?.toLinkedAyahBlocks(): List<StudyLinkedAyahBlock> {
        if (this == null) return emptyList()
        return buildList(length()) {
            for (index in 0 until length()) {
                val item = optJSONObject(index) ?: continue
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
        }
    }

    private fun JSONArray?.toLegacyLinkedAyahBlocks(): List<StudyLinkedAyahBlock> {
        return toStringList().mapIndexedNotNull { index, verseKey ->
            val parts = verseKey.split(':', limit = 2)
            val surahNumber = parts.getOrNull(0)?.toIntOrNull() ?: return@mapIndexedNotNull null
            val ayahNumber = parts.getOrNull(1)?.toIntOrNull() ?: return@mapIndexedNotNull null
            StudyLinkedAyahBlock(
                tokenId = "legacy-$surahNumber-$ayahNumber-$index",
                surahNumber = surahNumber,
                ayahNumber = ayahNumber,
            )
        }
    }

    private fun JSONArray?.toDeletedItems(): List<StudyDeletedItem> {
        if (this == null) return emptyList()
        return buildList(length()) {
            for (index in 0 until length()) {
                val item = getJSONObject(index)
                add(
                    StudyDeletedItem(
                        id = item.optLong("id"),
                        deletedAt = item.optLong("deletedAt"),
                    ),
                )
            }
        }.distinctByLatest()
    }

    private fun normalizeWorkspace(workspace: StudyWorkspace): StudyWorkspace {
        val collectionIds = workspace.collections.mapTo(linkedSetOf()) { it.id }
        val normalizedSections = workspace.collections.map { collection ->
            collection.copy(
                sections = collection.sections.filter { it.collectionId == collection.id },
            )
        }
        val sectionIds = normalizedSections.flatMapTo(linkedSetOf()) { collection -> collection.sections.map { it.id } }
        val normalizedCollections = normalizedSections.map { collection ->
            val rootNotes = collection.notes
                .filter { it.collectionId == collection.id }
                .map { note -> note.copy(body = note.body.withInlineAyahBlocks(note.linkedAyahBlocks)) }
            val sections = collection.sections.map { section ->
                section.copy(
                    notes = section.notes
                        .filter { it.collectionId == collection.id && it.sectionId == section.id }
                        .map { note -> note.copy(body = note.body.withInlineAyahBlocks(note.linkedAyahBlocks)) },
                )
            }
            collection.copy(
                notes = rootNotes,
                sections = sections,
            )
        }
        return workspace.copy(
            collections = normalizedCollections,
            deletedCollections = workspace.deletedCollections.distinctByLatest().filterNot { it.id in collectionIds },
            deletedSections = workspace.deletedSections.distinctByLatest().filterNot { it.id in sectionIds },
            deletedNotes = workspace.deletedNotes.distinctByLatest()
                .filterNot { deleted -> normalizedCollections.any { collection ->
                    collection.notes.any { it.id == deleted.id } ||
                        collection.sections.any { section -> section.notes.any { it.id == deleted.id } }
                } },
        )
    }

    private fun StudyWorkspace.toSyncSnapshot(): StudySyncSnapshot {
        return StudySyncSnapshot(
            collections = collections.map { collection ->
                StudySyncCollection(
                    id = collection.id,
                    title = collection.title,
                    createdAt = collection.createdAt,
                    updatedAt = collection.updatedAt,
                )
            },
            sections = collections.flatMap { collection ->
                collection.sections.map { section ->
                    StudySyncSection(
                        id = section.id,
                        collectionId = section.collectionId,
                        title = section.title,
                        createdAt = section.createdAt,
                        updatedAt = section.updatedAt,
                    )
                }
            },
            notes = collections.flatMap { collection ->
                collection.notes.map { note ->
                    note.toSyncNote()
                } + collection.sections.flatMap { section ->
                    section.notes.map { note -> note.toSyncNote() }
                }
            },
            deletedCollections = deletedCollections.distinctByLatest(),
            deletedSections = deletedSections.distinctByLatest(),
            deletedNotes = deletedNotes.distinctByLatest(),
        )
    }

    private fun StudyNoteUi.toSyncNote(): StudySyncNote {
        return StudySyncNote(
            id = id,
            collectionId = collectionId,
            sectionId = sectionId,
            title = title,
            body = body,
            linkedAyahBlocks = linkedAyahBlocks,
            styleMarks = styleMarks,
            isPinned = isPinned,
            createdAt = createdAt,
            updatedAt = updatedAt,
        )
    }

    private fun StudySyncSnapshot.toWorkspace(): StudyWorkspace {
        val activeCollections = collections.associateBy { it.id }
        val validSections = sections.filter { it.collectionId in activeCollections.keys }
        val sectionIds = validSections.associateBy { it.id }
        val notesByCollection = mutableMapOf<Long, MutableList<StudyNoteUi>>()
        val notesBySection = mutableMapOf<Long, MutableList<StudyNoteUi>>()

        notes.forEach { note ->
            if (note.collectionId !in activeCollections.keys) return@forEach
            val normalizedNote = if (note.sectionId != null && note.sectionId !in sectionIds.keys) {
                note.copy(sectionId = null)
            } else {
                note
            }
            if (normalizedNote.sectionId == null) {
                notesByCollection.getOrPut(normalizedNote.collectionId) { mutableListOf() }.add(normalizedNote.toUiNote())
            } else {
                notesBySection.getOrPut(normalizedNote.sectionId) { mutableListOf() }.add(normalizedNote.toUiNote())
            }
        }

        return StudyWorkspace(
            collections = collections
                .sortedBy { it.createdAt }
                .map { collection ->
                    StudyCollectionUi(
                        id = collection.id,
                        title = collection.title,
                        createdAt = collection.createdAt,
                        updatedAt = collection.updatedAt,
                        notes = notesByCollection[collection.id].orEmpty().sortedBy { it.createdAt },
                        sections = validSections
                            .filter { it.collectionId == collection.id }
                            .sortedBy { it.createdAt }
                            .map { section ->
                                StudySectionUi(
                                    id = section.id,
                                    collectionId = section.collectionId,
                                    title = section.title,
                                    createdAt = section.createdAt,
                                    updatedAt = section.updatedAt,
                                    notes = notesBySection[section.id].orEmpty().sortedBy { it.createdAt },
                                )
                            },
                    )
                },
            deletedCollections = deletedCollections.distinctByLatest(),
            deletedSections = deletedSections.distinctByLatest(),
            deletedNotes = deletedNotes.distinctByLatest(),
        )
    }

    private fun StudySyncNote.toUiNote(): StudyNoteUi {
        return StudyNoteUi(
            id = id,
            collectionId = collectionId,
            sectionId = sectionId,
            title = title,
            body = body,
            linkedAyahBlocks = linkedAyahBlocks,
            styleMarks = styleMarks,
            isPinned = isPinned,
            createdAt = createdAt,
            updatedAt = updatedAt,
        )
    }

    private fun mergeSyncSnapshots(
        local: StudySyncSnapshot,
        remote: StudySyncSnapshot,
    ): StudySyncSnapshot {
        return StudySyncSnapshot(
            collections = mergeStates(
                localActive = local.collections.associateBy { it.id },
                localDeleted = local.deletedCollections.associateBy { it.id },
                remoteActive = remote.collections.associateBy { it.id },
                remoteDeleted = remote.deletedCollections.associateBy { it.id },
                updatedAt = { it.updatedAt },
            ).active.values.sortedBy { it.createdAt },
            sections = mergeStates(
                localActive = local.sections.associateBy { it.id },
                localDeleted = local.deletedSections.associateBy { it.id },
                remoteActive = remote.sections.associateBy { it.id },
                remoteDeleted = remote.deletedSections.associateBy { it.id },
                updatedAt = { it.updatedAt },
            ).active.values.sortedBy { it.createdAt },
            notes = mergeStates(
                localActive = local.notes.associateBy { it.id },
                localDeleted = local.deletedNotes.associateBy { it.id },
                remoteActive = remote.notes.associateBy { it.id },
                remoteDeleted = remote.deletedNotes.associateBy { it.id },
                updatedAt = { it.updatedAt },
            ).active.values.sortedBy { it.createdAt },
            deletedCollections = mergeStates(
                localActive = local.collections.associateBy { it.id },
                localDeleted = local.deletedCollections.associateBy { it.id },
                remoteActive = remote.collections.associateBy { it.id },
                remoteDeleted = remote.deletedCollections.associateBy { it.id },
                updatedAt = { it.updatedAt },
            ).deleted.values.sortedBy { it.deletedAt },
            deletedSections = mergeStates(
                localActive = local.sections.associateBy { it.id },
                localDeleted = local.deletedSections.associateBy { it.id },
                remoteActive = remote.sections.associateBy { it.id },
                remoteDeleted = remote.deletedSections.associateBy { it.id },
                updatedAt = { it.updatedAt },
            ).deleted.values.sortedBy { it.deletedAt },
            deletedNotes = mergeStates(
                localActive = local.notes.associateBy { it.id },
                localDeleted = local.deletedNotes.associateBy { it.id },
                remoteActive = remote.notes.associateBy { it.id },
                remoteDeleted = remote.deletedNotes.associateBy { it.id },
                updatedAt = { it.updatedAt },
            ).deleted.values.sortedBy { it.deletedAt },
        )
    }

    private fun <T> mergeStates(
        localActive: Map<Long, T>,
        localDeleted: Map<Long, StudyDeletedItem>,
        remoteActive: Map<Long, T>,
        remoteDeleted: Map<Long, StudyDeletedItem>,
        updatedAt: (T) -> Long,
    ): MergeResult<T> {
        val mergedActive = linkedMapOf<Long, T>()
        val mergedDeleted = linkedMapOf<Long, StudyDeletedItem>()
        val allIds = localActive.keys + localDeleted.keys + remoteActive.keys + remoteDeleted.keys
        allIds.forEach { id ->
            val winner = newestState(
                local = SyncState(localActive[id], localDeleted[id], updatedAt),
                remote = SyncState(remoteActive[id], remoteDeleted[id], updatedAt),
            ) ?: return@forEach
            if (winner.deleted != null) {
                mergedDeleted[id] = winner.deleted
            } else if (winner.active != null) {
                mergedActive[id] = winner.active
            }
        }
        return MergeResult(
            active = mergedActive,
            deleted = mergedDeleted,
        )
    }

    private data class MergeResult<T>(
        val active: Map<Long, T>,
        val deleted: Map<Long, StudyDeletedItem>,
    )

    private class SyncState<T>(
        val active: T?,
        val deleted: StudyDeletedItem?,
        private val updatedAt: (T) -> Long,
    ) {
        val isDeleted: Boolean
            get() = deleted != null
        val timestamp: Long
            get() = deleted?.deletedAt ?: active?.let(updatedAt) ?: Long.MIN_VALUE
    }

    private fun <T> newestState(local: SyncState<T>, remote: SyncState<T>): SyncState<T>? {
        val candidates = listOf(local, remote).filter { it.active != null || it.deleted != null }
        if (candidates.isEmpty()) return null
        return candidates.maxWithOrNull(
            compareBy<SyncState<T>> { it.timestamp }.thenBy { if (it.isDeleted) 1 else 0 },
        )
    }

    private fun List<StudyDeletedItem>.replaceWithTombstone(item: StudyDeletedItem?): List<StudyDeletedItem> {
        if (item == null) return this.distinctByLatest()
        return (filterNot { it.id == item.id } + item).distinctByLatest()
    }

    private fun List<StudyDeletedItem>.addAllTombstones(items: List<StudyDeletedItem>): List<StudyDeletedItem> {
        if (items.isEmpty()) return this.distinctByLatest()
        return (this + items).distinctByLatest()
    }

    private fun List<StudyDeletedItem>.distinctByLatest(): List<StudyDeletedItem> {
        return groupBy { it.id }
            .mapValues { (_, items) -> items.maxByOrNull { it.deletedAt }!! }
            .values
            .sortedBy { it.deletedAt }
    }

    private fun String.withInlineAyahBlocks(blocks: List<StudyLinkedAyahBlock>): String {
        if (blocks.isEmpty()) return this
        var updated = this
        blocks.forEach { block ->
            val token = ayahBlockToken(block.tokenId)
            if (!updated.contains(token)) {
                updated = updated.trimEnd()
                updated = if (updated.isBlank()) {
                    token
                } else {
                    "$updated\n\n$token"
                }
            }
        }
        return updated
    }

    private fun String.toDisplayBody(): String {
        return AYAH_BLOCK_REGEX.replace(this, "").replace(Regex("\\n{3,}"), "\n\n")
    }

    private fun ayahBlockToken(tokenId: String): String = "[[ayah_block:$tokenId]]"

    companion object {
        private val AYAH_BLOCK_REGEX = Regex("\\[\\[ayah_block:[^\\]]+]]")

        @Volatile
        private var instance: StudyRepository? = null

        fun getInstance(context: Context): StudyRepository {
            return instance ?: synchronized(this) {
                instance ?: StudyRepository(context.applicationContext).also { instance = it }
            }
        }
    }
}
