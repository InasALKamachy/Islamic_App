package com.example.notifications

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Coordinates playback exclusivity across Quran audio, memorization recording,
 * and foreground adhan playback so they never play simultaneously.
 */
object AudioPlaybackCoordinator {
    @Volatile
    private var memorizationRecording: Boolean = false

    @Volatile
    private var stopQuranCallback: (() -> Unit)? = null

    private val _isAdhanPlaying = MutableStateFlow(false)
    val isAdhanPlaying: StateFlow<Boolean> = _isAdhanPlaying.asStateFlow()

    fun registerQuranStopper(callback: () -> Unit) {
        stopQuranCallback = callback
    }

    fun requestStopQuranAudio() {
        runCatching { stopQuranCallback?.invoke() }
    }

    fun setMemorizationRecording(recording: Boolean) {
        memorizationRecording = recording
    }

    fun isMemorizationRecording(): Boolean = memorizationRecording

    fun setAdhanPlaying(playing: Boolean) {
        _isAdhanPlaying.value = playing
    }
}
