package com.example.ui.screens.memorization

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.MemorizationPlanEntity
import com.example.data.local.MemorizationTaskEntity
import com.example.data.local.RecitationResultEntity
import com.example.data.model.SurahCatalog
import com.example.data.model.SurahMeta
import com.example.ui.theme.GoldBright
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun PlanTab(
    state: MemorizationUiState,
    allSurahs: List<SurahMeta>,
    onCreatePlan: (Int, Int, Int, PlanMode, Int) -> Unit,
    onEditPlan: (Int, Int, Int, PlanMode, Int) -> Unit,
    onToggleTask: (MemorizationTaskEntity) -> Unit,
    onDeletePlan: () -> Unit,
    onOpenReciteForTask: (Int, Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        val plan = state.activePlan
        if (plan == null) {
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoStories,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        Text(
                            text = "ابدأ خطة حفظ تناسب وقتك",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "اختر السورة ونطاق الآيات وحدد عدد الأيام أو الدقائق اليومية، وسيُنشئ التطبيق جدولاً يومياً مع المراجعة تلقائياً.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = { showCreateDialog = true },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("create_plan_empty_button")
                        ) {
                            Icon(Icons.Rounded.Add, null, Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.p3_new_plan))
                        }
                    }
                }
            }
        } else {
            // Active Plan Hero Card with Edit, Delete, Progress & Streak
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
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
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "سورة ${plan.surahName}",
                                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color(0xFFFAF7F0)
                                    )
                                    Text(
                                        text = "الآيات ${SurahCatalog.toArabicDigits(plan.startAyah)}–${SurahCatalog.toArabicDigits(plan.endAyah)} • ≈ ${SurahCatalog.toArabicDigits(plan.minutesPerDay)} دقيقة/يوم",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFFAF7F0).copy(alpha = 0.85f)
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(99.dp),
                                    color = GoldBright.copy(alpha = 0.22f),
                                    border = BorderStroke(1.dp, GoldBright.copy(alpha = 0.5f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.LocalFireDepartment,
                                            contentDescription = null,
                                            tint = GoldBright,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "${SurahCatalog.toArabicDigits(state.streakDays)} يوم",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = Color(0xFFFFF8E1)
                                        )
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "أُنجز ${SurahCatalog.toArabicDigits(state.completedCount)} من ${SurahCatalog.toArabicDigits(state.tasks.size)} يوم",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color(0xFFFAF7F0).copy(alpha = 0.9f)
                                    )
                                    Text(
                                        text = "${SurahCatalog.toArabicDigits((state.progressFraction * 100f).roundToInt())}٪",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = GoldBright
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { state.progressFraction },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(99.dp)),
                                    color = GoldBright,
                                    trackColor = Color.White.copy(alpha = 0.22f)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = { showEditDialog = true },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = GoldBright,
                                        contentColor = Color(0xFF1F1600)
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("edit_plan_button")
                                ) {
                                    Icon(Icons.Rounded.Edit, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.p3_edit_plan), maxLines = 1)
                                }
                                Surface(
                                    onClick = { showDeleteConfirm = true },
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFFB71C1C).copy(alpha = 0.85f),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("delete_plan_button")
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.p3_delete_plan),
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Day-by-Day Checklist
            item {
                Text(
                    text = "الجدول اليومي مع المراجعة",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            items(state.tasks, key = { it.id }) { task ->
                val isToday = state.todayTask?.id == task.id && !task.isCompleted
                TaskRowCard(
                    task = task,
                    isToday = isToday,
                    onToggle = { onToggleTask(task) },
                    onRecite = {
                        onOpenReciteForTask(task.surahNumber, task.newStartAyah, task.newEndAyah)
                    }
                )
            }
        }

        // Saved Recitation Results History
        if (state.savedResults.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.p3_saved_results_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            items(state.savedResults, key = { "res_${it.id}" }) { result ->
                SavedResultRowCard(result = result)
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    if (showCreateDialog) {
        PlanEditorDialog(
            title = stringResource(R.string.p3_new_plan),
            confirmLabel = stringResource(R.string.p3_create_plan),
            allSurahs = allSurahs,
            initialPlan = null,
            onDismiss = { showCreateDialog = false },
            onConfirm = { surahNum, start, end, mode, value ->
                onCreatePlan(surahNum, start, end, mode, value)
                showCreateDialog = false
            }
        )
    }

    if (showEditDialog && state.activePlan != null) {
        PlanEditorDialog(
            title = stringResource(R.string.p3_edit_plan),
            confirmLabel = stringResource(R.string.p3_save_edit),
            allSurahs = allSurahs,
            initialPlan = state.activePlan,
            onDismiss = { showEditDialog = false },
            onConfirm = { surahNum, start, end, mode, value ->
                onEditPlan(surahNum, start, end, mode, value)
                showEditDialog = false
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(R.string.p3_delete_confirm_title)) },
            text = { Text(stringResource(R.string.p3_delete_confirm_msg)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeletePlan()
                        showDeleteConfirm = false
                    },
                    modifier = Modifier.testTag("confirm_delete_plan_button")
                ) {
                    Text("حذف", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }
}

@Composable
private fun SavedResultRowCard(result: RecitationResultEntity) {
    val dateStr = remember(result.recordedAt) {
        SimpleDateFormat("d MMMM yyyy • hh:mm a", Locale("ar")).format(Date(result.recordedAt))
    }
    val rangeLabel = if (result.fromAyah == result.toAyah) {
        "آية ${SurahCatalog.toArabicDigits(result.fromAyah)}"
    } else {
        "الآيات ${SurahCatalog.toArabicDigits(result.fromAyah)}–${SurahCatalog.toArabicDigits(result.toAyah)}"
    }
    val badgeColor = when {
        result.accuracyPercent >= 85 -> Color(0xFF1B5E20)
        result.accuracyPercent >= 60 -> Color(0xFFE65100)
        else -> Color(0xFFB71C1C)
    }
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "سورة ${result.surahName} • $rangeLabel",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "صحيح ${SurahCatalog.toArabicDigits(result.correctWords)} من ${SurahCatalog.toArabicDigits(result.totalWords)} كلمة • $dateStr",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = badgeColor
            ) {
                Text(
                    text = "${SurahCatalog.toArabicDigits(result.accuracyPercent)}٪",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun TaskRowCard(
    task: MemorizationTaskEntity,
    isToday: Boolean,
    onToggle: () -> Unit,
    onRecite: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = when {
                task.isCompleted -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                isToday -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                else -> MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            if (isToday) 1.6.dp else 1.dp,
            when {
                task.isCompleted -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                isToday -> MaterialTheme.colorScheme.secondary
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("memo_task_day_${task.dayNumber}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconButton(
                onClick = onToggle,
                modifier = Modifier.testTag("memo_task_check_${task.dayNumber}")
            ) {
                Icon(
                    imageVector = if (task.isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = if (task.isCompleted) "إلغاء الإنجاز" else "تحديد كمنجز",
                    tint = if (task.isCompleted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(26.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "اليوم ${SurahCatalog.toArabicDigits(task.dayNumber)}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (isToday) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondary
                        ) {
                            Text(
                                text = "اليوم",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "${stringResource(R.string.p3_new_portion)}: آية ${SurahCatalog.toArabicDigits(task.newStartAyah)}–${SurahCatalog.toArabicDigits(task.newEndAyah)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                if (task.reviewStartAyah != null && task.reviewEndAyah != null) {
                    Text(
                        text = "${stringResource(R.string.p3_review_portion)}: آية ${SurahCatalog.toArabicDigits(task.reviewStartAyah)}–${SurahCatalog.toArabicDigits(task.reviewEndAyah)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            FilledTonalButton(
                onClick = onRecite,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.height(48.dp)
            ) {
                Icon(Icons.Rounded.Mic, null, Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("تسميع", maxLines = 1)
            }
        }
    }
}

@Composable
private fun PlanEditorDialog(
    title: String,
    confirmLabel: String,
    allSurahs: List<SurahMeta>,
    initialPlan: MemorizationPlanEntity?,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int, Int, PlanMode, Int) -> Unit
) {
    var selectedSurahNum by remember { mutableIntStateOf(initialPlan?.surahNumber ?: 67) }
    val surah = SurahCatalog.getByNumber(selectedSurahNum) ?: allSurahs.first()
    var showSurahPicker by remember { mutableStateOf(false) }

    var startText by remember(selectedSurahNum) {
        mutableStateOf(
            if (initialPlan != null && initialPlan.surahNumber == selectedSurahNum) {
                initialPlan.startAyah.toString()
            } else "1"
        )
    }
    var endText by remember(selectedSurahNum) {
        mutableStateOf(
            if (initialPlan != null && initialPlan.surahNumber == selectedSurahNum) {
                initialPlan.endAyah.toString()
            } else surah.ayahCount.toString()
        )
    }
    var mode by remember { mutableStateOf(PlanMode.BY_DAYS) }
    var valueText by remember(mode) {
        mutableStateOf(
            when {
                initialPlan != null && mode == PlanMode.BY_DAYS -> initialPlan.totalDays.toString()
                initialPlan != null && mode == PlanMode.BY_MINUTES -> initialPlan.minutesPerDay.toString()
                mode == PlanMode.BY_DAYS -> "7"
                else -> "15"
            }
        )
    }

    val safeStart = (startText.toIntOrNull() ?: 1).coerceIn(1, surah.ayahCount)
    val safeEnd = (endText.toIntOrNull() ?: surah.ayahCount).coerceIn(safeStart, surah.ayahCount)
    val totalAyahs = safeEnd - safeStart + 1
    val safeValue = (valueText.toIntOrNull() ?: 7).coerceAtLeast(1)
    val (estDays, estMinutes, perDay) = MemorizationViewModel.computePlanScheduleMetrics(
        totalAyahs = totalAyahs,
        mode = mode,
        value = safeValue
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    onClick = { showSurahPicker = true },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "سورة ${surah.nameSimple}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${SurahCatalog.toArabicDigits(surah.ayahCount)} آية",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = startText,
                        onValueChange = { startText = it.filter(Char::isDigit) },
                        label = { Text(stringResource(R.string.p3_start_ayah)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endText,
                        onValueChange = { endText = it.filter(Char::isDigit) },
                        label = { Text(stringResource(R.string.p3_end_ayah)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = mode == PlanMode.BY_DAYS,
                        onClick = { mode = PlanMode.BY_DAYS },
                        shape = SegmentedButtonDefaults.itemShape(0, 2)
                    ) {
                        Text(stringResource(R.string.p3_mode_days), maxLines = 1)
                    }
                    SegmentedButton(
                        selected = mode == PlanMode.BY_MINUTES,
                        onClick = { mode = PlanMode.BY_MINUTES },
                        shape = SegmentedButtonDefaults.itemShape(1, 2)
                    ) {
                        Text(stringResource(R.string.p3_mode_minutes), maxLines = 1)
                    }
                }

                OutlinedTextField(
                    value = valueText,
                    onValueChange = { valueText = it.filter(Char::isDigit) },
                    label = {
                        Text(if (mode == PlanMode.BY_DAYS) "عدد الأيام" else "عدد الدقائق يومياً")
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "الورد اليومي: ≈ ${SurahCatalog.toArabicDigits(perDay)} آيات • المدة: ${SurahCatalog.toArabicDigits(estDays)} يوم • ≈ ${SurahCatalog.toArabicDigits(estMinutes)} دقيقة/يوم",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        if (initialPlan != null) {
                            Text(
                                text = stringResource(R.string.p3_edit_keep_completed_note),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(surah.number, safeStart, safeEnd, mode, safeValue) },
                modifier = Modifier.testTag("confirm_plan_dialog_button")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        }
    )

    if (showSurahPicker) {
        SurahPickerDialog(
            allSurahs = allSurahs,
            onDismiss = { showSurahPicker = false },
            onSelect = { num ->
                selectedSurahNum = num
                showSurahPicker = false
            }
        )
    }
}

@Composable
fun SurahPickerDialog(
    allSurahs: List<SurahMeta>,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, allSurahs) {
        val t = query.trim()
        if (t.isEmpty()) allSurahs
        else {
            val norm = SurahCatalog.normalizeArabic(t)
            allSurahs.filter {
                it.number.toString() == t ||
                    SurahCatalog.normalizeArabic(it.nameSimple).contains(norm)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("اختر السورة") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("ابحث باسم السورة أو رقمها…") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered, key = { it.number }) { s ->
                        Surface(
                            onClick = { onSelect(s.number) },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${SurahCatalog.toArabicDigits(s.number)}. ${s.nameSimple}",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "${SurahCatalog.toArabicDigits(s.ayahCount)} آية",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}
