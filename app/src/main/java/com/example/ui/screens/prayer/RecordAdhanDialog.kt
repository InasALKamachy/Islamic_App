package com.example.ui.screens.prayer

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.AdhanAudioManager
import com.example.data.model.ImportedAdhanSound
import com.example.notifications.AdhanPlaybackService
import com.example.notifications.AudioPlaybackCoordinator
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

private enum class AdhanRecordPhase {
    IDLE, RECORDING, REVIEW
}

@Composable
fun RecordAdhanDialog(
    onDismiss: () -> Unit,
    onSoundSaved: (ImportedAdhanSound) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var phase by remember { mutableStateOf(AdhanRecordPhase.IDLE) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var tempFile by remember { mutableStateOf<File?>(null) }
    var elapsedMs by remember { mutableLongStateOf(0L) }
    var level by remember { mutableFloatStateOf(0f) }
    var isPreviewPlaying by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var recordName by remember { mutableStateOf("تسجيل أذان مخصّص") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var savedSuccessfully by remember { mutableStateOf(false) }

    fun stopPreview() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        isPreviewPlaying = false
    }

    fun releaseRecorder(discard: Boolean) {
        val active = recorder
        recorder = null
        if (active != null) {
            runCatching { active.stop() }
            runCatching { active.reset() }
            runCatching { active.release() }
        }
        if (discard) {
            tempFile?.delete()
            tempFile = null
        }
    }

    fun startRecording() {
        errorMsg = null
        stopPreview()
        releaseRecorder(discard = true)
        AdhanPlaybackService.stop(context)
        AudioPlaybackCoordinator.requestStopQuranAudio()

        val target = AdhanAudioManager.createTempRecordingFile(context)
        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        try {
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioEncodingBitRate(96_000)
            mr.setAudioSamplingRate(44_100)
            mr.setOutputFile(target.absolutePath)
            mr.prepare()
            mr.start()
            tempFile = target
            recorder = mr
            elapsedMs = 0L
            level = 0f
            phase = AdhanRecordPhase.RECORDING
        } catch (_: Exception) {
            runCatching { mr.release() }
            target.delete()
            recorder = null
            tempFile = null
            errorMsg = context.getString(R.string.adhan_error_record_failed)
            phase = AdhanRecordPhase.IDLE
        }
    }

    fun stopRecording() {
        val active = recorder ?: return
        recorder = null
        val stoppedOk = runCatching { active.stop() }.isSuccess
        runCatching { active.reset() }
        runCatching { active.release() }
        level = 0f
        val file = tempFile
        if (!stoppedOk || file == null || !file.exists() || file.length() == 0L) {
            file?.delete()
            tempFile = null
            errorMsg = context.getString(R.string.adhan_error_record_failed)
            phase = AdhanRecordPhase.IDLE
        } else {
            val dur = AdhanAudioManager.extractDurationFromFile(file)
            if (dur > 0L) elapsedMs = dur
            phase = AdhanRecordPhase.REVIEW
        }
    }

    fun togglePreview() {
        val file = tempFile ?: return
        if (isPreviewPlaying) {
            stopPreview()
            return
        }
        errorMsg = null
        AdhanPlaybackService.stop(context)
        AudioPlaybackCoordinator.requestStopQuranAudio()
        runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(file.absolutePath)
                setOnPreparedListener {
                    isPreviewPlaying = true
                    it.start()
                }
                setOnCompletionListener { stopPreview() }
                setOnErrorListener { _, _, _ ->
                    errorMsg = context.getString(R.string.adhan_error_unsupported)
                    stopPreview()
                    true
                }
                prepareAsync()
            }
            mediaPlayer = mp
        }.onFailure {
            errorMsg = context.getString(R.string.adhan_error_unsupported)
            stopPreview()
        }
    }

    // Live timer + amplitude polling while recording
    LaunchedEffect(phase) {
        if (phase == AdhanRecordPhase.RECORDING) {
            val startAt = System.currentTimeMillis()
            while (phase == AdhanRecordPhase.RECORDING) {
                elapsedMs = System.currentTimeMillis() - startAt
                val amp = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
                level = (amp / 22000f).coerceIn(0.05f, 1f)
                delay(80L)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            stopPreview()
            releaseRecorder(discard = !savedSuccessfully)
        }
    }

    AlertDialog(
        onDismissRequest = {
            if (!isSaving) {
                stopPreview()
                releaseRecorder(discard = true)
                onDismiss()
            }
        },
        title = {
            Text(
                text = stringResource(R.string.adhan_record_new),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (phase == AdhanRecordPhase.RECORDING) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    modifier = Modifier.size(72.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (phase == AdhanRecordPhase.RECORDING) {
                                Icons.Rounded.Mic
                            } else {
                                Icons.Rounded.Mic
                            },
                            contentDescription = null,
                            tint = if (phase == AdhanRecordPhase.RECORDING) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

                Text(
                    text = AdhanAudioManager.formatDuration(elapsedMs),
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (phase == AdhanRecordPhase.RECORDING) {
                    LinearProgressIndicator(
                        progress = { level },
                        color = MaterialTheme.colorScheme.error,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(99.dp))
                    )
                    Text(
                        text = "جارٍ التسجيل بصيغة m4a/AAC…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (phase == AdhanRecordPhase.IDLE) {
                    Text(
                        text = "اضغط على «بدء التسجيل» لتسجيل صوت الأذان مباشرة وحفظه داخل التطبيق.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                if (phase == AdhanRecordPhase.REVIEW) {
                    OutlinedTextField(
                        value = recordName,
                        onValueChange = { recordName = it },
                        label = { Text("اسم التسجيل") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("record_adhan_name_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { togglePreview() },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("record_adhan_preview_button")
                        ) {
                            Icon(
                                imageVector = if (isPreviewPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isPreviewPlaying) "إيقاف" else stringResource(R.string.adhan_preview))
                        }

                        OutlinedButton(
                            onClick = {
                                stopPreview()
                                tempFile?.delete()
                                tempFile = null
                                elapsedMs = 0L
                                errorMsg = null
                                phase = AdhanRecordPhase.IDLE
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("record_adhan_rerecord_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.adhan_rerecord), maxLines = 1)
                        }
                    }
                }

                if (errorMsg != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMsg.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // Action buttons inside dialog body for clarity & large touch targets
                when (phase) {
                    AdhanRecordPhase.IDLE -> {
                        Button(
                            onClick = { startRecording() },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("record_adhan_start_button")
                        ) {
                            Icon(Icons.Rounded.Mic, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("بدء التسجيل")
                        }
                    }

                    AdhanRecordPhase.RECORDING -> {
                        Button(
                            onClick = { stopRecording() },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("record_adhan_stop_button")
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("إيقاف التسجيل")
                        }
                    }

                    AdhanRecordPhase.REVIEW -> {
                        Button(
                            enabled = !isSaving,
                            onClick = {
                                val file = tempFile ?: return@Button
                                stopPreview()
                                isSaving = true
                                errorMsg = null
                                scope.launch {
                                    val result = AdhanAudioManager.saveRecordedFile(
                                        context = context,
                                        tempFile = file,
                                        displayName = recordName
                                    )
                                    isSaving = false
                                    result.fold(
                                        onSuccess = { saved ->
                                            savedSuccessfully = true
                                            tempFile = null
                                            onSoundSaved(saved)
                                        },
                                        onFailure = { e ->
                                            errorMsg = e.message ?: context.getString(R.string.adhan_error_record_failed)
                                        }
                                    )
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("record_adhan_use_button")
                        ) {
                            if (isSaving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(Icons.Rounded.Check, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.adhan_use_as_adhan))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                enabled = !isSaving,
                onClick = {
                    stopPreview()
                    releaseRecorder(discard = true)
                    onDismiss()
                }
            ) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}
