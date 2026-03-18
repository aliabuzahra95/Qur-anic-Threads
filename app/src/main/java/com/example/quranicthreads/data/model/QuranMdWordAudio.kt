package com.example.quranicthreads.data.model

data class QuranMdWordAudioEntry(
    val surah: Int,
    val ayah: Int,
    val wordIndex: Int,
    val wordAr: String,
    val wordEn: String,
    val audioPath: String,
    val rowOffset: Int,
)
