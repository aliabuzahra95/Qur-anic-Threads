package com.example.quranicthreads.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.quranicthreads.data.backup.AppBackupManager
import com.example.quranicthreads.data.repository.BookmarkRepository
import com.example.quranicthreads.data.repository.ReflectionRepository
import com.example.quranicthreads.data.repository.StudyRepository
import com.example.quranicthreads.data.settings.ReadingPositionStore
import com.example.quranicthreads.data.settings.ReaderSettingsStore
import com.example.quranicthreads.data.supabase.SupabaseAuthRepository
import com.example.quranicthreads.data.supabase.SupabaseSession
import com.example.quranicthreads.data.supabase.SupabaseStudySyncRepository
import com.example.quranicthreads.data.supabase.SupabaseSyncRepository
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@OptIn(FlowPreview::class)
class SupabaseSyncViewModel(
    private val authRepository: SupabaseAuthRepository,
    private val syncRepository: SupabaseSyncRepository,
    private val studySyncRepository: SupabaseStudySyncRepository,
    private val backupManager: AppBackupManager,
    reflectionRepository: ReflectionRepository,
    bookmarkRepository: BookmarkRepository,
    readerSettingsStore: ReaderSettingsStore,
    readingPositionStore: ReadingPositionStore,
    private val studyRepository: StudyRepository,
) : ViewModel() {
    private val busyState = kotlinx.coroutines.flow.MutableStateFlow(SyncBusyState())
    private val cloudOperationMutex = Mutex()
    private var syncJob: Job? = null
    private var autoSyncDelayJob: Job? = null
    private val sessionState = authRepository.session.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null,
    )

    val uiState: StateFlow<SupabaseSyncUiState> = combine(
        sessionState,
        busyState,
    ) { session, busy ->
        SupabaseSyncUiState(
            session = session,
            isBusy = busy.isBusy,
            busyLabel = busy.busyLabel,
            statusMessage = busy.statusMessage,
            statusIsError = busy.statusIsError,
            lastSyncAt = busy.lastSyncAt,
            shouldPromptRestore = busy.shouldPromptRestore,
            shouldConfirmOverwriteCloud = busy.shouldConfirmOverwriteCloud,
            requiresSyncDecision = busy.requiresSyncDecision,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SupabaseSyncUiState(),
    )

    private var autoSyncJob: Job? = null

    init {
        autoSyncJob = viewModelScope.launch {
            reflectionRepository.observeAllReflections()
                .map { Unit }
                .combine(bookmarkRepository.observeAllBookmarks().map { Unit }) { _, _ -> Unit }
                .combine(reflectionRepository.observeAllTags().map { Unit }) { _, _ -> Unit }
                .combine(studyRepository.workspace.map { Unit }) { _, _ -> Unit }
                .combine(readerSettingsStore.settings.map { Unit }) { _, _ -> Unit }
                .combine(readingPositionStore.readingPosition.map { Unit }) { _, _ -> Unit }
                .combine(sessionState) { _, session -> session }
                .collect { session ->
                    scheduleAutoSync(session)
                }
        }
    }

    fun signUp(email: String, password: String) {
        if (busyState.value.isBusy) return
        if (email.isBlank() || password.isBlank()) {
            updateStatus("Email and password are both required.", true)
            return
        }
        busyState.value = busyState.value.copy(
            shouldPromptRestore = false,
            shouldConfirmOverwriteCloud = false,
            requiresSyncDecision = true,
            accountHasCloudBackup = false,
        )
        runBusy("Creating account…") {
            val session = authRepository.signUp(email, password).getOrThrow()
            if (session == null) {
                updateStatus("Account created. Please confirm your email before cloud sync becomes available.", false)
            } else {
                updateStatus(
                    "Account created. Cloud sync is paused until you choose whether to restore cloud data or sync this device explicitly.",
                    false,
                )
            }
        }
    }

    fun signIn(email: String, password: String) {
        if (busyState.value.isBusy) return
        if (email.isBlank() || password.isBlank()) {
            updateStatus("Email and password are both required.", true)
            return
        }
        busyState.value = busyState.value.copy(
            shouldPromptRestore = false,
            shouldConfirmOverwriteCloud = false,
            requiresSyncDecision = true,
            accountHasCloudBackup = false,
        )
        runBusy("Signing in…") {
            autoSyncDelayJob?.cancel()
            authRepository.signIn(email, password).getOrThrow()
            val hasCloudBackup = syncRepository.hasCloudBackup().getOrDefault(false)
            if (hasCloudBackup) {
                busyState.value = busyState.value.copy(
                    shouldPromptRestore = true,
                    requiresSyncDecision = true,
                    shouldConfirmOverwriteCloud = false,
                    accountHasCloudBackup = true,
                )
                updateStatus(
                    "Signed in successfully. A cloud backup was found. Auto-sync is paused until you restore cloud data or explicitly choose to keep this device's data.",
                    false,
                )
            } else {
                busyState.value = busyState.value.copy(
                    shouldPromptRestore = false,
                    requiresSyncDecision = true,
                    shouldConfirmOverwriteCloud = false,
                    accountHasCloudBackup = false,
                )
                updateStatus(
                    "Signed in successfully. No cloud backup was found for this account. Auto-sync is paused until you tap Sync Now.",
                    false,
                )
            }
        }
    }

    fun signOut() {
        if (busyState.value.isBusy) return
        runBusy("Signing out…") {
            autoSyncDelayJob?.cancel()
            syncJob?.cancel()
            authRepository.signOut().getOrThrow()
            busyState.value = busyState.value.copy(
                shouldPromptRestore = false,
                shouldConfirmOverwriteCloud = false,
                requiresSyncDecision = false,
                accountHasCloudBackup = false,
                lastSyncAt = null,
            )
            updateStatus("Signed out.", false)
        }
    }

    fun syncNow(silent: Boolean = false) {
        if (busyState.value.isBusy) return
        if (syncJob?.isActive == true) return
        if (busyState.value.requiresSyncDecision) {
            if (!busyState.value.accountHasCloudBackup) {
                syncJob = viewModelScope.launch {
                    performSyncNowNow(silent = silent)
                }
                return
            }
            if (silent) return
            busyState.value = busyState.value.copy(shouldConfirmOverwriteCloud = true)
            updateStatus(
                "Cloud sync is paused because this account already has cloud data. Restore cloud data first, or confirm that you want to replace it with this device's current data.",
                false,
            )
            return
        }
        syncJob = viewModelScope.launch {
            performSyncNowNow(silent = silent)
        }
    }

    fun confirmOverwriteCloudAndSync() {
        if (busyState.value.isBusy) return
        if (syncJob?.isActive == true) return
        busyState.value = busyState.value.copy(
            shouldConfirmOverwriteCloud = false,
            shouldPromptRestore = false,
            requiresSyncDecision = false,
            accountHasCloudBackup = true,
        )
        syncJob = viewModelScope.launch {
            performSyncNowNow(silent = false)
        }
    }

    fun restoreFromCloud(onRestored: () -> Unit) {
        if (busyState.value.isBusy) return
        runBusy("Restoring…") {
            val backupJson = syncRepository.downloadBackup().getOrThrow()
            backupManager.restoreBackupJsonString(backupJson).getOrThrow()
            studySyncRepository.pushStudyWorkspace(studyRepository).getOrThrow()
            busyState.value = busyState.value.copy(
                shouldPromptRestore = false,
                shouldConfirmOverwriteCloud = false,
                requiresSyncDecision = false,
                accountHasCloudBackup = true,
            )
            updateStatus("Cloud backup restored successfully.", false)
            onRestored()
        }
    }

    fun keepLocalDataForNow() {
        busyState.value = busyState.value.copy(
            shouldPromptRestore = false,
            shouldConfirmOverwriteCloud = false,
            requiresSyncDecision = true,
            accountHasCloudBackup = true,
        )
        updateStatus(
            "Keeping this device's local data for now. Auto-sync stays paused until you tap Sync Now and confirm replacing the cloud backup.",
            false,
        )
    }

    fun dismissOverwriteCloudPrompt() {
        busyState.value = busyState.value.copy(shouldConfirmOverwriteCloud = false)
    }

    fun clearStatus() {
        busyState.value = busyState.value.copy(statusMessage = null)
    }

    private fun runBusy(
        label: String?,
        block: suspend () -> Unit,
    ) {
        viewModelScope.launch {
            cloudOperationMutex.withLock {
                busyState.value = busyState.value.copy(isBusy = true, busyLabel = label)
                runCatching { block() }
                    .onFailure { error ->
                        if (error is CancellationException) return@onFailure
                        updateStatus(error.message ?: "Something went wrong.", true)
                    }
                busyState.value = busyState.value.copy(isBusy = false, busyLabel = null)
            }
        }
    }

    private fun updateStatus(message: String, isError: Boolean) {
        busyState.value = busyState.value.copy(
            statusMessage = message,
            statusIsError = isError,
        )
    }

    private fun scheduleAutoSync(session: SupabaseSession?) {
        autoSyncDelayJob?.cancel()
        if (
            session == null ||
            busyState.value.isBusy ||
            busyState.value.shouldPromptRestore ||
            busyState.value.requiresSyncDecision
        ) return
        autoSyncDelayJob = viewModelScope.launch {
            delay(1500)
            if (!busyState.value.isBusy && backupManager.hasMeaningfulLocalData()) {
                if (syncJob?.isActive != true) {
                    syncJob = launch { performSyncNowNow(silent = true) }
                }
            }
        }
    }

    private suspend fun performSyncNowNow(silent: Boolean) {
        cloudOperationMutex.withLock {
            val shouldManageBusyState = !busyState.value.isBusy
            if (shouldManageBusyState) {
                busyState.value = busyState.value.copy(
                    isBusy = true,
                    busyLabel = if (silent) null else "Syncing…",
                )
            } else if (!silent) {
                busyState.value = busyState.value.copy(
                    busyLabel = "Syncing…",
                )
            }
            runCatching {
                studySyncRepository.syncStudyWorkspace(studyRepository).getOrThrow()
                val backupJson = backupManager.createBackupJsonString()
                syncRepository.uploadBackup(backupJson).getOrThrow()
            }.onSuccess {
                busyState.value = busyState.value.copy(
                    lastSyncAt = System.currentTimeMillis(),
                    requiresSyncDecision = false,
                    shouldConfirmOverwriteCloud = false,
                    shouldPromptRestore = false,
                    accountHasCloudBackup = true,
                )
                if (!silent) {
                    updateStatus("Synced to cloud successfully.", false)
                }
            }.onFailure { error ->
                if (error is CancellationException) return@onFailure
                updateStatus(error.message ?: "Something went wrong.", true)
            }
            if (shouldManageBusyState) {
                busyState.value = busyState.value.copy(isBusy = false, busyLabel = null)
            } else if (!silent) {
                busyState.value = busyState.value.copy(busyLabel = null)
            }
        }
    }

    companion object {
        fun factory(
            authRepository: SupabaseAuthRepository,
            syncRepository: SupabaseSyncRepository,
            studySyncRepository: SupabaseStudySyncRepository,
            backupManager: AppBackupManager,
            reflectionRepository: ReflectionRepository,
            bookmarkRepository: BookmarkRepository,
            readerSettingsStore: ReaderSettingsStore,
            readingPositionStore: ReadingPositionStore,
            studyRepository: StudyRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return SupabaseSyncViewModel(
                    authRepository = authRepository,
                    syncRepository = syncRepository,
                    studySyncRepository = studySyncRepository,
                    backupManager = backupManager,
                    reflectionRepository = reflectionRepository,
                    bookmarkRepository = bookmarkRepository,
                    readerSettingsStore = readerSettingsStore,
                    readingPositionStore = readingPositionStore,
                    studyRepository = studyRepository,
                ) as T
            }
        }
    }
}

data class SupabaseSyncUiState(
    val session: SupabaseSession? = null,
    val isBusy: Boolean = false,
    val busyLabel: String? = null,
    val statusMessage: String? = null,
    val statusIsError: Boolean = false,
    val lastSyncAt: Long? = null,
    val shouldPromptRestore: Boolean = false,
    val shouldConfirmOverwriteCloud: Boolean = false,
    val requiresSyncDecision: Boolean = false,
)

private data class SyncBusyState(
    val isBusy: Boolean = false,
    val busyLabel: String? = null,
    val statusMessage: String? = null,
    val statusIsError: Boolean = false,
    val lastSyncAt: Long? = null,
    val shouldPromptRestore: Boolean = false,
    val shouldConfirmOverwriteCloud: Boolean = false,
    val requiresSyncDecision: Boolean = false,
    val accountHasCloudBackup: Boolean = false,
)
