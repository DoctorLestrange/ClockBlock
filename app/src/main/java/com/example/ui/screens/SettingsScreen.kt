package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.domain.AppThemeMode
import com.example.domain.PomodoroSettings
import com.example.ui.theme.GraphiteBackground
import com.example.ui.theme.GraphiteSurfaceContainer
import com.example.ui.theme.MetricValueTextStyle
import com.example.ui.theme.PaperBackground
import com.example.ui.theme.PaperSurfaceContainer
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: PomodoroSettings,
    onSelectTheme: (AppThemeMode) -> Unit,
    onApplyPreset: (focusMinutes: Int, shortBreakMinutes: Int, longBreakMinutes: Int) -> Unit,
    onUpdateSettings: ((PomodoroSettings) -> PomodoroSettings) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    var showClearDialog by rememberSaveable { mutableStateOf(false) }

    // Keep smooth local preview while dragging Focus duration slider; persist only on drag release.
    var focusSliderValue by remember { mutableFloatStateOf(settings.focusMinutes.toFloat()) }
    LaunchedEffect(settings.focusMinutes) {
        focusSliderValue = settings.focusMinutes.toFloat()
    }
    val displayedFocusMinutes = focusSliderValue.roundToInt().coerceIn(
        PomodoroSettings.MIN_FOCUS_MINUTES,
        PomodoroSettings.MAX_FOCUS_MINUTES
    )

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = colors.surfaceContainer,
            titleContentColor = colors.onSurface,
            textContentColor = colors.onSurfaceVariant,
            title = { Text(stringResource(R.string.dialog_clear_history_title)) },
            text = { Text(stringResource(R.string.dialog_clear_history_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        onClearHistory()
                    },
                    modifier = Modifier.testTag("confirm_clear_history_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_clear),
                        color = colors.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        color = colors.onSurfaceVariant
                    )
                }
            }
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .testTag("settings_list"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.onSurface
                )
            }

            // Appearance: Explicit two-theme selector
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionLabel(stringResource(R.string.settings_section_appearance))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ThemeOptionCard(
                            title = stringResource(R.string.settings_theme_dark),
                            bgSwatch = GraphiteBackground,
                            cardSwatch = GraphiteSurfaceContainer,
                            selected = settings.themeMode == AppThemeMode.DARK_GRAPHITE,
                            onClick = { onSelectTheme(AppThemeMode.DARK_GRAPHITE) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("theme_option_dark")
                        )
                        ThemeOptionCard(
                            title = stringResource(R.string.settings_theme_light),
                            bgSwatch = PaperBackground,
                            cardSwatch = PaperSurfaceContainer,
                            selected = settings.themeMode == AppThemeMode.LIGHT_PAPER,
                            onClick = { onSelectTheme(AppThemeMode.LIGHT_PAPER) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("theme_option_light")
                        )
                    }
                }
            }

            // Presets
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionLabel(stringResource(R.string.settings_section_presets))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PresetChip(
                            label = stringResource(R.string.preset_classic),
                            selected = settings.focusMinutes == 25 && settings.shortBreakMinutes == 5,
                            onClick = { onApplyPreset(25, 5, 15) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("preset_classic")
                        )
                        PresetChip(
                            label = stringResource(R.string.preset_deep),
                            selected = settings.focusMinutes == 50 && settings.shortBreakMinutes == 10,
                            onClick = { onApplyPreset(50, 10, 20) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("preset_deep")
                        )
                        PresetChip(
                            label = stringResource(R.string.preset_sprint),
                            selected = settings.focusMinutes == 15 && settings.shortBreakMinutes == 3,
                            onClick = { onApplyPreset(15, 3, 10) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("preset_sprint")
                        )
                    }
                }
            }

            // Pomodoro Intervals
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionLabel(stringResource(R.string.settings_section_intervals))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.surfaceContainerLow,
                        border = BorderStroke(1.dp, colors.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                            // Focus duration with stepper + fine slider
                            IntervalStepperRow(
                                label = stringResource(R.string.settings_focus_duration),
                                valueText = stringResource(R.string.unit_min_short, displayedFocusMinutes),
                                canDecrease = settings.focusMinutes > PomodoroSettings.MIN_FOCUS_MINUTES,
                                canIncrease = settings.focusMinutes < PomodoroSettings.MAX_FOCUS_MINUTES,
                                decreaseTag = "focus_duration_minus",
                                increaseTag = "focus_duration_plus",
                                onDecrease = {
                                    onUpdateSettings {
                                        it.copy(
                                            focusMinutes = (it.focusMinutes - 5).coerceIn(
                                                PomodoroSettings.MIN_FOCUS_MINUTES,
                                                PomodoroSettings.MAX_FOCUS_MINUTES
                                            )
                                        )
                                    }
                                },
                                onIncrease = {
                                    onUpdateSettings {
                                        it.copy(
                                            focusMinutes = (it.focusMinutes + 5).coerceIn(
                                                PomodoroSettings.MIN_FOCUS_MINUTES,
                                                PomodoroSettings.MAX_FOCUS_MINUTES
                                            )
                                        )
                                    }
                                }
                            )
                            Slider(
                                value = focusSliderValue,
                                onValueChange = { raw ->
                                    focusSliderValue = raw
                                },
                                onValueChangeFinished = {
                                    val mins = focusSliderValue.roundToInt().coerceIn(
                                        PomodoroSettings.MIN_FOCUS_MINUTES,
                                        PomodoroSettings.MAX_FOCUS_MINUTES
                                    )
                                    onUpdateSettings { it.copy(focusMinutes = mins) }
                                },
                                valueRange = PomodoroSettings.MIN_FOCUS_MINUTES.toFloat()..PomodoroSettings.MAX_FOCUS_MINUTES.toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = colors.primary,
                                    activeTrackColor = colors.secondary,
                                    inactiveTrackColor = colors.outlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 4.dp)
                                    .testTag("focus_duration_slider")
                            )

                            HorizontalDivider(color = colors.outlineVariant)

                            IntervalStepperRow(
                                label = stringResource(R.string.settings_short_break),
                                valueText = stringResource(R.string.unit_min_short, settings.shortBreakMinutes),
                                canDecrease = settings.shortBreakMinutes > PomodoroSettings.MIN_SHORT_BREAK_MINUTES,
                                canIncrease = settings.shortBreakMinutes < PomodoroSettings.MAX_SHORT_BREAK_MINUTES,
                                decreaseTag = "short_break_minus",
                                increaseTag = "short_break_plus",
                                onDecrease = {
                                    onUpdateSettings {
                                        it.copy(
                                            shortBreakMinutes = (it.shortBreakMinutes - 1).coerceIn(
                                                PomodoroSettings.MIN_SHORT_BREAK_MINUTES,
                                                PomodoroSettings.MAX_SHORT_BREAK_MINUTES
                                            )
                                        )
                                    }
                                },
                                onIncrease = {
                                    onUpdateSettings {
                                        it.copy(
                                            shortBreakMinutes = (it.shortBreakMinutes + 1).coerceIn(
                                                PomodoroSettings.MIN_SHORT_BREAK_MINUTES,
                                                PomodoroSettings.MAX_SHORT_BREAK_MINUTES
                                            )
                                        )
                                    }
                                }
                            )

                            HorizontalDivider(color = colors.outlineVariant)

                            IntervalStepperRow(
                                label = stringResource(R.string.settings_long_break),
                                valueText = stringResource(R.string.unit_min_short, settings.longBreakMinutes),
                                canDecrease = settings.longBreakMinutes > PomodoroSettings.MIN_LONG_BREAK_MINUTES,
                                canIncrease = settings.longBreakMinutes < PomodoroSettings.MAX_LONG_BREAK_MINUTES,
                                decreaseTag = "long_break_minus",
                                increaseTag = "long_break_plus",
                                onDecrease = {
                                    onUpdateSettings {
                                        it.copy(
                                            longBreakMinutes = (it.longBreakMinutes - 5).coerceIn(
                                                PomodoroSettings.MIN_LONG_BREAK_MINUTES,
                                                PomodoroSettings.MAX_LONG_BREAK_MINUTES
                                            )
                                        )
                                    }
                                },
                                onIncrease = {
                                    onUpdateSettings {
                                        it.copy(
                                            longBreakMinutes = (it.longBreakMinutes + 5).coerceIn(
                                                PomodoroSettings.MIN_LONG_BREAK_MINUTES,
                                                PomodoroSettings.MAX_LONG_BREAK_MINUTES
                                            )
                                        )
                                    }
                                }
                            )

                            HorizontalDivider(color = colors.outlineVariant)

                            IntervalStepperRow(
                                label = stringResource(R.string.settings_long_break_interval),
                                valueText = pluralStringResource(
                                    R.plurals.unit_cycles_plural,
                                    settings.sessionsBeforeLongBreak,
                                    settings.sessionsBeforeLongBreak
                                ),
                                canDecrease = settings.sessionsBeforeLongBreak > PomodoroSettings.MIN_SESSIONS_BEFORE_LONG_BREAK,
                                canIncrease = settings.sessionsBeforeLongBreak < PomodoroSettings.MAX_SESSIONS_BEFORE_LONG_BREAK,
                                decreaseTag = "cycle_count_minus",
                                increaseTag = "cycle_count_plus",
                                onDecrease = {
                                    onUpdateSettings {
                                        it.copy(
                                            sessionsBeforeLongBreak = (it.sessionsBeforeLongBreak - 1).coerceIn(
                                                PomodoroSettings.MIN_SESSIONS_BEFORE_LONG_BREAK,
                                                PomodoroSettings.MAX_SESSIONS_BEFORE_LONG_BREAK
                                            )
                                        )
                                    }
                                },
                                onIncrease = {
                                    onUpdateSettings {
                                        it.copy(
                                            sessionsBeforeLongBreak = (it.sessionsBeforeLongBreak + 1).coerceIn(
                                                PomodoroSettings.MIN_SESSIONS_BEFORE_LONG_BREAK,
                                                PomodoroSettings.MAX_SESSIONS_BEFORE_LONG_BREAK
                                            )
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // Session Flow & Feedback toggles
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionLabel(stringResource(R.string.settings_section_behavior))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.surfaceContainerLow,
                        border = BorderStroke(1.dp, colors.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                            ToggleSettingRow(
                                title = stringResource(R.string.settings_auto_start_breaks),
                                subtitle = stringResource(R.string.settings_auto_start_breaks_desc),
                                checked = settings.autoStartBreaks,
                                testTag = "switch_auto_start_breaks",
                                onCheckedChange = { enabled ->
                                    onUpdateSettings { it.copy(autoStartBreaks = enabled) }
                                }
                            )
                            HorizontalDivider(color = colors.outlineVariant)
                            ToggleSettingRow(
                                title = stringResource(R.string.settings_auto_start_focus),
                                subtitle = stringResource(R.string.settings_auto_start_focus_desc),
                                checked = settings.autoStartFocus,
                                testTag = "switch_auto_start_focus",
                                onCheckedChange = { enabled ->
                                    onUpdateSettings { it.copy(autoStartFocus = enabled) }
                                }
                            )
                            HorizontalDivider(color = colors.outlineVariant)
                            ToggleSettingRow(
                                title = stringResource(R.string.settings_keep_screen_on),
                                subtitle = stringResource(R.string.settings_keep_screen_on_desc),
                                checked = settings.keepScreenOn,
                                testTag = "switch_keep_screen_on",
                                onCheckedChange = { enabled ->
                                    onUpdateSettings { it.copy(keepScreenOn = enabled) }
                                }
                            )
                            HorizontalDivider(color = colors.outlineVariant)
                            ToggleSettingRow(
                                title = stringResource(R.string.settings_sound_enabled),
                                subtitle = stringResource(R.string.settings_sound_enabled_desc),
                                checked = settings.soundEnabled,
                                testTag = "switch_sound_enabled",
                                onCheckedChange = { enabled ->
                                    onUpdateSettings { it.copy(soundEnabled = enabled) }
                                }
                            )
                            HorizontalDivider(color = colors.outlineVariant)
                            ToggleSettingRow(
                                title = stringResource(R.string.settings_haptic_enabled),
                                subtitle = stringResource(R.string.settings_haptic_enabled_desc),
                                checked = settings.hapticEnabled,
                                testTag = "switch_haptic_enabled",
                                onCheckedChange = { enabled ->
                                    onUpdateSettings { it.copy(hapticEnabled = enabled) }
                                }
                            )
                        }
                    }
                }
            }

            // Data management
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionLabel(stringResource(R.string.settings_section_data))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.surfaceContainerLow,
                        border = BorderStroke(1.dp, colors.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { showClearDialog = true }
                            .testTag("clear_history_row")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.settings_clear_history),
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.error
                            )
                            Text(
                                text = stringResource(R.string.settings_clear_history_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    text = stringResource(R.string.settings_version_footer, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 12.dp)
                        .testTag("settings_version_footer")
                )
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun ThemeOptionCard(
    title: String,
    bgSwatch: Color,
    cardSwatch: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) colors.surfaceContainerHigh else colors.surfaceContainerLow,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) colors.secondary else colors.outlineVariant
        ),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(bgSwatch)
                    .border(1.dp, colors.outline, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(cardSwatch)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = colors.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PresetChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) colors.surfaceContainerHigh else colors.surfaceContainerLow,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) colors.secondary else colors.outlineVariant
        ),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) colors.onSurface else colors.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun IntervalStepperRow(
    label: String,
    valueText: String,
    canDecrease: Boolean,
    canIncrease: Boolean,
    decreaseTag: String,
    increaseTag: String,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.onSurface,
            modifier = Modifier.weight(1f)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            IconButton(
                onClick = onDecrease,
                enabled = canDecrease,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(decreaseTag)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Remove,
                    contentDescription = stringResource(R.string.cd_decrease_minutes),
                    tint = if (canDecrease) colors.onSurface else colors.outline,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = valueText,
                style = MetricValueTextStyle.copy(fontSize = 15.sp),
                color = colors.onSurface
            )
            IconButton(
                onClick = onIncrease,
                enabled = canIncrease,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(increaseTag)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.cd_increase_minutes),
                    tint = if (canIncrease) colors.onSurface else colors.outline,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun ToggleSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.background,
                checkedTrackColor = colors.secondary,
                uncheckedThumbColor = colors.onSurfaceVariant,
                uncheckedTrackColor = colors.surfaceContainerHigh,
                uncheckedBorderColor = colors.outline
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}
