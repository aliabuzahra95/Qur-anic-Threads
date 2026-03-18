package com.example.quranicthreads.data.audio

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class QuranWordAudioPlayer {
    private var mediaPlayer: MediaPlayer? = null
    private val handler = Handler(Looper.getMainLooper())
    private var requestCounter = 0L
    private var pendingEndMs = 0L
    private var completionCallback: (() -> Unit)? = null
    private var errorCallback: (() -> Unit)? = null
    private val _playbackState = MutableStateFlow(PlaybackState())

    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    fun play(
        source: String,
        startMs: Long,
        endMs: Long,
        onStarted: () -> Unit,
        onCompleted: () -> Unit,
        onError: () -> Unit,
    ) {
        stop()
        requestCounter += 1
        val requestId = requestCounter
        pendingEndMs = endMs
        completionCallback = onCompleted
        errorCallback = onError

        val player = MediaPlayer()
        mediaPlayer = player
        updateState(isLoading = true, isPlaying = false)

        player.setAudioAttributes(
            AudioAttributes.Builder()
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .build(),
        )
        player.setDataSource(source)
        player.setOnPreparedListener {
            if (!isCurrentRequest(it, requestId)) {
                it.release()
                return@setOnPreparedListener
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                it.seekTo(startMs.coerceAtLeast(0L), MediaPlayer.SEEK_CLOSEST_SYNC)
            } else {
                @Suppress("DEPRECATION")
                it.seekTo(startMs.coerceAtLeast(0L).toInt())
            }
        }
        player.setOnSeekCompleteListener {
            if (!isCurrentRequest(it, requestId)) return@setOnSeekCompleteListener
            it.start()
            updateState(isLoading = false, isPlaying = true)
            onStarted()
            scheduleStop(requestId)
        }
        player.setOnCompletionListener {
            if (!isCurrentRequest(it, requestId)) return@setOnCompletionListener
            val callback = completionCallback
            stop()
            callback?.invoke()
        }
        player.setOnErrorListener { _, _, _ ->
            val callback = errorCallback
            stop()
            callback?.invoke()
            true
        }
        player.prepareAsync()
    }

    fun stop() {
        handler.removeCallbacksAndMessages(null)
        mediaPlayer?.runCatching {
            if (isPlaying) stop()
            reset()
            release()
        }
        mediaPlayer = null
        completionCallback = null
        errorCallback = null
        updateState(isLoading = false, isPlaying = false)
    }

    fun release() {
        stop()
    }

    private fun scheduleStop(requestId: Long) {
        handler.post(object : Runnable {
            override fun run() {
                val player = mediaPlayer
                if (player == null || !isCurrentRequest(player, requestId)) return
                if (player.currentPosition.toLong() >= pendingEndMs) {
                    val callback = completionCallback
                    stop()
                    callback?.invoke()
                    return
                }
                handler.postDelayed(this, 24L)
            }
        })
    }

    private fun isCurrentRequest(player: MediaPlayer, requestId: Long): Boolean {
        return player === mediaPlayer && requestId == requestCounter
    }

    private fun updateState(isLoading: Boolean, isPlaying: Boolean) {
        _playbackState.value = PlaybackState(isLoading = isLoading, isPlaying = isPlaying)
    }

    data class PlaybackState(
        val isLoading: Boolean = false,
        val isPlaying: Boolean = false,
    )
}
