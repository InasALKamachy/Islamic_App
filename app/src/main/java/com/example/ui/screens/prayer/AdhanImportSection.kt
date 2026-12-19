package com.example.ui.screens.prayer

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.audio.AdhanAudioManager
import com.example.audio.AudioImportInspectResult
import com.example.data.model.ImportedAdhanSound
import com.example.data.model.PrayerKey
import com.example.data.preferences.SavedPrayerState
import com.example.notifications.AdhanPlaybackService
import com.example.notifications.AudioPlaybackCoordinator
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdhanImportSection(
    savedState: SavedPrayerState,
    onAddImportedSound: (ImportedAdhanSound) -> Unit,
    onDeleteImportedSound: (ImportedAdhanSound) -> Unit,
    onApplySoundToAllPrayers: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showDevicePicker by remember { mutableStateOf(false) }
    var showRecordDialog by remember { mutableStateOf(false) }
    var isImporting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showSettingsHint by remember { mutableStateOf(false) }
    var pendingLargeImport by remember { mutableStateOf<AudioImportInspectResult?>(null) }
    var pendingDeleteSound by remember { mutableStateOf<ImportedAdhanSound?>(null) }

    var previewSoundId by remember { mutableStateOf<String?>(null) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    fun stopPreview() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        previewSoundId = null
    }

    fun toggleSoundPreview(sound: ImportedAdhanSound) {
        errorMessage = null
        if (previewSoundId == sound.id) {
            stopPreview()
            return
        }
        stopPreview()
        val file = AdhanAudioManager.getSoundFile(context, sound.fileName)
        if (file == null) {
            errorMessage = "ملف الأذان غير موجود. يمكنك حذفه وإعادة استيراده."
            return
        }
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
                    previewSoundId = sound.id
                    it.start()
                }
                setOnCompletionListener { stopPreview() }
                setOnErrorListener { _, _, _ ->
                    errorMessage = context.getString(R.string.adhan_error_unsupported)
                    stopPreview()
                    true
                }
                prepareAsync()
            }
            mediaPlayer = mp
        }.onFailure {
            errorMessage = context.getString(R.string.adhan_error_unsupported)
            stopPreview()
        }
    }

    DisposableEffect(Unit) {
        onDispose { stopPreview() }
    }

    fun performImport(info: AudioImportInspectResult) {
        isImporting = true
        errorMessage = null
        showSettingsHint = false
        scope.launch {
            val res = AdhanAudioManager.importUriToPrivateStorage(context, info)
            isImporting = false
            res.fold(
                onSuccess = { sound ->
                    onAddImportedSound(sound)
                    if (savedState.defaultAdhanSoundId == null) {
                        onApplySoundToAllPrayers(sound.id)
                    }
                },
                onFailure = { e ->
                    errorMessage = e.message ?: context.getString(R.string.adhan_error_unsupported)
                }
            )
        }
    }

    fun handleSelectedUri(uri: Uri) {
        errorMessage = null
        showSettingsHint = false
        isImporting = true
        scope.launch {
            val inspected = AdhanAudioManager.inspectUri(context, uri)
            isImporting = false
            inspected.fold(
                onSuccess = { info ->
                    if (info.needsLargeWarning) {
                        pendingLargeImport = info
                    } else {
                        performImport(info)
                    }
                },
                onFailure = { e ->
                    errorMessage = e.message ?: context.getString(R.string.adhan_error_unsupported)
                }
            )
        }
    }

    fun openAppSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        )
        runCatching { context.startActivity(intent) }
    }

    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            errorMessage = null
            showSettingsHint = false
            showDevicePicker = true
        } else {
            errorMessage = context.getString(R.string.adhan_perm_audio_denied)
            showSettingsHint = true
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            errorMessage = null
            showSettingsHint = false
            showRecordDialog = true
        } else {
            errorMessage = context.getString(R.string.adhan_perm_mic_denied)
            showSettingsHint = true
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            handleSelectedUri(uri)
        }
    }

    fun requestAudioLibrary() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            audioPermission
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            showDevicePicker = true
        } else {
            audioPermissionLauncher.launch(audioPermission)
        }
    }

    fun requestRecordAdhan() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            showRecordDialog = true
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("adhan_import_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.LibraryMusic,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.adhan_import_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "يدعم mp3, m4a, aac, wav, ogg, amr, 3gp",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (isImporting) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            // Primary import & record buttons
            Button(
                onClick = { requestAudioLibrary() },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("adhan_pick_recordings_button")
            ) {
                Icon(Icons.Rounded.AudioFile, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.adhan_pick_recordings))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { openDocumentLauncher.launch(arrayOf("audio/*")) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("adhan_pick_other_file_button")
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.adhan_pick_other_file), maxLines = 1)
                }
                OutlinedButton(
                    onClick = { requestRecordAdhan() },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("adhan_record_new_button")
                ) {
                    Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.adhan_record_new), maxLines = 1)
                }
            }

            if (errorMessage != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        if (showSettingsHint) {
                            OutlinedButton(
                                onClick = { openAppSettings() },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("adhan_open_app_settings_button")
                            ) {
                                Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.p2_open_settings))
                            }
                        }
                    }
                }
            }

            // Imported sounds list
            if (savedState.importedSounds.isNotEmpty()) {
                Text(
                    text = "الأصوات المحفوظة داخل التطبيق",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                val eligiblePrayers = remember { PrayerKey.entries.filter { it.isReminderEligible } }
                savedState.importedSounds.forEach { sound ->
                    val isPlaying = previewSoundId == sound.id
                    val isDefaultForAll = savedState.defaultAdhanSoundId == sound.id
                    val assignedPrayers = eligiblePrayers.filter { key ->
                        savedState.reminders[key]?.customSoundId == sound.id
                    }
                    val badgeText = when {
                        isDefaultForAll -> "الافتراضي لكل الصلوات"
                        assignedPrayers.isNotEmpty() -> assignedPrayers.joinToString("، ") { it.arabicName }
                        else -> "غير معيّن بعد"
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isDefaultForAll) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (isDefaultForAll) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("imported_adhan_item_${sound.id}")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (isDefaultForAll) Icons.Rounded.CheckCircle else Icons.Rounded.AudioFile,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = sound.displayName,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${AdhanAudioManager.formatDuration(sound.durationMs)} • ${AdhanAudioManager.formatSizeMb(sound.sizeBytes)} • $badgeText",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { toggleSoundPreview(sound) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("adhan_preview_${sound.id}")
                                ) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(if (isPlaying) "إيقاف" else stringResource(R.string.adhan_preview))
                                }

                                if (!isDefaultForAll) {
                                    OutlinedButton(
                                        onClick = { onApplySoundToAllPrayers(sound.id) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("adhan_assign_all_${sound.id}")
                                    ) {
                                        Text(stringResource(R.string.adhan_assign_all))
                                    }
                                }

                                TextButton(
                                    onClick = { pendingDeleteSound = sound },
                                    colors = ButtonDefaults.textButtonColors(
                                        contentColor = MaterialTheme.colorScheme.error
                                    ),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("adhan_delete_${sound.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(stringResource(R.string.adhan_delete))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDevicePicker) {
        DeviceAudioPickerDialog(
            onDismiss = { showDevicePicker = false },
            onSelectUri = { uri ->
                showDevicePicker = false
                handleSelectedUri(uri)
            },
            onPickOtherFile = {
                showDevicePicker = false
                openDocumentLauncher.launch(arrayOf("audio/*"))
            }
        )
    }

    if (showRecordDialog) {
        RecordAdhanDialog(
            onDismiss = { showRecordDialog = false },
            onSoundSaved = { saved ->
                showRecordDialog = false
                onAddImportedSound(saved)
                if (savedState.defaultAdhanSoundId == null) {
                    onApplySoundToAllPrayers(saved.id)
                }
            }
        )
    }

    val largeInfo = pendingLargeImport
    if (largeInfo != null) {
        AlertDialog(
            onDismissRequest = { pendingLargeImport = null },
            title = { Text("تنبيه: حجم أو مدة الملف كبيرة") },
            text = {
                Text(
                    "الملف «${largeInfo.displayName}» مدته ${AdhanAudioManager.formatDuration(largeInfo.durationMs)} وحجمه ${AdhanAudioManager.formatSizeMb(largeInfo.sizeBytes)} (أكبر من الموصى به للأذان: 6 دقائق أو 20 ميجابايت). هل تريد استيراده على أي حال؟"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingLargeImport = null
                        performImport(largeInfo)
                    }
                ) {
                    Text("استيراد على أي حال")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingLargeImport = null }) {
                    Text("إلغاء")
                }
            }
        )
    }

    val toDelete = pendingDeleteSound
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteSound = null },
            title = { Text("حذف صوت الأذان") },
            text = { Text("هل تريد حذف «${toDelete.displayName}» من ذاكرة التطبيق؟") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        if (previewSoundId == toDelete.id) stopPreview()
                        pendingDeleteSound = null
                        onDeleteImportedSound(toDelete)
                    }
                ) {
                    Text(stringResource(R.string.adhan_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteSound = null }) {
                    Text("إلغاء")
                }
            }
        )
    }
}
