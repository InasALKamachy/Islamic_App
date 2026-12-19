package com.example.ui.screens.prayer

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
import com.example.data.model.CalculationMethods
import com.example.data.model.ImportedAdhanSound
import com.example.data.model.PrayerAlertMode
import com.example.data.model.PrayerKey
import com.example.data.model.SurahCatalog
import com.example.data.preferences.SavedPrayerState
import com.example.notifications.PrayerAlarmScheduler
import com.example.ui.components.ArabicErrorState
import com.example.ui.components.ShimmerBox
import com.example.ui.theme.GoldBright

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PrayerTimesTab(
    savedState: SavedPrayerState,
    uiState: PrayerUiState,
    onUseGps: () -> Unit,
    onLocationDenied: () -> Unit,
    onSelectMethod: (Int) -> Unit,
    onRetryTimings: () -> Unit,
    onReminderChange: (PrayerKey, Boolean, Int, PrayerAlertMode?, String?, Boolean) -> Unit,
    onUseAdhanSoundChange: (Boolean) -> Unit,
    onAddImportedSound: (ImportedAdhanSound) -> Unit,
    onDeleteImportedSound: (ImportedAdhanSound) -> Unit,
    onApplySoundToAllPrayers: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showMethodSheet by remember { mutableStateOf(false) }
    var reminderDialogPrayer by remember { mutableStateOf<PrayerKey?>(null) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            onUseGps()
        } else {
            onLocationDenied()
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Live permission state checked on notify */ }

    val canScheduleExact = PrayerAlarmScheduler.canScheduleExact(context)

    fun triggerGpsWithPermission() {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (fine || coarse) {
            onUseGps()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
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

    fun requestNotifPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // Automatically request permission / fetch device location when tab opens
    LaunchedEffect(Unit) {
        triggerGpsWithPermission()
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Subtle progress bar when refreshing location/times in the background
        if (uiState.isLocatingGps || (uiState.isLoadingTimings && savedState.cachedTimings.isNotEmpty())) {
            item {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(99.dp)),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Location header & calculation method row (NO city search button/dialog)
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (savedState.hasLocation) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = savedState.locationLabel,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (savedState.cachedHijriReadable.isNotBlank()) {
                                    Text(
                                        text = savedState.cachedHijriReadable,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    Surface(
                        onClick = { showMethodSheet = true },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("prayer_method_row")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "${stringResource(R.string.p2_calc_method)}: ${CalculationMethods.nameFor(savedState.calculationMethodId)}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Location denied / unavailable state with ONLY two buttons: إعادة المحاولة & فتح إعدادات الموقع
        val locError = uiState.locationUnavailableError
        if (locError != null && !uiState.isLocatingGps) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("location_error_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = locError,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            textAlign = TextAlign.Center
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { triggerGpsWithPermission() },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("location_retry_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.action_retry),
                                    maxLines = 1
                                )
                            }
                            OutlinedButton(
                                onClick = { openAppSettings() },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("location_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.p2_open_location_settings),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // Next Prayer Countdown Hero
        val next = uiState.nextPrayer
        if (next != null) {
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(Color(0xFF0F5132), Color(0xFF08331F))
                                )
                            )
                            .padding(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = stringResource(R.string.p2_next_prayer),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = GoldBright
                                )
                                Text(
                                    text = next.key.arabicName,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color(0xFFFAF7F0)
                                )
                                Text(
                                    text = next.time24,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color(0xFFFAF7F0).copy(alpha = 0.85f)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color.White.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, GoldBright.copy(alpha = 0.4f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = stringResource(R.string.p2_remaining),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = GoldBright
                                    )
                                    Text(
                                        text = "%02d:%02d:%02d".format(
                                            next.remainingHours,
                                            next.remainingMinutes,
                                            next.remainingSeconds
                                        ),
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 22.sp
                                        ),
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Loading Skeleton when no cached timings yet
        if ((uiState.isLoadingTimings || uiState.isLocatingGps) && savedState.cachedTimings.isEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    repeat(6) {
                        ShimmerBox(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(68.dp),
                            cornerRadius = 16.dp
                        )
                    }
                }
            }
        } else if (uiState.timingsError != null && savedState.cachedTimings.isEmpty()) {
            item {
                ArabicErrorState(
                    message = uiState.timingsError,
                    onRetry = onRetryTimings
                )
            }
        }

        // Exact alarm permission guidance on Android 12+
        if (savedState.cachedTimings.isNotEmpty() && !canScheduleExact && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Alarm,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = stringResource(R.string.p2_exact_alarm_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                val intent = Intent(
                                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                    Uri.parse("package:${context.packageName}")
                                )
                                runCatching { context.startActivity(intent) }
                            }
                        ) {
                            Text(text = stringResource(R.string.p2_open_settings))
                        }
                    }
                }
            }
        }

        // Prayer Time Rows
        if (savedState.cachedTimings.isNotEmpty()) {
            items(PrayerKey.entries) { key ->
                val time24 = savedState.cachedTimings[key] ?: return@items
                val isNext = next?.key == key
                val remCfg = savedState.reminders[key]
                val remEnabled = remCfg?.enabled == true
                val minutesBefore = remCfg?.minutesBefore ?: 0

                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isNext) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                    ),
                    border = BorderStroke(
                        if (isNext) 1.5.dp else 1.dp,
                        if (isNext) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = key.isReminderEligible) {
                                reminderDialogPrayer = key
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = key.arabicName,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (isNext) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                            if (key.isReminderEligible && remEnabled) {
                                val modeLabel = (remCfg?.alertMode ?: PrayerAlertMode.SHORT_ALERT).arabicLabel
                                val subtitle = if (minutesBefore > 0) {
                                    "$modeLabel • قبل بـ ${SurahCatalog.toArabicDigits(minutesBefore)} د"
                                } else {
                                    modeLabel
                                }
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = time24,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (key.isReminderEligible) {
                                Surface(
                                    onClick = {
                                        requestNotifPermissionIfNeeded()
                                        onReminderChange(key, !remEnabled, minutesBefore, null, null, false)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (remEnabled) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("reminder_toggle_${key.id}")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (remEnabled) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                                            contentDescription = if (remEnabled) "إيقاف التنبيه" else "تفعيل التنبيه",
                                            tint = if (remEnabled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Adhan-style sound toggle
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onUseAdhanSoundChange(!savedState.useAdhanSound) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.p2_adhan_sound),
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = savedState.useAdhanSound,
                            onCheckedChange = onUseAdhanSoundChange,
                            modifier = Modifier.testTag("adhan_sound_switch")
                        )
                    }
                }
            }
        }

        item {
            AdhanImportSection(
                savedState = savedState,
                onAddImportedSound = onAddImportedSound,
                onDeleteImportedSound = onDeleteImportedSound,
                onApplySoundToAllPrayers = onApplySoundToAllPrayers
            )
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    // Calculation Method Sheet
    if (showMethodSheet) {
        ModalBottomSheet(onDismissRequest = { showMethodSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = stringResource(R.string.p2_calc_method),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                CalculationMethods.all.forEach { method ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onSelectMethod(method.id)
                                showMethodSheet = false
                            }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = savedState.calculationMethodId == method.id,
                            onClick = {
                                onSelectMethod(method.id)
                                showMethodSheet = false
                            }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = method.arabicName,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            }
        }
    }

    // Per-Prayer Reminder Alert Mode, Sound & Minutes-Before Dialog
    val activeRemPrayer = reminderDialogPrayer
    if (activeRemPrayer != null) {
        val currentCfg = savedState.reminders[activeRemPrayer]
        val isOn = currentCfg?.enabled == true
        val minBefore = currentCfg?.minutesBefore ?: 0
        val currentMode = currentCfg?.alertMode ?: PrayerAlertMode.SHORT_ALERT
        val currentSoundId = currentCfg?.customSoundId

        AlertDialog(
            onDismissRequest = { reminderDialogPrayer = null },
            title = { Text("تنبيه صلاة ${activeRemPrayer.arabicName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("تفعيل التنبيه")
                        Switch(
                            checked = isOn,
                            onCheckedChange = { checked ->
                                requestNotifPermissionIfNeeded()
                                onReminderChange(activeRemPrayer, checked, minBefore, currentMode, currentSoundId, false)
                            }
                        )
                    }
                    Text(
                        text = "نوع التنبيه:",
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PrayerAlertMode.entries.forEach { mode ->
                            FilterChip(
                                selected = currentMode == mode,
                                onClick = {
                                    requestNotifPermissionIfNeeded()
                                    onReminderChange(activeRemPrayer, true, minBefore, mode, currentSoundId, false)
                                },
                                label = { Text(mode.arabicLabel) },
                                modifier = Modifier.testTag("alert_mode_${activeRemPrayer.id}_${mode.id}")
                            )
                        }
                    }
                    if (currentMode == PrayerAlertMode.FULL_ADHAN && savedState.importedSounds.isNotEmpty()) {
                        Text(
                            text = "صوت الأذان لهذه الصلاة:",
                            style = MaterialTheme.typography.labelLarge
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = currentSoundId == null,
                                onClick = {
                                    onReminderChange(activeRemPrayer, true, minBefore, currentMode, null, true)
                                },
                                label = { Text("الافتراضي") }
                            )
                            savedState.importedSounds.forEach { sound ->
                                FilterChip(
                                    selected = currentSoundId == sound.id,
                                    onClick = {
                                        onReminderChange(activeRemPrayer, true, minBefore, currentMode, sound.id, true)
                                    },
                                    label = { Text(sound.displayName, maxLines = 1) }
                                )
                            }
                        }
                    }
                    Text(
                        text = "التنبيه قبل الأذان بـ:",
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(0, 5, 10, 15, 20, 30).forEach { mins ->
                            FilterChip(
                                selected = minBefore == mins,
                                onClick = {
                                    requestNotifPermissionIfNeeded()
                                    onReminderChange(activeRemPrayer, true, mins, currentMode, currentSoundId, false)
                                },
                                label = {
                                    Text(
                                        if (mins == 0) "وقت الأذان"
                                        else "${SurahCatalog.toArabicDigits(mins)} د"
                                    )
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { reminderDialogPrayer = null }) {
                    Text("تم")
                }
            }
        )
    }
}
