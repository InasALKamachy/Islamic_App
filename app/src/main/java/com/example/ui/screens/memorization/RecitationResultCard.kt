package com.example.ui.screens.memorization

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.SurahCatalog
import com.example.domain.RecitationEvaluation
import com.example.domain.WordMatchStatus
import com.example.ui.theme.AmiriFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecitationResultCard(
    eval: RecitationEvaluation,
    isSaved: Boolean,
    isListenEnabled: Boolean,
    onListenRange: () -> Unit,
    onRetry: () -> Unit,
    onSaveResult: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ringColor = when {
        eval.accuracyPercent >= 85 -> Color(0xFF1B7A3E)
        eval.accuracyPercent >= 60 -> Color(0xFFEF6C00)
        else -> Color(0xFFC62828)
    }
    val animatedSweep by animateFloatAsState(
        targetValue = (eval.accuracyPercent / 100f).coerceIn(0f, 1f) * 360f,
        animationSpec = tween(durationMillis = 700),
        label = "accuracyRingSweep"
    )

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("recitation_result_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header with Accuracy Progress Ring
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.p3_accuracy_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "صحيح ${SurahCatalog.toArabicDigits(eval.correctCount)} من ${SurahCatalog.toArabicDigits(eval.totalExpectedWords)} كلمة",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        ResultLegendDot(color = Color(0xFF1B7A3E), label = "صحيح")
                        ResultLegendDot(color = Color(0xFFEF6C00), label = "قريب")
                        ResultLegendDot(color = Color(0xFFC62828), label = "خطأ/ناقص")
                    }
                }

                Box(
                    modifier = Modifier.size(92.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val trackColor = MaterialTheme.colorScheme.surfaceVariant
                    Canvas(modifier = Modifier.size(92.dp)) {
                        val strokePx = 10.dp.toPx()
                        val inset = strokePx / 2f
                        val arcSize = Size(size.width - strokePx, size.height - strokePx)
                        drawArc(
                            color = trackColor,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = ringColor,
                            startAngle = -90f,
                            sweepAngle = animatedSweep,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    }
                    Text(
                        text = "${SurahCatalog.toArabicDigits(eval.accuracyPercent)}٪",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = ringColor
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Section 1: ما قلتَه
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.p3_what_you_said),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (eval.spokenWords.isEmpty()) {
                        Text(
                            text = eval.transcriptUsed.ifBlank { "—" },
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp)
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp)
                        ) {
                            eval.spokenWords.forEach { w ->
                                WordChip(text = w.spokenOriginal, status = w.status)
                            }
                        }
                    }
                }
            }

            // Section 2: النص الصحيح
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.p3_correct_text),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                    ) {
                        eval.alignedWords.forEach { w ->
                            WordChip(text = w.expectedOriginal, status = w.status)
                        }
                    }
                }
            }

            // Section 3: كلمات تحتاج مراجعة
            if (eval.wordsToReview.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFC62828).copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, Color(0xFFC62828).copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.p3_words_to_review),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFFB71C1C)
                        )
                        Text(
                            text = eval.wordsToReview.joinToString(" • "),
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = AmiriFontFamily,
                                fontSize = 20.sp,
                                lineHeight = 32.sp
                            ),
                            color = Color(0xFFB71C1C)
                        )
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF1B7A3E).copy(alpha = 0.10f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = Color(0xFF1B7A3E),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "ما شاء الله! جميع الكلمات مطابقة للنص الصحيح.",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFF145A2D),
                            textAlign = TextAlign.Start
                        )
                    }
                }
            }

            // Action Buttons: استمع للآيات | إعادة المحاولة | حفظ النتيجة
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onListenRange,
                    enabled = isListenEnabled,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("listen_range_result_button")
                ) {
                    Icon(Icons.Rounded.VolumeUp, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.p3_listen_ayahs), maxLines = 1)
                }
                OutlinedButton(
                    onClick = onRetry,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("try_again_recite_button")
                ) {
                    Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.p3_try_again), maxLines = 1)
                }
            }

            FilledTonalButton(
                onClick = onSaveResult,
                enabled = !isSaved,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = if (isSaved) Color(0xFF1B7A3E).copy(alpha = 0.14f)
                    else MaterialTheme.colorScheme.secondaryContainer
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_recitation_result_button")
            ) {
                Icon(
                    imageVector = if (isSaved) Icons.Rounded.BookmarkAdded else Icons.Rounded.Save,
                    contentDescription = null,
                    tint = if (isSaved) Color(0xFF145A2D) else MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(if (isSaved) R.string.p3_result_saved else R.string.p3_save_result),
                    color = if (isSaved) Color(0xFF145A2D) else MaterialTheme.colorScheme.onSecondaryContainer,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun WordChip(text: String, status: WordMatchStatus) {
    val bg = when (status) {
        WordMatchStatus.CORRECT -> Color(0xFF1B7A3E).copy(alpha = 0.14f)
        WordMatchStatus.CLOSE -> Color(0xFFEF6C00).copy(alpha = 0.18f)
        WordMatchStatus.MISSING_OR_WRONG -> Color(0xFFC62828).copy(alpha = 0.15f)
    }
    val fg = when (status) {
        WordMatchStatus.CORRECT -> Color(0xFF145A2D)
        WordMatchStatus.CLOSE -> Color(0xFFBF360C)
        WordMatchStatus.MISSING_OR_WRONG -> Color(0xFFB71C1C)
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bg
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = AmiriFontFamily,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            ),
            color = fg,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun ResultLegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
