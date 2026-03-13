package com.example.quranicthreads.data.audio

object QuranAudioPlayerRegistry {
    @Volatile
    var player: QuranAudioPlayer? = null

    @Volatile
    var notificationTitle: String = "Qur'an audio"

    @Volatile
    var notificationSubtitle: String = "Playback active"

    @Volatile
    var onPrevious: (() -> Unit)? = null

    @Volatile
    var onNext: (() -> Unit)? = null

    @Volatile
    var onStop: (() -> Unit)? = null
}
