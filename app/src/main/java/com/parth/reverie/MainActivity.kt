package com.parth.reverie

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.parth.reverie.core.designsystem.components.LoadingState
import com.parth.reverie.core.designsystem.theme.ReverieTheme
import com.parth.reverie.core.designsystem.theme.shouldUseDarkTheme
import com.parth.reverie.core.navigation.ReverieApp
import com.parth.reverie.domain.models.ThemeMode
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val mainViewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ),
        )

        setContent {
            val uiState by mainViewModel.uiState.collectAsStateWithLifecycle()
            val themeMode = when (val state = uiState) {
                is MainUiState.Ready -> state.themeMode
                MainUiState.Loading -> ThemeMode.WARM_LIGHT
            }

            val useDark = shouldUseDarkTheme(themeMode)
            LaunchedEffect(useDark) {
                val barStyle = if (useDark) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT,
                    )
                }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
            }

            ReverieTheme(themeMode = themeMode) {
                when (val state = uiState) {
                    MainUiState.Loading -> LoadingState()
                    is MainUiState.Ready -> ReverieApp(
                        isAuthenticated = state.isAuthenticated,
                        onboardingCompleted = state.onboardingCompleted,
                        notificationPermissionPrompted = state.notificationPermissionPrompted,
                        isRestoringAccountData = state.isRestoringAccountData,
                        onNotificationPermissionResult = mainViewModel::enableNotificationsIfGranted,
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        mainViewModel.recordForegroundSession()
    }
}
