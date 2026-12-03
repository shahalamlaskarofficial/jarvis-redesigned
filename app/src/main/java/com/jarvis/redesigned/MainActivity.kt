package com.jarvis.redesigned

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jarvis.redesigned.data.preferences.ThemeMode
import com.jarvis.redesigned.ui.navigation.JarvisAppShell
import com.jarvis.redesigned.ui.theme.JarvisTheme
import com.jarvis.redesigned.ui.viewmodel.JarvisViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val viewModel: JarvisViewModel = hiltViewModel()
            val state by viewModel.uiState.collectAsStateWithLifecycle()

            val view = LocalView.current
            if (!view.isInEditMode) {
                SideEffect {
                    val window = (view.context as? Activity)?.window ?: return@SideEffect
                    val isLight = state.settings.themeMode == ThemeMode.LIGHT
                    val controller = WindowCompat.getInsetsController(window, view)
                    controller.isAppearanceLightStatusBars = isLight
                    controller.isAppearanceLightNavigationBars = isLight
                }
            }

            JarvisTheme(
                themeMode = state.settings.themeMode,
                accentPreset = state.settings.accentPreset
            ) {
                JarvisAppShell(state = state, viewModel = viewModel)
            }
        }
    }
}
