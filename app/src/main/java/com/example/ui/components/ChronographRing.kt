package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.TimeFormatting
import com.example.domain.TimerPhase
import com.example.domain.TimerStatus
import com.example.ui.theme.TimerDisplayTextStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ChronographRing(
    remainingMs: Long,
    progress: Float,
    phase: TimerPhase,
    status: TimerStatus,
    completedInCycle: Int,
    sessionsBeforeLongBreak: Int,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "timer_ring_progress"
    )

    val colors = MaterialTheme.colorScheme
    val accentColor = when (phase) {
        TimerPhase.FOCUS -> colors.secondary
        TimerPhase.SHORT_BREAK, TimerPhase.LONG_BREAK -> colors.tertiary
    }
    val trackColor = colors.outlineVariant
    val minorTickColor = colors.outlineVariant.copy(alpha = 0.65f)
    val majorTickColor = colors.outline.copy(alpha = 0.9f)

    val formattedTime = TimeFormatting.formatCountdown(remainingMs)
    val phaseText = when (phase) {
        TimerPhase.FOCUS -> stringResource(R.string.phase_focus)
        TimerPhase.SHORT_BREAK -> stringResource(R.string.phase_short_break)
        TimerPhase.LONG_BREAK -> stringResource(R.string.phase_long_break)
    }
    val statusCaption = when (status) {
        TimerStatus.PAUSED -> stringResource(R.string.status_paused).uppercase()
        TimerStatus.IDLE -> stringResource(R.string.status_ready).uppercase()
        TimerStatus.RUNNING -> phaseText.uppercase()
    }
    val cycleSlots = sessionsBeforeLongBreak.coerceIn(2, 8)
    val filledSlots = completedInCycle.coerceIn(0, cycleSlots)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .semantics(mergeDescendants = true) {
                contentDescription = "$phaseText, $formattedTime remaining"
            }
            .testTag("chronograph_ring")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val minSide = size.minDimension
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerRadius = minSide / 2f - 4.dp.toPx()
            val arcRadius = outerRadius - 14.dp.toPx()
            val arcStrokeWidth = 3.5.dp.toPx()

            // Precision 60-tick architectural bezel
            for (i in 0 until 60) {
                val isMajor = i % 5 == 0
                val angleRad = ((i * 6.0) - 90.0) * (PI / 180.0)
                val tickLength = if (isMajor) 7.dp.toPx() else 3.5.dp.toPx()
                val startR = outerRadius - tickLength
                val start = Offset(
                    x = center.x + (startR * cos(angleRad)).toFloat(),
                    y = center.y + (startR * sin(angleRad)).toFloat()
                )
                val end = Offset(
                    x = center.x + (outerRadius * cos(angleRad)).toFloat(),
                    y = center.y + (outerRadius * sin(angleRad)).toFloat()
                )
                drawLine(
                    color = if (isMajor) majorTickColor else minorTickColor,
                    start = start,
                    end = end,
                    strokeWidth = if (isMajor) 1.5.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Quiet hairline track
            drawCircle(
                color = trackColor,
                radius = arcRadius,
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )

            // Progress sweep arc
            val sweepAngle = animatedProgress * 360f
            if (sweepAngle > 0.25f) {
                val topLeft = Offset(center.x - arcRadius, center.y - arcRadius)
                val arcSize = Size(arcRadius * 2f, arcRadius * 2f)
                drawArc(
                    color = accentColor,
                    startAngle = -90f,
                    sweepAngle = sweepAngle,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = arcStrokeWidth, cap = StrokeCap.Round)
                )

                // Leading precision indicator dot
                val headAngleRad = (sweepAngle - 90f) * (PI / 180.0)
                val headOffset = Offset(
                    x = center.x + (arcRadius * cos(headAngleRad)).toFloat(),
                    y = center.y + (arcRadius * sin(headAngleRad)).toFloat()
                )
                drawCircle(
                    color = accentColor,
                    radius = 4.dp.toPx(),
                    center = headOffset
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = statusCaption,
                style = MaterialTheme.typography.labelSmall,
                color = if (status == TimerStatus.RUNNING) accentColor else colors.onSurfaceVariant,
                letterSpacing = 1.8.sp,
                modifier = Modifier.testTag("timer_status_label")
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = formattedTime,
                style = if (formattedTime.length > 5) {
                    TimerDisplayTextStyle.copy(fontSize = 44.sp, lineHeight = 50.sp)
                } else {
                    TimerDisplayTextStyle
                },
                color = colors.onSurface,
                maxLines = 1,
                modifier = Modifier.testTag("timer_countdown_text")
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (index in 0 until cycleSlots) {
                    val isCompleted = index < filledSlots
                    val isCurrentFocus = phase == TimerPhase.FOCUS &&
                        index == filledSlots &&
                        status != TimerStatus.IDLE
                    val dotColor = when {
                        isCompleted -> accentColor
                        isCurrentFocus -> accentColor.copy(alpha = 0.55f)
                        else -> colors.outline
                    }
                    Box(
                        modifier = Modifier
                            .size(if (isCompleted || isCurrentFocus) 7.dp else 5.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                }
            }
        }
    }
}
