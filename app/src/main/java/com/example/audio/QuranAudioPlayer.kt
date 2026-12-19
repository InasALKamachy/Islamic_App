package com.example.audio

import android.content.Context
import android.util.Log
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.data.model.SurahCatalog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class AudioUiState(
    val isActive: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val surahNumber: Int = 1,
    val surahName: String = "",
    val currentAyah: Int = 1,
    val totalAyahs: Int = 7,
    val currentRepeat: Int = 1,
    val repeatTarget: Int = 1,
    val playbackSpeed: Float = 1.0f,
    val autoContinue: Boolean = true,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val rangeStart: Int? = null,
    val rangeEnd: Int? = null,
    val playlistCount: Int = 0,
    val repeatRange: Boolean = false,
    val error: String? = null
) {
    val isRangeMode: Boolean get() = rangeStart != null && rangeEnd != null && playlistCount > 0
    val rangePosition: Int
        get() {
            val start = rangeStart ?: return 1
            return (currentAyah - start + 1).coerceAtLeast(1)
        }
}

class QuranAudioPlayer(
    context: Context,
    private val scope: CoroutineScope,
    private val urlBuilder: (Int, Int) -> String
) {
    private val _state = MutableStateFlow(AudioUiState())
    val state: StateFlow<AudioUiState> = _state.asStateFlow()

    private var progressJob: Job? = null
    private var consecutiveErrors = 0
    private var keepErrorVisibleOnSkip = false

    private val exoPlayer: ExoPlayer = ExoPlayer.Builder(context.applicationContext)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
                .build(),
            true
        )
        .build()

    private val listener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val s = _state.value
            if (!s.isRangeMode) return
            val transitionedAyah = mediaItem?.mediaId?.toIntOrNull()
                ?: ((s.rangeStart ?: 1) + exoPlayer.currentMediaItemIndex)
            val safeAyah = transitionedAyah.coerceIn(s.rangeStart ?: 1, s.rangeEnd ?: s.totalAyahs)
            _state.update {
                it.copy(
                    currentAyah = safeAyah,
                    positionMs = 0L,
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                )
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_BUFFERING -> {
                    _state.update {
                        it.copy(
                            isBuffering = true,
                            error = if (keepErrorVisibleOnSkip) it.error else null
                        )
                    }
                }
                Player.STATE_READY -> {
                    consecutiveErrors = 0
                    val keepErr = keepErrorVisibleOnSkip
                    keepErrorVisibleOnSkip = false
                    _state.update {
                        it.copy(
                            isBuffering = false,
                            durationMs = exoPlayer.duration.coerceAtLeast(0L),
                            error = if (keepErr) it.error else null
                        )
                    }
                }
                Player.STATE_ENDED -> {
                    handlePlaybackEnded()
                }
                Player.STATE_IDLE -> {
                    _state.update { it.copy(isBuffering = false) }
                }
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) {
                startProgressUpdates()
            } else {
                stopProgressUpdates()
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val s = _state.value
            val failedAyah = s.currentAyah
            val failedAyahLabel = SurahCatalog.toArabicDigits(failedAyah)
            Log.e(TAG, "Audio error on surah=${s.surahNumber} ayah=$failedAyah index=${exoPlayer.currentMediaItemIndex}: ${error.message}")

            if (s.isRangeMode && s.playlistCount > 1) {
                consecutiveErrors++
                val hasNext = exoPlayer.hasNextMediaItem()
                if (hasNext && consecutiveErrors < s.playlistCount) {
                    keepErrorVisibleOnSkip = true
                    _state.update {
                        it.copy(
                            isBuffering = true,
                            error = "تعذر تحميل صوت الآية $failedAyahLabel، تم تخطيها تلقائياً."
                        )
                    }
                    exoPlayer.seekToNextMediaItem()
                    exoPlayer.prepare()
                    exoPlayer.play()
                    return
                }
            }

            keepErrorVisibleOnSkip = false
            _state.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    error = if (s.isRangeMode) {
                        "تعذر تحميل صوت الآية $failedAyahLabel. تحقق من الاتصال وحاول مجدداً."
                    } else {
                        "تعذر تشغيل التلاوة الصوتية للآية $failedAyahLabel. تحقق من الاتصال وحاول مجدداً."
                    }
                )
            }
        }
    }

    init {
        exoPlayer.addListener(listener)
    }

    fun applyDefaults(repeatTarget: Int, speed: Float, autoContinue: Boolean) {
        exoPlayer.playbackParameters = PlaybackParameters(speed.coerceIn(0.5f, 2.0f))
        _state.update {
            it.copy(
                repeatTarget = repeatTarget.coerceIn(1, 10),
                playbackSpeed = speed.coerceIn(0.5f, 2.0f),
                autoContinue = autoContinue
            )
        }
    }

    fun playAyah(
        surahNumber: Int,
        ayahNumber: Int,
        totalAyahs: Int,
        surahName: String,
        resetRepeat: Boolean = true
    ) {
        consecutiveErrors = 0
        keepErrorVisibleOnSkip = false
        val current = _state.value
        val nextRepeat = if (resetRepeat) 1 else current.currentRepeat
        _state.update {
            it.copy(
                isActive = true,
                surahNumber = surahNumber,
                surahName = surahName,
                currentAyah = ayahNumber,
                totalAyahs = totalAyahs,
                currentRepeat = nextRepeat,
                positionMs = 0L,
                durationMs = 0L,
                isBuffering = true,
                rangeStart = null,
                rangeEnd = null,
                playlistCount = 0,
                error = null
            )
        }
        val url = urlBuilder(surahNumber, ayahNumber)
        exoPlayer.repeatMode = Player.REPEAT_MODE_OFF
        exoPlayer.playbackParameters = PlaybackParameters(_state.value.playbackSpeed)
        exoPlayer.setMediaItem(
            MediaItem.Builder()
                .setUri(url)
                .setMediaId(ayahNumber.toString())
                .build()
        )
        exoPlayer.prepare()
        exoPlayer.play()
    }

    /**
     * Builds an ordered ExoPlayer playlist of MediaItems for the inclusive range [fromAyah..toAyah]
     * using setMediaItems(list) so ExoPlayer advances automatically between ayahs and stops
     * after the last ayah (or loops if repeatRange is true).
     */
    fun playRange(
        surahNumber: Int,
        fromAyah: Int,
        toAyah: Int,
        totalAyahs: Int,
        surahName: String,
        repeatRange: Boolean = _state.value.repeatRange
    ) {
        val safeStart = fromAyah.coerceIn(1, totalAyahs.coerceAtLeast(1))
        val safeEnd = toAyah.coerceIn(safeStart, totalAyahs.coerceAtLeast(safeStart))
        val mediaItems = (safeStart..safeEnd).map { ayahNum ->
            val url = urlBuilder(surahNumber, ayahNum)
            MediaItem.Builder()
                .setUri(url)
                .setMediaId(ayahNum.toString())
                .build()
        }
        consecutiveErrors = 0
        keepErrorVisibleOnSkip = false

        Log.d(
            TAG,
            "playRange surah=$surahNumber from=$safeStart to=$safeEnd count=${mediaItems.size} repeat=$repeatRange"
        )

        _state.update {
            it.copy(
                isActive = true,
                surahNumber = surahNumber,
                surahName = surahName,
                currentAyah = safeStart,
                totalAyahs = totalAyahs,
                currentRepeat = 1,
                repeatTarget = 1,
                autoContinue = true,
                rangeStart = safeStart,
                rangeEnd = safeEnd,
                playlistCount = mediaItems.size,
                repeatRange = repeatRange,
                positionMs = 0L,
                durationMs = 0L,
                isBuffering = true,
                error = null
            )
        }
        exoPlayer.repeatMode = if (repeatRange) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF
        exoPlayer.playbackParameters = PlaybackParameters(_state.value.playbackSpeed)
        exoPlayer.setMediaItems(mediaItems, /* startIndex = */ 0, /* startPositionMs = */ 0L)
        exoPlayer.prepare()
        exoPlayer.play()
    }

    /**
     * Plays exactly one ayah and stops automatically when it finishes.
     */
    fun playSingleAyah(
        surahNumber: Int,
        ayahNumber: Int,
        totalAyahs: Int,
        surahName: String
    ) {
        val safeAyah = ayahNumber.coerceIn(1, totalAyahs.coerceAtLeast(1))
        val item = MediaItem.Builder()
            .setUri(urlBuilder(surahNumber, safeAyah))
            .setMediaId(safeAyah.toString())
            .build()
        consecutiveErrors = 0
        keepErrorVisibleOnSkip = false

        _state.update {
            it.copy(
                isActive = true,
                surahNumber = surahNumber,
                surahName = surahName,
                currentAyah = safeAyah,
                totalAyahs = totalAyahs,
                currentRepeat = 1,
                repeatTarget = 1,
                autoContinue = false,
                rangeStart = safeAyah,
                rangeEnd = safeAyah,
                playlistCount = 1,
                positionMs = 0L,
                durationMs = 0L,
                isBuffering = true,
                error = null
            )
        }
        exoPlayer.repeatMode = Player.REPEAT_MODE_OFF
        exoPlayer.playbackParameters = PlaybackParameters(_state.value.playbackSpeed)
        exoPlayer.setMediaItems(listOf(item), /* startIndex = */ 0, /* startPositionMs = */ 0L)
        exoPlayer.prepare()
        exoPlayer.play()
    }

    fun setRepeatRange(enabled: Boolean) {
        _state.update { it.copy(repeatRange = enabled) }
        val s = _state.value
        if (s.isRangeMode && s.playlistCount > 1) {
            exoPlayer.repeatMode = if (enabled) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF
        }
    }

    fun togglePlayPause() {
        val current = _state.value
        if (!current.isActive) return
        if (current.error != null && !exoPlayer.isPlaying && exoPlayer.playbackState == Player.STATE_IDLE) {
            keepErrorVisibleOnSkip = false
            consecutiveErrors = 0
            _state.update { it.copy(error = null, isBuffering = true) }
            exoPlayer.prepare()
            exoPlayer.play()
            return
        }
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
        } else {
            if (exoPlayer.playbackState == Player.STATE_ENDED) {
                keepErrorVisibleOnSkip = false
                consecutiveErrors = 0
                _state.update { it.copy(error = null) }
                if (current.isRangeMode) {
                    exoPlayer.seekTo(0, 0L)
                } else {
                    exoPlayer.seekTo(0L)
                }
            }
            exoPlayer.play()
        }
    }

    fun playNextAyah() {
        val s = _state.value
        if (!s.isActive) return
        if (s.isRangeMode) {
            if (exoPlayer.hasNextMediaItem()) {
                keepErrorVisibleOnSkip = false
                _state.update { it.copy(error = null) }
                exoPlayer.seekToNextMediaItem()
                exoPlayer.play()
            }
            return
        }
        if (s.currentAyah < s.totalAyahs) {
            playAyah(
                surahNumber = s.surahNumber,
                ayahNumber = s.currentAyah + 1,
                totalAyahs = s.totalAyahs,
                surahName = s.surahName,
                resetRepeat = true
            )
        }
    }

    fun playPreviousAyah() {
        val s = _state.value
        if (!s.isActive) return
        if (s.isRangeMode) {
            if (exoPlayer.hasPreviousMediaItem()) {
                keepErrorVisibleOnSkip = false
                _state.update { it.copy(error = null) }
                exoPlayer.seekToPreviousMediaItem()
                exoPlayer.play()
            }
            return
        }
        if (s.currentAyah > 1) {
            playAyah(
                surahNumber = s.surahNumber,
                ayahNumber = s.currentAyah - 1,
                totalAyahs = s.totalAyahs,
                surahName = s.surahName,
                resetRepeat = true
            )
        }
    }

    fun stop() {
        stopProgressUpdates()
        consecutiveErrors = 0
        keepErrorVisibleOnSkip = false
        exoPlayer.stop()
        exoPlayer.clearMediaItems()
        _state.update {
            it.copy(
                isActive = false,
                isPlaying = false,
                isBuffering = false,
                positionMs = 0L,
                durationMs = 0L,
                currentRepeat = 1,
                rangeStart = null,
                rangeEnd = null,
                playlistCount = 0,
                error = null
            )
        }
    }

    fun setRepeatTarget(target: Int) {
        _state.update { it.copy(repeatTarget = target.coerceIn(1, 10)) }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        exoPlayer.playbackParameters = PlaybackParameters(clamped)
        _state.update { it.copy(playbackSpeed = clamped) }
    }

    fun setAutoContinue(enabled: Boolean) {
        _state.update { it.copy(autoContinue = enabled) }
    }

    private fun handlePlaybackEnded() {
        val s = _state.value
        if (s.isRangeMode) {
            // ExoPlayer natively handles advancing through the playlist and looping via repeatMode.
            // STATE_ENDED only fires after the very last ayah when repeatRange is OFF.
            _state.update { it.copy(isPlaying = false, currentRepeat = 1) }
            return
        }

        if (s.currentRepeat < s.repeatTarget) {
            _state.update { it.copy(currentRepeat = s.currentRepeat + 1, positionMs = 0L) }
            exoPlayer.seekTo(0L)
            exoPlayer.play()
        } else if (s.autoContinue && s.currentAyah < s.totalAyahs) {
            playAyah(
                surahNumber = s.surahNumber,
                ayahNumber = s.currentAyah + 1,
                totalAyahs = s.totalAyahs,
                surahName = s.surahName,
                resetRepeat = true
            )
        } else {
            _state.update { it.copy(isPlaying = false, currentRepeat = 1) }
        }
    }

    private fun startProgressUpdates() {
        progressJob?.cancel()
        progressJob = scope.launch(Dispatchers.Main) {
            while (isActive) {
                val s = _state.value
                val currentIdx = exoPlayer.currentMediaItemIndex
                val syncedAyah = if (s.isRangeMode && currentIdx in 0 until s.playlistCount) {
                    ((s.rangeStart ?: 1) + currentIdx).coerceIn(s.rangeStart ?: 1, s.rangeEnd ?: s.totalAyahs)
                } else {
                    s.currentAyah
                }
                _state.update {
                    it.copy(
                        currentAyah = syncedAyah,
                        positionMs = exoPlayer.currentPosition.coerceAtLeast(0L),
                        durationMs = exoPlayer.duration.coerceAtLeast(0L)
                    )
                }
                delay(250L)
            }
        }
    }

    private fun stopProgressUpdates() {
        progressJob?.cancel()
        progressJob = null
    }

    fun release() {
        stopProgressUpdates()
        exoPlayer.removeListener(listener)
        exoPlayer.release()
    }

    companion object {
        private const val TAG = "QuranAudioPlayer"
    }
}
