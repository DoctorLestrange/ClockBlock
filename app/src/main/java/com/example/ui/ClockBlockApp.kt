package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.FocusSessionRecord
import com.example.domain.FocusStatsSummary
import com.example.domain.PomodoroSettings
import com.example.domain.TimerState
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StatisticsScreen
import com.example.ui.screens.TimerScreen
import kotlinx.coroutines.launch

private data class NavDestination(
    val tab: ClockBlockTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val ClockBlockDestinations = listOf(
    NavDestination(
        tab = ClockBlockTab.TIMER,
        labelRes = R.string.nav_timer,
        selectedIcon = Icons.Filled.Timer,
        unselectedIcon = Icons.Outlined.Timer,
        testTag = "nav_tab_timer"
    ),
    NavDestination(
        tab = ClockBlockTab.STATISTICS,
        labelRes = R.string.nav_statistics,
        selectedIcon = Icons.Filled.BarChart,
        unselectedIcon = Icons.Outlined.BarChart,
        testTag = "nav_tab_statistics"
    ),
    NavDestination(
        tab = ClockBlockTab.SETTINGS,
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Filled.Tune,
        unselectedIcon = Icons.Outlined.Tune,
        testTag = "nav_tab_settings"
    )
)

@Composable
fun ClockBlockApp(viewModel: ClockBlockViewModel) {
    val context = LocalContext.current
    val timerState by viewModel.timerState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    var currentTab by rememberSaveable { mutableStateOf(ClockBlockTab.TIMER) }
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    // Refresh statistics clock anchor whenever user opens Statistics tab (handles overnight midnight rollover)
    LaunchedEffect(currentTab) {
        if (currentTab == ClockBlockTab.STATISTICS) {
            viewModel.onRefreshClock()
        }
    }

    // Return to Timer tab on system back when viewing Statistics or Settings
    BackHandler(enabled = currentTab != ClockBlockTab.TIMER) {
        currentTab = ClockBlockTab.TIMER
    }

    val handleDeleteSession: (FocusSessionRecord) -> Unit = { record ->
        viewModel.onDeleteSession(record.id)
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = context.getString(R.string.session_removed_snackbar),
                actionLabel = context.getString(R.string.action_undo),
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.onRestoreSession(record)
            }
        }
    }

    val colors = MaterialTheme.colorScheme
    val snackbarHost: @Composable () -> Unit = {
        SnackbarHost(hostState = snackbarHostState) { data ->
            Snackbar(
                snackbarData = data,
                containerColor = colors.surfaceContainerHigh,
                contentColor = colors.onSurface,
                actionColor = colors.secondary
            )
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        if (useNavigationRail) {
            Scaffold(
                containerColor = colors.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = snackbarHost
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavigationRail(
                        containerColor = colors.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.weight(1f))
                        ClockBlockDestinations.forEach { dest ->
                            val selected = currentTab == dest.tab
                            val label = stringResource(dest.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = dest.tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = colors.onSurface,
                                    selectedTextColor = colors.onSurface,
                                    indicatorColor = colors.surfaceContainerHigh,
                                    unselectedIconColor = colors.onSurfaceVariant,
                                    unselectedTextColor = colors.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }

                    VerticalDivider(color = colors.outlineVariant)

                    Box(modifier = Modifier.weight(1f)) {
                        ClockBlockTabContent(
                            currentTab = currentTab,
                            timerState = timerState,
                            settings = settings,
                            stats = stats,
                            viewModel = viewModel,
                            onDeleteSession = handleDeleteSession
                        )
                    }
                }
            }
        } else {
            Scaffold(
                containerColor = colors.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = snackbarHost,
                bottomBar = {
                    Column {
                        HorizontalDivider(color = colors.outlineVariant)
                        NavigationBar(
                            containerColor = colors.surface,
                            tonalElevation = 0.dp
                        ) {
                            ClockBlockDestinations.forEach { dest ->
                                val selected = currentTab == dest.tab
                                val label = stringResource(dest.labelRes)
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = dest.tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = colors.onSurface,
                                        selectedTextColor = colors.onSurface,
                                        indicatorColor = colors.surfaceContainerHigh,
                                        unselectedIconColor = colors.onSurfaceVariant,
                                        unselectedTextColor = colors.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    ClockBlockTabContent(
                        currentTab = currentTab,
                        timerState = timerState,
                        settings = settings,
                        stats = stats,
                        viewModel = viewModel,
                        onDeleteSession = handleDeleteSession
                    )
                }
            }
        }
    }
}

@Composable
private fun ClockBlockTabContent(
    currentTab: ClockBlockTab,
    timerState: TimerState,
    settings: PomodoroSettings,
    stats: FocusStatsSummary,
    viewModel: ClockBlockViewModel,
    onDeleteSession: (FocusSessionRecord) -> Unit
) {
    when (currentTab) {
        ClockBlockTab.TIMER -> TimerScreen(
            timerState = timerState,
            settings = settings,
            onToggleStartPause = viewModel::onToggleStartPause,
            onReset = viewModel::onReset,
            onSkipPhase = viewModel::onSkipPhase,
            onSelectPhase = viewModel::onSelectPhase,
            onAdjustIdleMinutes = viewModel::onAdjustIdleMinutes,
            onToggleTheme = viewModel::onToggleTheme
        )
        ClockBlockTab.STATISTICS -> StatisticsScreen(
            stats = stats,
            onDeleteSession = onDeleteSession
        )
        ClockBlockTab.SETTINGS -> SettingsScreen(
            settings = settings,
            onSelectTheme = viewModel::onSelectTheme,
            onApplyPreset = viewModel::onApplyPreset,
            onUpdateSettings = viewModel::onUpdateSettings,
            onClearHistory = viewModel::onClearHistory
        )
    }
}
