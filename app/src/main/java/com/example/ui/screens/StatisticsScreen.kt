package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Timelapse
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.DailyFocusStat
import com.example.domain.FocusSessionRecord
import com.example.domain.FocusStatsSummary
import com.example.domain.TimeFormatting
import com.example.ui.theme.MetricValueTextStyle

@Composable
fun StatisticsScreen(
    stats: FocusStatsSummary,
    onDeleteSession: (FocusSessionRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    var selectedDayIndex by rememberSaveable { mutableIntStateOf(6) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .testTag("statistics_list"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.stats_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.onSurface
                )
            }

            // Primary 3-metric summary row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SummaryMetricCard(
                        label = stringResource(R.string.stats_today),
                        value = TimeFormatting.formatDurationSummary(stats.todaySeconds),
                        subLabel = formatSessionCount(stats.todaySessions),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("stat_card_today")
                    )
                    SummaryMetricCard(
                        label = stringResource(R.string.stats_week),
                        value = TimeFormatting.formatDurationSummary(stats.weekSeconds),
                        subLabel = formatSessionCount(stats.weekSessions),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("stat_card_week")
                    )
                    SummaryMetricCard(
                        label = stringResource(R.string.stats_streak),
                        value = stringResource(R.string.stats_streak_days, stats.currentStreakDays),
                        subLabel = stringResource(R.string.stats_all_time),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("stat_card_streak")
                    )
                }
            }

            // Interactive 7-day bar chart (tap either bar column or weekday label)
            item {
                val safeIndex = selectedDayIndex.coerceIn(0, (stats.last7Days.size - 1).coerceAtLeast(0))
                val selectedDay = stats.last7Days.getOrNull(safeIndex)

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surfaceContainerLow,
                    border = BorderStroke(1.dp, colors.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("weekly_chart_card")
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = stringResource(R.string.stats_last_7_days),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.onSurface
                                )
                                if (selectedDay != null) {
                                    Text(
                                        text = "${selectedDay.fullDateLabel} · ${formatSessionCount(selectedDay.sessionCount)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                            }
                            if (selectedDay != null) {
                                Text(
                                    text = TimeFormatting.formatDurationSummary(selectedDay.totalSeconds),
                                    style = MetricValueTextStyle,
                                    color = colors.secondary,
                                    modifier = Modifier.testTag("selected_day_duration")
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        WeeklyBarChart(
                            days = stats.last7Days,
                            selectedIndex = safeIndex,
                            onSelectDay = { selectedDayIndex = it },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // All-time overview strip
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surfaceContainerLow,
                    border = BorderStroke(1.dp, colors.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        InlineStatColumn(
                            label = stringResource(R.string.stats_all_time),
                            value = TimeFormatting.formatDurationSummary(stats.allTimeSeconds)
                        )
                        InlineStatColumn(
                            label = stringResource(R.string.stats_total_sessions),
                            value = stats.allTimeSessions.toString()
                        )
                        InlineStatColumn(
                            label = stringResource(R.string.stats_avg_session),
                            value = TimeFormatting.formatDurationSummary(stats.averageSessionSeconds)
                        )
                    }
                }
            }

            // Recent sessions section
            item {
                Text(
                    text = stringResource(R.string.stats_recent_sessions),
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            if (stats.recentSessions.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.surfaceContainerLow,
                        border = BorderStroke(1.dp, colors.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("stats_empty_state")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Timelapse,
                                contentDescription = null,
                                tint = colors.onSurfaceVariant,
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = stringResource(R.string.stats_empty_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = stringResource(R.string.stats_empty_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(
                    items = stats.recentSessions,
                    key = { it.id }
                ) { record ->
                    SessionHistoryRow(
                        record = record,
                        onDelete = { onDeleteSession(record) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun SummaryMetricCard(
    label: String,
    value: String,
    subLabel: String,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                style = MetricValueTextStyle,
                color = colors.onSurface,
                maxLines = 1
            )
            Text(
                text = subLabel,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun WeeklyBarChart(
    days: List<DailyFocusStat>,
    selectedIndex: Int,
    onSelectDay: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    if (days.isEmpty()) return

    val maxSeconds = days.maxOf { it.totalSeconds }.coerceAtLeast(1800L)

    Column(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp)
                .pointerInput(days.size) {
                    detectTapGestures { offset ->
                        if (size.width > 0 && days.isNotEmpty()) {
                            val slotWidth = size.width.toFloat() / days.size
                            val tapped = (offset.x / slotWidth).toInt().coerceIn(0, days.lastIndex)
                            onSelectDay(tapped)
                        }
                    }
                }
        ) {
            val gridLineColor = colors.outlineVariant.copy(alpha = 0.7f)
            val barCount = days.size
            val slotWidth = size.width / barCount
            val barWidth = (slotWidth * 0.42f).coerceIn(10.dp.toPx(), 26.dp.toPx())
            val maxBarHeight = size.height - 8.dp.toPx()

            for (fraction in listOf(0f, 0.5f, 1f)) {
                val y = size.height - (maxBarHeight * fraction)
                drawLine(
                    color = gridLineColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            days.forEachIndexed { index, stat ->
                val centerX = slotWidth * index + slotWidth / 2f
                val ratio = if (stat.totalSeconds <= 0L) 0f else {
                    (stat.totalSeconds.toFloat() / maxSeconds.toFloat()).coerceIn(0.06f, 1f)
                }
                val barHeight = if (ratio == 0f) 3.dp.toPx() else maxBarHeight * ratio
                val barColor = when {
                    index == selectedIndex -> colors.secondary
                    stat.totalSeconds > 0L -> colors.onSurfaceVariant.copy(alpha = 0.55f)
                    else -> colors.outlineVariant
                }

                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(centerX - barWidth / 2f, size.height - barHeight),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            days.forEachIndexed { index, stat ->
                val isSelected = index == selectedIndex
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelectDay(index) }
                        .testTag("chart_day_$index")
                ) {
                    Text(
                        text = stat.shortDayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) colors.onSurface else colors.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun InlineStatColumn(
    label: String,
    value: String
) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant
        )
        Text(
            text = value,
            style = MetricValueTextStyle,
            color = colors.onSurface
        )
    }
}

@Composable
private fun SessionHistoryRow(
    record: FocusSessionRecord,
    onDelete: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.phase_focus),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurface
                )
                Text(
                    text = TimeFormatting.formatSessionTimestamp(record.completedAtEpochMs),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = TimeFormatting.formatDurationSummary(record.durationSeconds),
                    style = MetricValueTextStyle,
                    color = colors.onSurface
                )
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("delete_session_${record.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete_session),
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        HorizontalDivider(color = colors.outlineVariant)
    }
}

@Composable
private fun formatSessionCount(count: Int): String {
    return pluralStringResource(R.plurals.stats_sessions_plural, count, count)
}
