package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.R
import com.example.domain.AppThemeMode
import com.example.domain.PomodoroSettings
import com.example.domain.TimerPhase
import com.example.domain.TimerState
import com.example.domain.TimerStatus
import com.example.ui.components.ChronographRing

@Composable
fun TimerScreen(
    timerState: TimerState,
    settings: PomodoroSettings,
    onToggleStartPause: () -> Unit,
    onReset: () -> Unit,
    onSkipPhase: () -> Unit,
    onSelectPhase: (TimerPhase) -> Unit,
    onAdjustIdleMinutes: (Int) -> Unit,
    onToggleTheme: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    val isRunning = timerState.status == TimerStatus.RUNNING
    val isIdle = timerState.status == TimerStatus.IDLE

    fun checkNotificationPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED

    var hasNotifPermission by remember { mutableStateOf(checkNotificationPermission()) }
    var dismissedNotifBanner by rememberSaveable { mutableStateOf(false) }

    // Re-check notification permission when returning from Android System Settings
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasNotifPermission = checkNotificationPermission()
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
        if (!granted) {
            dismissedNotifBanner = true
        }
    }

    val chromeAlpha by animateFloatAsState(
        targetValue = if (isRunning) 0.42f else 1f,
        animationSpec = tween(durationMillis = 280),
        label = "timer_chrome_alpha"
    )

    fun performTickHaptic() {
        if (settings.hapticEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    val (canDecreaseDuration, canIncreaseDuration, quickStep) = when (timerState.phase) {
        TimerPhase.FOCUS -> Triple(
            settings.focusMinutes > PomodoroSettings.MIN_FOCUS_MINUTES,
            settings.focusMinutes < PomodoroSettings.MAX_FOCUS_MINUTES,
            5
        )
        TimerPhase.SHORT_BREAK -> Triple(
            settings.shortBreakMinutes > PomodoroSettings.MIN_SHORT_BREAK_MINUTES,
            settings.shortBreakMinutes < PomodoroSettings.MAX_SHORT_BREAK_MINUTES,
            1
        )
        TimerPhase.LONG_BREAK -> Triple(
            settings.longBreakMinutes > PomodoroSettings.MIN_LONG_BREAK_MINUTES,
            settings.longBreakMinutes < PomodoroSettings.MAX_LONG_BREAK_MINUTES,
            5
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        val isWideLandscape = maxWidth > 620.dp && maxHeight < 520.dp
        val dialSize = (minOf(maxWidth - 24.dp, maxHeight - 250.dp)).coerceIn(220.dp, 324.dp)
        val landscapeDialSize = minOf(maxHeight - 96.dp, 260.dp).coerceAtLeast(180.dp)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Minimal Header: Phase selector (locked against accidental taps while running) + instant theme toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(chromeAlpha),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                PhaseSegmentedControl(
                    selectedPhase = timerState.phase,
                    enabled = !isRunning,
                    onSelectPhase = { phase ->
                        performTickHaptic()
                        onSelectPhase(phase)
                    }
                )

                IconButton(
                    onClick = {
                        performTickHaptic()
                        onToggleTheme()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("theme_toggle_button")
                ) {
                    Icon(
                        imageVector = if (settings.themeMode == AppThemeMode.DARK_GRAPHITE) {
                            Icons.Outlined.LightMode
                        } else {
                            Icons.Outlined.DarkMode
                        },
                        contentDescription = stringResource(R.string.cd_toggle_theme),
                        tint = colors.onSurfaceVariant
                    )
                }
            }

            // Non-intrusive Android 13+ notification permission prompt (only when needed & not running)
            AnimatedVisibility(
                visible = !hasNotifPermission && !dismissedNotifBanner && !isRunning,
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(180))
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.surfaceContainerLow,
                    border = BorderStroke(1.dp, colors.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.notif_permission_prompt),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(
                                        Manifest.permission.POST_NOTIFICATIONS
                                    )
                                }
                            },
                            modifier = Modifier.testTag("allow_notifications_button")
                        ) {
                            Text(
                                text = stringResource(R.string.notif_permission_action),
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.onSurface
                            )
                        }
                    }
                }
            }

            if (isWideLandscape) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    ChronographRing(
                        remainingMs = timerState.remainingMs,
                        progress = timerState.progress,
                        phase = timerState.phase,
                        status = timerState.status,
                        completedInCycle = timerState.completedFocusInCycle,
                        sessionsBeforeLongBreak = settings.sessionsBeforeLongBreak,
                        modifier = Modifier.size(landscapeDialSize)
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        TimerPrimaryControls(
                            status = timerState.status,
                            onToggleStartPause = {
                                performTickHaptic()
                                onToggleStartPause()
                            },
                            onReset = {
                                performTickHaptic()
                                onReset()
                            },
                            onSkipPhase = {
                                performTickHaptic()
                                onSkipPhase()
                            }
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.weight(1f))

                ChronographRing(
                    remainingMs = timerState.remainingMs,
                    progress = timerState.progress,
                    phase = timerState.phase,
                    status = timerState.status,
                    completedInCycle = timerState.completedFocusInCycle,
                    sessionsBeforeLongBreak = settings.sessionsBeforeLongBreak,
                    modifier = Modifier.size(dialSize)
                )

                // Quick duration stepper shown strictly while IDLE; vanishes cleanly while active
                Box(
                    modifier = Modifier
                        .height(52.dp)
                        .padding(top = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = isIdle,
                        enter = fadeIn(tween(200)),
                        exit = fadeOut(tween(150))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            QuickAdjustChip(
                                icon = Icons.Rounded.Remove,
                                label = "-${quickStep}m",
                                contentDesc = stringResource(R.string.cd_decrease_minutes),
                                enabled = canDecreaseDuration,
                                testTag = "quick_decrease_duration",
                                onClick = {
                                    performTickHaptic()
                                    onAdjustIdleMinutes(-quickStep)
                                }
                            )
                            QuickAdjustChip(
                                icon = Icons.Rounded.Add,
                                label = "+${quickStep}m",
                                contentDesc = stringResource(R.string.cd_increase_minutes),
                                enabled = canIncreaseDuration,
                                testTag = "quick_increase_duration",
                                onClick = {
                                    performTickHaptic()
                                    onAdjustIdleMinutes(quickStep)
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                TimerPrimaryControls(
                    status = timerState.status,
                    onToggleStartPause = {
                        performTickHaptic()
                        onToggleStartPause()
                    },
                    onReset = {
                        performTickHaptic()
                        onReset()
                    },
                    onSkipPhase = {
                        performTickHaptic()
                        onSkipPhase()
                    }
                )

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun PhaseSegmentedControl(
    selectedPhase: TimerPhase,
    enabled: Boolean,
    onSelectPhase: (TimerPhase) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val phases = listOf(
        TimerPhase.FOCUS to stringResource(R.string.phase_focus),
        TimerPhase.SHORT_BREAK to stringResource(R.string.phase_short_compact),
        TimerPhase.LONG_BREAK to stringResource(R.string.phase_long_compact)
    )

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            phases.forEach { (phase, label) ->
                val selected = phase == selectedPhase
                val bgColor = if (selected) colors.surfaceContainerHigh else colors.surfaceContainerLow
                val textColor = if (selected) colors.onSurface else colors.onSurfaceVariant

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(bgColor)
                        .clickable(enabled = enabled) { onSelectPhase(phase) }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("phase_tab_${phase.name.lowercase()}")
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = textColor,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickAdjustChip(
    icon: ImageVector,
    label: String,
    contentDesc: String,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant),
        modifier = Modifier
            .alpha(if (enabled) 1f else 0.4f)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(20.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDesc,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun TimerPrimaryControls(
    status: TimerStatus,
    onToggleStartPause: () -> Unit,
    onReset: () -> Unit,
    onSkipPhase: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val isRunning = status == TimerStatus.RUNNING
    val isIdle = status == TimerStatus.IDLE

    val primaryLabel = when (status) {
        TimerStatus.IDLE -> stringResource(R.string.action_start)
        TimerStatus.RUNNING -> stringResource(R.string.action_pause)
        TimerStatus.PAUSED -> stringResource(R.string.action_resume)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Reset button
        Surface(
            shape = CircleShape,
            color = colors.surfaceContainerLow,
            border = BorderStroke(1.dp, colors.outlineVariant),
            modifier = Modifier
                .size(52.dp)
                .alpha(if (isIdle) 0.45f else 1f)
        ) {
            IconButton(
                onClick = onReset,
                enabled = !isIdle,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("timer_reset_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.cd_reset_timer),
                    tint = colors.onSurface
                )
            }
        }

        // Primary Start / Pause / Resume pill
        Button(
            onClick = onToggleStartPause,
            shape = RoundedCornerShape(28.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isRunning) colors.surfaceContainerHigh else colors.primary,
                contentColor = if (isRunning) colors.onSurface else colors.onPrimary
            ),
            border = if (isRunning) BorderStroke(1.dp, colors.outline) else null,
            contentPadding = PaddingValues(horizontal = 32.dp, vertical = 16.dp),
            modifier = Modifier
                .height(56.dp)
                .widthIn(min = 164.dp)
                .testTag("timer_primary_action_button")
        ) {
            Icon(
                imageVector = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = primaryLabel,
                style = MaterialTheme.typography.titleMedium
            )
        }

        // Skip phase button
        Surface(
            shape = CircleShape,
            color = colors.surfaceContainerLow,
            border = BorderStroke(1.dp, colors.outlineVariant),
            modifier = Modifier.size(52.dp)
        ) {
            IconButton(
                onClick = onSkipPhase,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("timer_skip_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = stringResource(R.string.cd_skip_phase),
                    tint = colors.onSurface
                )
            }
        }
    }
}
