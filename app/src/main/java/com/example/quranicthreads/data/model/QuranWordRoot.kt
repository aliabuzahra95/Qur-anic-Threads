package com.example.quranicthreads.data.model

data class QuranWordRootEntry(
    val surah: Int,
    val ayah: Int,
    val wordIndex: Int,
    val root: String,
    val lemma: String,
)

data class QuranWordPopupUiState(
    val surahNumber: Int,
    val ayahNumber: Int,
    val wordIndex: Int,
    val arabicWord: String,
    val verseText: String,
    val root: String? = null,
    val lemma: String? = null,
    val translation: String? = null,
    val isAudioLoading: Boolean = false,
    val isAudioPlaying: Boolean = false,
) {
    val hasMorphology: Boolean
        get() = !root.isNullOrBlank() || !lemma.isNullOrBlank()
}
