package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioUiState
import com.example.audio.QuranAudioPlayer
import com.example.data.local.BookmarkEntity
import com.example.data.local.CachedAyahEntity
import com.example.data.local.NoorDatabase
import com.example.data.model.DailyAyah
import com.example.data.model.SurahMeta
import com.example.data.model.ThemeMode
import com.example.data.preferences.NoorPreferences
import com.example.data.preferences.UserSettings
import com.example.data.remote.NetworkModule
import com.example.data.repository.QuranRepository
import com.example.notifications.AdhanPlaybackService
import com.example.notifications.AudioPlaybackCoordinator
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReaderUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val surahMeta: SurahMeta? = null,
    val ayahs: List<CachedAyahEntity> = emptyList(),
    val bookmarkedAyahs: Set<Int> = emptySet(),
    val error: String? = null,
    val targetAyahToScroll: Int? = null
)

class NoorViewModel(application: Application) : AndroidViewModel(application) {

    private val database = NoorDatabase.getInstance(application)
    private val preferences = NoorPreferences(application)
    private val repository = QuranRepository(
        dao = database.quranDao(),
        api = NetworkModule.alQuranApi
    )
    private val audioPlayer = QuranAudioPlayer(
        context = application,
        scope = viewModelScope,
        urlBuilder = repository::buildAudioUrl
    )

    val settings: StateFlow<UserSettings> = preferences.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = UserSettings()
    )

    val cachedSurahNumbers: StateFlow<Set<Int>> = repository.cachedSurahNumbers.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptySet()
    )

    val bookmarks: StateFlow<List<BookmarkEntity>> = repository.allBookmarks.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val audioState: StateFlow<AudioUiState> = audioPlayer.state

    private val _readerState = MutableStateFlow(ReaderUiState())
    val readerState: StateFlow<ReaderUiState> = _readerState.asStateFlow()

    val allSurahs: List<SurahMeta> = repository.allSurahs
    val quickSurahs: List<SurahMeta> = repository.quickSurahs
    val dailyAyah: DailyAyah = repository.getDailyAyah()

    private var bookmarkObserverJob: Job? = null
    private var loadSurahJob: Job? = null

    init {
        AudioPlaybackCoordinator.registerQuranStopper { audioPlayer.stop() }
        viewModelScope.launch {
            val saved = preferences.settingsFlow.first()
            audioPlayer.applyDefaults(
                repeatTarget = saved.repeatCount,
                speed = saved.playbackSpeed,
                autoContinue = saved.autoContinue
            )
        }
    }

    fun openSurah(surahNumber: Int, initialAyah: Int? = null, forceRefresh: Boolean = false) {
        val meta = repository.getSurahMeta(surahNumber) ?: return
        val currentState = _readerState.value
        val alreadyLoadedSameSurah = !forceRefresh &&
            currentState.surahMeta?.number == surahNumber &&
            currentState.ayahs.isNotEmpty()

        if (alreadyLoadedSameSurah) {
            if (initialAyah != null) {
                _readerState.update { it.copy(targetAyahToScroll = initialAyah) }
            }
            return
        }

        bookmarkObserverJob?.cancel()
        bookmarkObserverJob = viewModelScope.launch {
            repository.observeBookmarkedAyahNumbers(surahNumber).collect { set ->
                _readerState.update { it.copy(bookmarkedAyahs = set) }
            }
        }

        loadSurahJob?.cancel()
        loadSurahJob = viewModelScope.launch {
            _readerState.update {
                it.copy(
                    isLoading = !forceRefresh || it.ayahs.isEmpty(),
                    isRefreshing = forceRefresh && it.ayahs.isNotEmpty(),
                    surahMeta = meta,
                    ayahs = if (it.surahMeta?.number == surahNumber) it.ayahs else emptyList(),
                    error = null,
                    targetAyahToScroll = initialAyah
                )
            }
            val result = repository.getSurahAyahs(surahNumber, forceRefresh = forceRefresh)
            result.fold(
                onSuccess = { ayahs ->
                    _readerState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            ayahs = ayahs,
                            error = null
                        )
                    }
                    saveLastRead(surahNumber, initialAyah ?: 1, meta.nameSimple)
                },
                onFailure = {
                    _readerState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            error = "تعذر تحميل السورة. تحقق من اتصال الإنترنت ثم أعد المحاولة."
                        )
                    }
                }
            )
        }
    }

    fun consumeTargetAyahScroll() {
        _readerState.update { it.copy(targetAyahToScroll = null) }
    }

    fun saveLastRead(surahNumber: Int, ayahNumber: Int, surahName: String) {
        viewModelScope.launch {
            preferences.setLastRead(surahNumber, ayahNumber, surahName)
        }
    }

    fun toggleBookmark(surahNumber: Int, ayahNumber: Int, surahName: String, ayahText: String) {
        viewModelScope.launch {
            repository.toggleBookmark(surahNumber, ayahNumber, surahName, ayahText)
        }
    }

    fun deleteBookmark(surahNumber: Int, ayahNumber: Int) {
        viewModelScope.launch {
            repository.deleteBookmark(surahNumber, ayahNumber)
        }
    }

    fun playAyah(surahNumber: Int, ayahNumber: Int, totalAyahs: Int, surahName: String) {
        AdhanPlaybackService.stop(getApplication())
        audioPlayer.playAyah(
            surahNumber = surahNumber,
            ayahNumber = ayahNumber,
            totalAyahs = totalAyahs,
            surahName = surahName,
            resetRepeat = true
        )
        saveLastRead(surahNumber, ayahNumber, surahName)
    }

    fun playRange(
        surahNumber: Int,
        fromAyah: Int,
        toAyah: Int,
        totalAyahs: Int,
        surahName: String,
        repeatRange: Boolean
    ) {
        AdhanPlaybackService.stop(getApplication())
        audioPlayer.playRange(
            surahNumber = surahNumber,
            fromAyah = fromAyah,
            toAyah = toAyah,
            totalAyahs = totalAyahs,
            surahName = surahName,
            repeatRange = repeatRange
        )
    }

    fun playSingleAyah(surahNumber: Int, ayahNumber: Int, totalAyahs: Int, surahName: String) {
        AdhanPlaybackService.stop(getApplication())
        audioPlayer.playSingleAyah(
            surahNumber = surahNumber,
            ayahNumber = ayahNumber,
            totalAyahs = totalAyahs,
            surahName = surahName
        )
    }

    fun setRepeatRange(enabled: Boolean) = audioPlayer.setRepeatRange(enabled)

    fun togglePlayPause() {
        if (!audioPlayer.state.value.isPlaying) {
            AdhanPlaybackService.stop(getApplication())
        }
        audioPlayer.togglePlayPause()
    }

    fun playNextAyah() {
        audioPlayer.playNextAyah()
        val s = audioPlayer.state.value
        if (s.isActive) saveLastRead(s.surahNumber, s.currentAyah, s.surahName)
    }

    fun playPreviousAyah() {
        audioPlayer.playPreviousAyah()
        val s = audioPlayer.state.value
        if (s.isActive) saveLastRead(s.surahNumber, s.currentAyah, s.surahName)
    }

    fun stopAudio() = audioPlayer.stop()

    fun setRepeatTarget(target: Int) {
        audioPlayer.setRepeatTarget(target)
        viewModelScope.launch { preferences.setRepeatCount(target) }
    }

    fun setPlaybackSpeed(speed: Float) {
        audioPlayer.setPlaybackSpeed(speed)
        viewModelScope.launch { preferences.setPlaybackSpeed(speed) }
    }

    fun setAutoContinue(enabled: Boolean) {
        audioPlayer.setAutoContinue(enabled)
        viewModelScope.launch { preferences.setAutoContinue(enabled) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferences.setThemeMode(mode) }
    }

    fun setQuranFontSize(sizeSp: Float) {
        viewModelScope.launch { preferences.setQuranFontSize(sizeSp) }
    }

    override fun onCleared() {
        super.onCleared()
        audioPlayer.release()
    }
}
