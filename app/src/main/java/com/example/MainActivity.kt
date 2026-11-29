package com.example

import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.AppThemeMode
import com.example.domain.TimerStatus
import com.example.ui.ClockBlockApp
import com.example.ui.ClockBlockViewModel
import com.example.ui.theme.ClockBlockTheme

class MainActivity : ComponentActivity() {

    private val viewModel: ClockBlockViewModel by viewModels {
        ClockBlockViewModel.Factory((application as ClockBlockApplication).container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val timerState by viewModel.timerState.collectAsStateWithLifecycle()

            LaunchedEffect(settings.themeMode) {
                val style = when (settings.themeMode) {
                    AppThemeMode.DARK_GRAPHITE -> SystemBarStyle.dark(Color.TRANSPARENT)
                    AppThemeMode.LIGHT_PAPER -> SystemBarStyle.light(
                        scrim = Color.TRANSPARENT,
                        darkScrim = 0x40000000
                    )
                }
                enableEdgeToEdge(
                    statusBarStyle = style,
                    navigationBarStyle = style
                )
            }

            LaunchedEffect(settings.keepScreenOn, timerState.status) {
                val shouldKeepOn = settings.keepScreenOn && timerState.status == TimerStatus.RUNNING
                if (shouldKeepOn) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            ClockBlockTheme(themeMode = settings.themeMode) {
                ClockBlockApp(viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onReconcileOnForeground()
    }
}
