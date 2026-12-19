package com.example.ui.screens.memorization

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.audio.AudioUiState
import com.example.data.model.SurahCatalog
import com.example.data.model.SurahMeta
import com.example.notifications.AdhanPlaybackService
import com.example.notifications.AudioPlaybackCoordinator
import com.example.ui.components.ArabicErrorState
import com.example.ui.components.ShimmerBox
import com.example.ui.theme.AmiriFontFamily
import kotlinx.coroutines.delay
import kotlin.math.min

private enum class ListenPhase {
    IDLE,
    LISTENING,
    PAUSED
}

@Composable
fun RecitationTab(
    state: RecitationUiState,
    audioState: AudioUiState,
    allSurahs: List<SurahMeta>,
    onSelectSurahRange: (Int, Int, Int?) -> Unit,
    onUpdateRange: (Int, Int) -> Unit,
    onRetryLoadAyahs: () -> Unit,
    onEvaluate: (String) -> Unit,
    onClearEvaluation: () -> Unit,
    onSaveResult: () -> Unit,
    onPlayRange: (Int, Int, Int, Int, String, Boolean) -> Unit,
    onPlaySingleAyah: (Int, Int, Int, String) -> Unit,
    onTogglePlayPause: () -> Unit,
    onPreviousAyah: () -> Unit,
    onNextAyah: () -> Unit,
    onStopAudio: () -> Unit,
    onRepeatRangeChange: (Boolean) -> Unit,
    onSpeedChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val latestState by rememberUpdatedState(state)
    val latestAudioState by rememberUpdatedState(audioState)

    var showSurahPicker by remember { mutableStateOf(false) }
    var hideAyahText by remember { mutableStateOf(true) }

    var listenPhase by remember { mutableStateOf(ListenPhase.IDLE) }
    var accumulatedTranscript by remember { mutableStateOf("") }
    var livePartial by remember { mutableStateOf("") }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var speechError by remember { mutableStateOf<String?>(null) }

    val shouldContinueRef = remember { booleanArrayOf(false) }
    val recognizerRef = remember { arrayOfNulls<SpeechRecognizer>(1) }
    val latestAccumulatedRef = remember { arrayOf("") }
    val latestPartialRef = remember { arrayOf("") }

    // Keep timer ticking and publish recording status to prevent overlapping adhan playback
    LaunchedEffect(listenPhase) {
        val recording = listenPhase == ListenPhase.LISTENING
        AudioPlaybackCoordinator.setMemorizationRecording(recording)
        if (recording) {
            AdhanPlaybackService.stop(context)
        }
        while (listenPhase == ListenPhase.LISTENING) {
            delay(1000L)
            elapsedSeconds++
        }
    }

    val recognizerAvailable = remember(context) {
        SpeechRecognizer.isRecognitionAvailable(context)
    }

    fun appendUniqueSegment(base: String, segment: String): String {
        val cleanBase = base.trim()
        val cleanSeg = segment.trim()
        if (cleanSeg.isEmpty()) return cleanBase
        if (cleanBase.isEmpty()) return cleanSeg
        if (cleanBase.endsWith(cleanSeg)) return cleanBase
        return "$cleanBase $cleanSeg"
    }

    fun commitPartialIfAny() {
        val p = latestPartialRef[0].trim()
        if (p.isNotEmpty()) {
            val merged = appendUniqueSegment(latestAccumulatedRef[0], p)
            latestAccumulatedRef[0] = merged
            accumulatedTranscript = merged
            latestPartialRef[0] = ""
            livePartial = ""
        }
    }

    fun buildRecognizerIntent(): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-SA")
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ar-SA")
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        // Longer silence tolerances so short pauses between ayahs don't cut off quickly
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 2500L)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 3000L)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 4000L)
    }

    fun restartListeningDelayed(delayMs: Long = 220L) {
        mainHandler.postDelayed({
            if (shouldContinueRef[0]) {
                runCatching {
                    recognizerRef[0]?.startListening(buildRecognizerIntent())
                }
            }
        }, delayMs)
    }

    fun ensureRecognizer(): SpeechRecognizer? {
        if (!recognizerAvailable) return null
        if (recognizerRef[0] == null) {
            val sr = SpeechRecognizer.createSpeechRecognizer(context)
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    speechError = null
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    // Keep accumulating across silent pauses until user explicitly presses Stop/Pause
                }

                override fun onError(error: Int) {
                    // Always preserve whatever partial speech arrived before any error/restart
                    commitPartialIfAny()
                    when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
                        SpeechRecognizer.ERROR_CLIENT -> {
                            if (shouldContinueRef[0]) {
                                restartListeningDelayed(280L)
                            }
                        }
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                            if (shouldContinueRef[0]) {
                                restartListeningDelayed(480L)
                            }
                        }
                        SpeechRecognizer.ERROR_NETWORK,
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> {
                            shouldContinueRef[0] = false
                            listenPhase = ListenPhase.PAUSED
                            speechError = context.getString(R.string.p3_error_network)
                        }
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                            shouldContinueRef[0] = false
                            listenPhase = ListenPhase.IDLE
                            speechError = context.getString(R.string.p3_error_mic_denied)
                        }
                        else -> {
                            if (shouldContinueRef[0]) {
                                restartListeningDelayed(350L)
                            }
                        }
                    }
                }

                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull()?.trim().orEmpty()
                    if (text.isNotEmpty()) {
                        // Replace any overlapping trailing partial with authoritative final text
                        val merged = appendUniqueSegment(latestAccumulatedRef[0], text)
                        latestAccumulatedRef[0] = merged
                        accumulatedTranscript = merged
                        latestPartialRef[0] = ""
                        livePartial = ""
                    } else {
                        commitPartialIfAny()
                    }
                    if (shouldContinueRef[0]) {
                        restartListeningDelayed(180L)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull()?.trim().orEmpty()
                    if (text.isNotEmpty()) {
                        latestPartialRef[0] = text
                        livePartial = text
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            recognizerRef[0] = sr
        }
        return recognizerRef[0]
    }

    fun startListeningInternal() {
        if (!recognizerAvailable) {
            speechError = context.getString(R.string.p3_error_unavailable)
            return
        }
        // Interlock: never record and play audio at the same time
        onStopAudio()

        speechError = null
        onClearEvaluation()
        shouldContinueRef[0] = true
        listenPhase = ListenPhase.LISTENING
        val sr = ensureRecognizer()
        runCatching { sr?.startListening(buildRecognizerIntent()) }.onFailure {
            shouldContinueRef[0] = false
            listenPhase = ListenPhase.IDLE
            speechError = context.getString(R.string.p3_error_unavailable)
        }
    }

    fun pauseListening() {
        shouldContinueRef[0] = false
        listenPhase = ListenPhase.PAUSED
        commitPartialIfAny()
        runCatching { recognizerRef[0]?.stopListening() }
    }

    fun stopAndEvaluate() {
        shouldContinueRef[0] = false
        listenPhase = ListenPhase.IDLE
        commitPartialIfAny()
        runCatching { recognizerRef[0]?.stopListening() }
        val finalTranscript = latestAccumulatedRef[0].trim()
        if (finalTranscript.isBlank()) {
            speechError = context.getString(R.string.p3_error_no_speech)
        } else {
            speechError = null
            onEvaluate(finalTranscript)
        }
    }

    fun resetRecitation() {
        shouldContinueRef[0] = false
        listenPhase = ListenPhase.IDLE
        latestAccumulatedRef[0] = ""
        latestPartialRef[0] = ""
        accumulatedTranscript = ""
        livePartial = ""
        elapsedSeconds = 0
        speechError = null
        onClearEvaluation()
        runCatching { recognizerRef[0]?.cancel() }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startListeningInternal()
        else speechError = context.getString(R.string.p3_error_mic_denied)
    }

    fun requestStartWithPermission() {
        onStopAudio()
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) startListeningInternal()
        else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    DisposableEffect(Unit) {
        onDispose {
            AudioPlaybackCoordinator.setMemorizationRecording(false)
            shouldContinueRef[0] = false
            mainHandler.removeCallbacksAndMessages(null)
            runCatching {
                recognizerRef[0]?.destroy()
                recognizerRef[0] = null
            }
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "micPulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    val surah = state.selectedSurah
    val maxAyah = surah?.ayahCount ?: 1
    val rangeAyahs = state.rangeAyahs
    val isRecording = listenPhase == ListenPhase.LISTENING
    val fullLiveText = appendUniqueSegment(accumulatedTranscript, livePartial)
    val isPlayingThisRange = audioState.isActive &&
        audioState.surahNumber == state.selectedSurahNumber &&
        audioState.rangeStart == state.fromAyah &&
        audioState.rangeEnd == state.toAyah

    val timerText = "%02d:%02d".format(elapsedSeconds / 60, elapsedSeconds % 60)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Honest Disclaimer Banner
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.p3_recite_honest_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }

        // Surah & Ayah Range Selector Card (FROM .. TO)
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        onClick = { showSurahPicker = true },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "سورة ${surah?.nameSimple ?: ""}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${SurahCatalog.toArabicDigits(state.toAyah - state.fromAyah + 1)} آيات مختارة • تغيير السورة",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        RangeStepper(
                            label = stringResource(R.string.p3_start_ayah),
                            value = state.fromAyah,
                            minValue = 1,
                            maxValue = state.toAyah,
                            onValueChange = { newFrom ->
                                resetRecitation()
                                onUpdateRange(newFrom, state.toAyah)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        RangeStepper(
                            label = stringResource(R.string.p3_end_ayah),
                            value = state.toAyah,
                            minValue = state.fromAyah,
                            maxValue = maxAyah,
                            onValueChange = { newTo ->
                                resetRecitation()
                                onUpdateRange(state.fromAyah, newTo)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Range Audio Player Card (Abdul Basit Murattal, exact FROM..TO playlist)
        item {
            val speedOptions = listOf(0.75f, 1.0f, 1.25f, 1.5f)
            val rangeCount = (state.toAyah - state.fromAyah + 1).coerceAtLeast(1)
            val displayedPlaylistCount = if (isPlayingThisRange && audioState.playlistCount > 0) {
                audioState.playlistCount
            } else {
                rangeCount
            }
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isPlayingThisRange && audioState.playlistCount > 0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "الآية ${SurahCatalog.toArabicDigits(audioState.rangePosition)} من ${SurahCatalog.toArabicDigits(audioState.playlistCount)}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = onPreviousAyah,
                                    enabled = !isRecording && audioState.rangePosition > 1
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SkipNext,
                                        contentDescription = "الآية السابقة"
                                    )
                                }
                                IconButton(
                                    onClick = onNextAyah,
                                    enabled = !isRecording && audioState.rangePosition < audioState.playlistCount
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SkipPrevious,
                                        contentDescription = "الآية التالية"
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                val s = latestState
                                val a = latestAudioState
                                val sMeta = s.selectedSurah
                                val total = sMeta?.ayahCount ?: s.toAyah
                                val currentlyLoadedSameRange = a.isActive &&
                                    a.surahNumber == s.selectedSurahNumber &&
                                    a.rangeStart == s.fromAyah &&
                                    a.rangeEnd == s.toAyah &&
                                    a.playlistCount == (s.toAyah - s.fromAyah + 1)
                                if (currentlyLoadedSameRange) {
                                    onTogglePlayPause()
                                } else {
                                    onPlayRange(
                                        s.selectedSurahNumber,
                                        s.fromAyah,
                                        s.toAyah,
                                        total,
                                        sMeta?.nameSimple ?: "",
                                        a.repeatRange
                                    )
                                }
                            },
                            enabled = !isRecording && rangeAyahs.isNotEmpty(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("range_listen_button")
                        ) {
                            Icon(
                                imageVector = if (isPlayingThisRange && audioState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.VolumeUp,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = when {
                                    isPlayingThisRange && audioState.isPlaying -> "إيقاف مؤقت (${SurahCatalog.toArabicDigits(audioState.currentAyah)})"
                                    else -> "استمع (${SurahCatalog.toArabicDigits(state.fromAyah)}–${SurahCatalog.toArabicDigits(state.toAyah)})"
                                },
                                maxLines = 1
                            )
                        }

                        FilterChip(
                            selected = audioState.repeatRange,
                            onClick = { onRepeatRangeChange(!latestAudioState.repeatRange) },
                            enabled = !isRecording,
                            label = { Text(stringResource(R.string.p3_repeat_range), maxLines = 1) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Repeat, null, Modifier.size(16.dp))
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "السرعة:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        speedOptions.forEach { sp ->
                            val selected = audioState.playbackSpeed == sp
                            Surface(
                                onClick = { onSpeedChange(sp) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${sp}x",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                        ),
                                        color = if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    if (audioState.error != null) {
                        Text(
                            text = audioState.error,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    // Debug line showing active inclusive range and playlist item count
                    Text(
                        text = "النطاق: ${state.fromAyah} إلى ${state.toAyah}، عدد الآيات في القائمة: $displayedPlaylistCount",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                        modifier = Modifier.testTag("range_debug_line")
                    )
                }
            }
        }

        // Target Ayahs Range Display (Hide / Reveal + Tap single ayah to listen + Highlight playing)
        item {
            when {
                state.isLoadingAyahs -> {
                    ShimmerBox(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp),
                        cornerRadius = 18.dp
                    )
                }
                state.loadError != null -> {
                    ArabicErrorState(
                        message = state.loadError,
                        onRetry = onRetryLoadAyahs
                    )
                }
                rangeAyahs.isNotEmpty() -> {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = { hideAyahText = !hideAyahText }) {
                                    Icon(
                                        imageVector = if (hideAyahText) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        stringResource(
                                            if (hideAyahText) R.string.p3_show_text else R.string.p3_hide_text
                                        )
                                    )
                                }
                                Text(
                                    text = "اضغط على أي آية للاستماع لها منفردة",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (!hideAyahText || state.evaluation != null) {
                                rangeAyahs.forEach { ayah ->
                                    val isCurrentPlaying = audioState.isActive &&
                                        audioState.surahNumber == state.selectedSurahNumber &&
                                        audioState.currentAyah == ayah.numberInSurah
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (isCurrentPlaying) {
                                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                        },
                                        border = if (isCurrentPlaying) {
                                            BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary)
                                        } else null,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = !isRecording) {
                                                onPlaySingleAyah(
                                                    state.selectedSurahNumber,
                                                    ayah.numberInSurah,
                                                    maxAyah,
                                                    surah?.nameSimple ?: ""
                                                )
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${ayah.text} ﴿${SurahCatalog.toArabicDigits(ayah.numberInSurah)}﴾",
                                                    style = MaterialTheme.typography.bodyLarge.copy(
                                                        fontFamily = AmiriFontFamily,
                                                        fontSize = 22.sp,
                                                        lineHeight = 38.sp
                                                    ),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    textAlign = TextAlign.Start
                                                )
                                            }
                                            Icon(
                                                imageVector = if (isCurrentPlaying && audioState.isPlaying) {
                                                    Icons.Rounded.GraphicEq
                                                } else {
                                                    Icons.Rounded.VolumeUp
                                                },
                                                contentDescription = stringResource(R.string.p3_listen_single_ayah),
                                                tint = if (isCurrentPlaying) MaterialTheme.colorScheme.secondary
                                                else MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                }
                            } else {
                                Text(
                                    text = "النص مخفي للتسميع من حفظك — اضغط «ابدأ» واتلُ الآيات من ${SurahCatalog.toArabicDigits(state.fromAyah)} إلى ${SurahCatalog.toArabicDigits(state.toAyah)} بصوت واضح.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Speech Controls Card with Red Pulsing Mic, Timer & Persistent Live Transcript
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(
                    if (isRecording) 2.dp else 1.dp,
                    if (isRecording) Color(0xFFD32F2F) else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isRecording) {
                            Box(
                                modifier = Modifier
                                    .size(78.dp)
                                    .scale(pulseScale)
                                    .clip(CircleShape)
                                    .background(Color(0xFFD32F2F).copy(alpha = 0.22f))
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(CircleShape)
                                .background(
                                    when (listenPhase) {
                                        ListenPhase.LISTENING -> Color(0xFFD32F2F)
                                        ListenPhase.PAUSED -> MaterialTheme.colorScheme.secondary
                                        ListenPhase.IDLE -> MaterialTheme.colorScheme.primary
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Mic, null, tint = Color.White, modifier = Modifier.size(30.dp))
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = when (listenPhase) {
                                ListenPhase.LISTENING -> stringResource(R.string.p3_listening)
                                ListenPhase.PAUSED -> stringResource(R.string.p3_paused)
                                ListenPhase.IDLE -> "اضغط «ابدأ» لتسجيل تلاوتك"
                            },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (isRecording) Color(0xFFD32F2F) else MaterialTheme.colorScheme.onSurface
                        )
                        if (listenPhase != ListenPhase.IDLE || elapsedSeconds > 0) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isRecording) Color(0xFFD32F2F).copy(alpha = 0.12f)
                                else MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = timerText,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = if (isRecording) Color(0xFFD32F2F) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    if (!recognizerAvailable) {
                        Text(
                            text = stringResource(R.string.p3_error_unavailable),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center
                        )
                    } else if (speechError != null) {
                        Text(
                            text = speechError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center
                        )
                    }

                    // Always-visible Live Transcript Box while recording, paused, or after stop
                    if (listenPhase != ListenPhase.IDLE || fullLiveText.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            border = BorderStroke(
                                1.dp,
                                if (isRecording) Color(0xFFD32F2F).copy(alpha = 0.35f)
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("live_transcript_box")
                        ) {
                            Text(
                                text = fullLiveText.ifBlank { "سيظهر كلامك هنا مباشرة أثناء التلاوة…" },
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = AmiriFontFamily,
                                    fontSize = 22.sp,
                                    lineHeight = 38.sp
                                ),
                                color = if (fullLiveText.isBlank()) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!isRecording) {
                            Button(
                                onClick = { requestStartWithPermission() },
                                enabled = rangeAyahs.isNotEmpty() && recognizerAvailable,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("recite_start_button")
                            ) {
                                Icon(Icons.Rounded.PlayArrow, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    if (listenPhase == ListenPhase.PAUSED) "استئناف"
                                    else stringResource(R.string.p3_start),
                                    maxLines = 1
                                )
                            }
                        } else {
                            FilledTonalButton(
                                onClick = { pauseListening() },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("recite_pause_button")
                            ) {
                                Icon(Icons.Rounded.Pause, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.p3_pause), maxLines = 1)
                            }
                        }

                        Button(
                            onClick = { stopAndEvaluate() },
                            enabled = listenPhase != ListenPhase.IDLE || fullLiveText.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isRecording) Color(0xFFD32F2F)
                                else MaterialTheme.colorScheme.secondary
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("recite_stop_button")
                        ) {
                            Icon(Icons.Rounded.Stop, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.p3_stop), maxLines = 1)
                        }
                    }

                    OutlinedButton(
                        onClick = { resetRecitation() },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("recite_reset_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.p3_reset))
                    }
                }
            }
        }

        // Full Result Card after Stop
        val eval = state.evaluation
        if (eval != null && rangeAyahs.isNotEmpty()) {
            item {
                RecitationResultCard(
                    eval = eval,
                    isSaved = state.isResultSaved,
                    isListenEnabled = !isRecording,
                    onListenRange = {
                        val s = latestState
                        val a = latestAudioState
                        val sMeta = s.selectedSurah
                        val total = sMeta?.ayahCount ?: s.toAyah
                        onPlayRange(
                            s.selectedSurahNumber,
                            s.fromAyah,
                            s.toAyah,
                            total,
                            sMeta?.nameSimple ?: "",
                            a.repeatRange
                        )
                    },
                    onRetry = {
                        resetRecitation()
                        requestStartWithPermission()
                    },
                    onSaveResult = onSaveResult
                )
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    if (showSurahPicker) {
        SurahPickerDialog(
            allSurahs = allSurahs,
            onDismiss = { showSurahPicker = false },
            onSelect = { num ->
                showSurahPicker = false
                resetRecitation()
                val picked = SurahCatalog.getByNumber(num)
                val defaultEnd = min(picked?.ayahCount ?: 5, 5)
                onSelectSurahRange(num, 1, defaultEnd)
            }
        )
    }
}

@Composable
private fun RangeStepper(
    label: String,
    value: Int,
    minValue: Int,
    maxValue: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = { if (value > minValue) onValueChange(value - 1) },
                    enabled = value > minValue
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "إنقاص")
                }
                Text(
                    text = SurahCatalog.toArabicDigits(value),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                IconButton(
                    onClick = { if (value < maxValue) onValueChange(value + 1) },
                    enabled = value < maxValue
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "زيادة")
                }
            }
        }
    }
}
