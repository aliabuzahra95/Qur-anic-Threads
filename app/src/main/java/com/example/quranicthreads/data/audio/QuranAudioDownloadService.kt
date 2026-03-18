package com.example.quranicthreads.data.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.quranicthreads.MainActivity
import com.example.quranicthreads.R
import com.example.quranicthreads.data.model.AudioReciterUiModel
import com.example.quranicthreads.data.repository.QuranAudioRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class QuranAudioDownloadService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioRepository by lazy { QuranAudioRepository(applicationContext) }
    private var stateObserverJob: Job? = null
    private var currentTitle: String = "Preparing audio download"
    private val pendingQueue = ArrayDeque<DownloadRequest>()
    private var activeDownload: DownloadRequest? = null
    private var queueProcessorJob: Job? = null
    private var activeCompletionSignal: CompletableDeferred<Unit>? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        observeDownloadStates()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_START_DOWNLOAD) {
            val reciterId = intent.getIntExtra(EXTRA_RECITER_ID, -1)
            val reciterName = intent.getStringExtra(EXTRA_RECITER_NAME).orEmpty()
            val surahNumber = intent.getIntExtra(EXTRA_SURAH_NUMBER, -1)
            if (reciterId > 0 && reciterName.isNotBlank() && surahNumber > 0) {
                enqueueDownload(
                    reciter = AudioReciterUiModel(id = reciterId, name = reciterName),
                    surahNumber = surahNumber,
                )
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        stateObserverJob?.cancel()
        queueProcessorJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun enqueueDownload(
        reciter: AudioReciterUiModel,
        surahNumber: Int,
    ) {
        val request = DownloadRequest(reciter, surahNumber)
        val alreadyQueued = pendingQueue.any { it.downloadKey == request.downloadKey }
        val alreadyActive = activeDownload?.downloadKey == request.downloadKey
        val currentState = audioRepository.currentDownloadState(reciter.id, surahNumber)
        if (alreadyQueued || alreadyActive || currentState is QuranAudioRepository.SurahDownloadState.Downloaded) {
            return
        }
        pendingQueue += request
        publishQueueStates()
        startForeground(NOTIFICATION_ID, buildNotification(progress = null, status = queueStatus()))
        processQueue()
    }

    private fun processQueue() {
        if (queueProcessorJob?.isActive == true) return
        queueProcessorJob = serviceScope.launch(Dispatchers.IO) {
            while (activeDownload != null || pendingQueue.isNotEmpty()) {
                if (activeDownload == null) {
                    val next = pendingQueue.removeFirstOrNull() ?: break
                    activeDownload = next
                    publishQueueStates()
                    currentTitle = "Downloading ${next.reciter.name} - Surah ${next.surahNumber}"
                    activeCompletionSignal = CompletableDeferred()
                    audioRepository.downloadSurah(next.reciter, next.surahNumber)
                    activeCompletionSignal?.await()
                    activeCompletionSignal = null
                    activeDownload = null
                    publishQueueStates()
                }
            }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun publishQueueStates() {
        pendingQueue.forEachIndexed { index, request ->
            audioRepository.markQueued(
                reciterId = request.reciter.id,
                surahNumber = request.surahNumber,
                position = index + 1,
            )
        }
    }

    private fun observeDownloadStates() {
        stateObserverJob?.cancel()
        stateObserverJob = serviceScope.launch {
            audioRepository.surahDownloadStates.collectLatest { states ->
                val active = activeDownload ?: return@collectLatest
                val key = active.downloadKey
                when (val state = states[key]) {
                    is QuranAudioRepository.SurahDownloadState.Queued -> {
                        startForeground(
                            NOTIFICATION_ID,
                            buildNotification(progress = null, status = queueStatus()),
                        )
                    }

                    is QuranAudioRepository.SurahDownloadState.Downloading -> {
                        startForeground(
                            NOTIFICATION_ID,
                            buildNotification(
                                progress = state.progressPercent,
                                status = "${state.progressPercent}% downloaded",
                            ),
                        )
                    }

                    is QuranAudioRepository.SurahDownloadState.Downloaded -> {
                        startForeground(
                            NOTIFICATION_ID,
                            buildNotification(progress = 100, status = "Download complete"),
                        )
                        activeCompletionSignal?.complete(Unit)
                    }

                    is QuranAudioRepository.SurahDownloadState.Failed -> {
                        startForeground(
                            NOTIFICATION_ID,
                            buildNotification(progress = null, status = state.message),
                        )
                        activeCompletionSignal?.complete(Unit)
                    }

                    else -> Unit
                }
            }
        }
    }

    private fun queueStatus(): String {
        val queuedCount = pendingQueue.size
        return if (queuedCount > 0) "$queuedCount more in queue" else "Starting download..."
    }

    private fun buildNotification(
        progress: Int?,
        status: String,
    ): Notification {
        val openAppIntent = android.app.PendingIntent.getActivity(
            this,
            21,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(currentTitle)
            .setContentText(status)
            .setContentIntent(openAppIntent)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setOnlyAlertOnce(true)
            .setOngoing(progress != null && progress < 100)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setProgress(100, progress ?: 0, progress == null)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Audio Downloads",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Foreground downloads for Quran audio"
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        private const val CHANNEL_ID = "quran_audio_downloads"
        private const val NOTIFICATION_ID = 4042
        private const val ACTION_START_DOWNLOAD = "com.example.quranicthreads.audio.START_DOWNLOAD"
        private const val EXTRA_RECITER_ID = "reciter_id"
        private const val EXTRA_RECITER_NAME = "reciter_name"
        private const val EXTRA_SURAH_NUMBER = "surah_number"

        fun startDownload(
            context: Context,
            reciter: AudioReciterUiModel,
            surahNumber: Int,
        ) {
            val intent = Intent(context, QuranAudioDownloadService::class.java).apply {
                action = ACTION_START_DOWNLOAD
                putExtra(EXTRA_RECITER_ID, reciter.id)
                putExtra(EXTRA_RECITER_NAME, reciter.name)
                putExtra(EXTRA_SURAH_NUMBER, surahNumber)
            }
            ContextCompat.startForegroundService(context, intent)
        }
    }

    private data class DownloadRequest(
        val reciter: AudioReciterUiModel,
        val surahNumber: Int,
    ) {
        val downloadKey: String = "${reciter.id}:$surahNumber"
    }
}
