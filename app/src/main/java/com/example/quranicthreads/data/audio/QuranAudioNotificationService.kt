package com.example.quranicthreads.data.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.graphics.BitmapFactory
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.quranicthreads.MainActivity
import com.example.quranicthreads.R
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class QuranAudioNotificationService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var playbackObserverJob: Job? = null
    private var pendingStopJob: Job? = null
    private var currentTitle: String = "Qur'an audio"
    private var currentSubtitle: String = "Playback active"
    private lateinit var mediaSession: MediaSessionCompat

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        createNotificationChannel()
        mediaSession = MediaSessionCompat(this, "QuranAudioSession").apply {
            isActive = true
            setCallback(
                object : MediaSessionCompat.Callback() {
                    override fun onPlay() = handleTogglePlayback(forcePlay = true)
                    override fun onPause() = handleTogglePlayback(forcePlay = false)
                    override fun onSkipToNext() = handleNext()
                    override fun onSkipToPrevious() = handlePrevious()
                    override fun onStop() = handleStopPlayback()
                },
            )
        }
        observePlayer()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        currentTitle = intent?.getStringExtra(EXTRA_TITLE) ?: currentTitle
        currentSubtitle = intent?.getStringExtra(EXTRA_SUBTITLE) ?: currentSubtitle
        startForeground(NOTIFICATION_ID, buildNotification(QuranAudioPlayerRegistry.player?.isPlaying() == true))

        when (intent?.action) {
            ACTION_TOGGLE -> handleTogglePlayback()
            ACTION_PREVIOUS -> handlePrevious()
            ACTION_NEXT -> handleNext()
            ACTION_STOP -> handleStopPlayback()
            else -> refreshNotification()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        isRunning = false
        pendingStopJob?.cancel()
        playbackObserverJob?.cancel()
        mediaSession.release()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun observePlayer() {
        playbackObserverJob?.cancel()
        playbackObserverJob = serviceScope.launch {
            QuranAudioPlayerRegistry.player?.playbackState?.collectLatest {
                if (!it.hasActiveMedia) {
                    pendingStopJob?.cancel()
                    pendingStopJob = serviceScope.launch {
                        delay(SERVICE_STOP_GRACE_PERIOD_MS)
                        if (QuranAudioPlayerRegistry.player?.hasActiveMedia() != true) {
                            mediaSession.isActive = false
                            stopForeground(STOP_FOREGROUND_REMOVE)
                            stopSelf()
                        }
                    }
                } else {
                    pendingStopJob?.cancel()
                    mediaSession.isActive = true
                    refreshNotification()
                }
            }
        }
    }

    private fun handleTogglePlayback(forcePlay: Boolean? = null) {
        val player = QuranAudioPlayerRegistry.player ?: return
        if (forcePlay == false || (forcePlay == null && player.isPlaying())) {
            player.pause()
        } else {
            player.resume()
        }
        refreshNotification()
    }

    private fun handlePrevious() {
        QuranAudioPlayerRegistry.onPrevious?.invoke()
        refreshNotification()
    }

    private fun handleNext() {
        QuranAudioPlayerRegistry.onNext?.invoke()
        refreshNotification()
    }

    private fun handleStopPlayback() {
        QuranAudioPlayerRegistry.onStop?.invoke() ?: QuranAudioPlayerRegistry.player?.stop()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun refreshNotification() {
        val player = QuranAudioPlayerRegistry.player ?: return
        if (!player.hasActiveMedia()) return
        currentTitle = QuranAudioPlayerRegistry.notificationTitle
        currentSubtitle = QuranAudioPlayerRegistry.notificationSubtitle
        updateMediaSessionState(isPlaying = player.isPlaying())
        startForeground(NOTIFICATION_ID, buildNotification(player.isPlaying()))
    }

    private fun buildNotification(isPlaying: Boolean): Notification {
        val artwork = BitmapFactory.decodeResource(resources, R.mipmap.ic_launcher)
        val openAppIntent = PendingIntent.getActivity(
            this,
            1,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val toggleIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, QuranAudioNotificationService::class.java).setAction(ACTION_TOGGLE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val previousIntent = PendingIntent.getService(
            this,
            3,
            Intent(this, QuranAudioNotificationService::class.java).setAction(ACTION_PREVIOUS),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val nextIntent = PendingIntent.getService(
            this,
            4,
            Intent(this, QuranAudioNotificationService::class.java).setAction(ACTION_NEXT),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopIntent = PendingIntent.getService(
            this,
            5,
            Intent(this, QuranAudioNotificationService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(currentTitle)
            .setContentText(currentSubtitle)
            .setSubText("Quran audio")
            .setContentIntent(openAppIntent)
            .setLargeIcon(artwork)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(
                android.R.drawable.ic_media_previous,
                "Previous",
                previousIntent,
            )
            .addAction(
                if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (isPlaying) "Pause" else "Play",
                toggleIntent,
            )
            .addAction(
                android.R.drawable.ic_media_next,
                "Next",
                nextIntent,
            )
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Stop",
                stopIntent,
            )
            .setStyle(
                androidx.media.app.NotificationCompat.MediaStyle()
                    .setMediaSession(mediaSession.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2),
            )
            .build()
    }

    private fun updateMediaSessionState(isPlaying: Boolean) {
        val state = PlaybackStateCompat.Builder()
            .setActions(
                PlaybackStateCompat.ACTION_PLAY or
                    PlaybackStateCompat.ACTION_PAUSE or
                    PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
                    PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
                    PlaybackStateCompat.ACTION_STOP,
            )
            .setState(
                if (isPlaying) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED,
                QuranAudioPlayerRegistry.player?.currentPositionMs() ?: 0L,
                1f,
            )
            .build()

        val metadata = MediaMetadataCompat.Builder()
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE, currentTitle)
            .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, currentSubtitle)
            .build()

        mediaSession.setPlaybackState(state)
        mediaSession.setMetadata(metadata)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Quran Audio",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Playback controls for Quran recitation"
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        private const val CHANNEL_ID = "quran_audio_playback"
        private const val NOTIFICATION_ID = 4041
        private const val ACTION_TOGGLE = "com.example.quranicthreads.audio.TOGGLE"
        private const val ACTION_PREVIOUS = "com.example.quranicthreads.audio.PREVIOUS"
        private const val ACTION_NEXT = "com.example.quranicthreads.audio.NEXT"
        private const val ACTION_STOP = "com.example.quranicthreads.audio.STOP"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_SUBTITLE = "subtitle"
        private const val SERVICE_STOP_GRACE_PERIOD_MS = 1500L
        @Volatile
        private var isRunning: Boolean = false

        fun startOrUpdate(context: Context, title: String, subtitle: String) {
            val intent = Intent(context, QuranAudioNotificationService::class.java).apply {
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_SUBTITLE, subtitle)
            }
            if (isRunning) {
                context.startService(intent)
            } else {
                runCatching {
                    context.startService(intent)
                }.getOrElse {
                    ContextCompat.startForegroundService(context, intent)
                }
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, QuranAudioNotificationService::class.java))
        }
    }
}
