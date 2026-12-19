package com.example.ui.screens.prayer

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.preferences.SavedPrayerState
import com.example.sensors.rememberCompassHeading
import com.example.ui.theme.GoldBright
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun QiblaTab(
    savedState: SavedPrayerState,
    modifier: Modifier = Modifier
) {
    val headingState by rememberCompassHeading()
    val qiblaBearing = savedState.qiblaBearing

    val targetRotation = if (qiblaBearing != null) {
        (qiblaBearing.toFloat() - headingState.azimuthDegrees + 360f) % 360f
    } else 0f

    val dialRotation by animateFloatAsState(
        targetValue = -headingState.azimuthDegrees,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 220f),
        label = "dialRotation"
    )
    val qiblaAngleDiff = if (qiblaBearing != null) {
        val raw = abs((headingState.azimuthDegrees - qiblaBearing.toFloat() + 540f) % 360f - 180f)
        raw
    } else 180f
    val isAligned = headingState.sensorAvailable && qiblaBearing != null && qiblaAngleDiff <= 6f

    val primaryColor = MaterialTheme.colorScheme.primary
    val outlineColor = MaterialTheme.colorScheme.outlineVariant
    val onSurface = MaterialTheme.colorScheme.onSurface

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text(
            text = stringResource(R.string.p2_qibla_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary
        )

        if (!savedState.hasLocation || qiblaBearing == null) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.p2_location_needed),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(20.dp)
                )
            }
        } else {
            // Degrees Fallback / Readout Card
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isAligned) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surface
                    }
                ),
                border = BorderStroke(
                    if (isAligned) 2.dp else 1.dp,
                    if (isAligned) primaryColor else outlineColor
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.p2_qibla_angle),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${qiblaBearing.roundToInt()}°",
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 36.sp
                        ),
                        color = primaryColor
                    )
                    if (isAligned) {
                        Text(
                            text = stringResource(R.string.p2_qibla_aligned),
                            style = MaterialTheme.typography.titleSmall,
                            color = primaryColor
                        )
                    } else if (savedState.locationLabel.isNotBlank()) {
                        Text(
                            text = savedState.locationLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Compass Dial
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 310.dp)
                    .aspectRatio(1f)
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val radius = size.minDimension / 2f - 8.dp.toPx()

                    // Outer ring
                    drawCircle(
                        color = if (isAligned) primaryColor.copy(alpha = 0.12f) else outlineColor.copy(alpha = 0.25f),
                        radius = radius,
                        center = Offset(cx, cy)
                    )
                    drawCircle(
                        color = if (isAligned) primaryColor else outlineColor,
                        radius = radius,
                        center = Offset(cx, cy),
                        style = Stroke(width = 3.dp.toPx())
                    )

                    // Fixed top indicator notch
                    val notch = Path().apply {
                        moveTo(cx, cy - radius - 8.dp.toPx())
                        lineTo(cx - 8.dp.toPx(), cy - radius + 8.dp.toPx())
                        lineTo(cx + 8.dp.toPx(), cy - radius + 8.dp.toPx())
                        close()
                    }
                    drawPath(notch, color = if (isAligned) primaryColor else GoldBright)

                    // Rotating compass ticks & Qibla needle
                    rotate(degrees = if (headingState.sensorAvailable) dialRotation else 0f, pivot = Offset(cx, cy)) {
                        for (deg in 0 until 360 step 15) {
                            val rad = (deg - 90) * PI / 180.0
                            val isCardinal = deg % 90 == 0
                            val innerR = radius - (if (isCardinal) 18.dp.toPx() else 9.dp.toPx())
                            drawLine(
                                color = if (deg == 0) Color(0xFFB3261E) else onSurface.copy(alpha = if (isCardinal) 0.7f else 0.3f),
                                start = Offset(cx + (innerR * cos(rad)).toFloat(), cy + (innerR * sin(rad)).toFloat()),
                                end = Offset(cx + ((radius - 3.dp.toPx()) * cos(rad)).toFloat(), cy + ((radius - 3.dp.toPx()) * sin(rad)).toFloat()),
                                strokeWidth = if (isCardinal) 3.dp.toPx() else 1.4.dp.toPx()
                            )
                        }

                        // Qibla golden pointer rotated to qiblaBearing relative to North
                        rotate(degrees = qiblaBearing.toFloat(), pivot = Offset(cx, cy)) {
                            val tipY = cy - radius * 0.78f
                            val tailY = cy + radius * 0.28f
                            val pointer = Path().apply {
                                moveTo(cx, tipY)
                                lineTo(cx - 14.dp.toPx(), cy)
                                lineTo(cx, tailY)
                                lineTo(cx + 14.dp.toPx(), cy)
                                close()
                            }
                            drawPath(pointer, color = if (isAligned) primaryColor else GoldBright)

                            // Small Kaaba square badge near pointer tip
                            drawCircle(
                                color = Color(0xFF1A1A1A),
                                radius = 10.dp.toPx(),
                                center = Offset(cx, tipY + 18.dp.toPx())
                            )
                            drawCircle(
                                color = GoldBright,
                                radius = 10.dp.toPx(),
                                center = Offset(cx, tipY + 18.dp.toPx()),
                                style = Stroke(width = 2.dp.toPx())
                            )
                        }
                    }

                    // Center pivot
                    drawCircle(color = primaryColor, radius = 8.dp.toPx(), center = Offset(cx, cy))
                    drawCircle(color = Color.White, radius = 3.dp.toPx(), center = Offset(cx, cy))
                }
            }

            if (!headingState.sensorAvailable) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.p2_qibla_no_sensor),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.p2_qibla_calibration),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "الاتجاه النسبي الحالي: ${targetRotation.roundToInt()}°",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
