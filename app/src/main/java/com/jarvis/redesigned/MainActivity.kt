package com.jarvis.redesigned

import android.app.Activity
import android.content.ComponentCallbacks2
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.jarvis.redesigned.core.ai.LocalLlmProvider
import com.jarvis.redesigned.core.overlay.JarvisOverlayService
import com.jarvis.redesigned.data.preferences.ThemeMode
import com.jarvis.redesigned.ui.navigation.JarvisAppShell
import com.jarvis.redesigned.ui.theme.JarvisTheme
import com.jarvis.redesigned.ui.viewmodel.JarvisViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject
    lateinit var localLlmProvider: LocalLlmProvider

    private val incomingOverlayCommand = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        captureOverlayCommand(intent)

        setContent {
            val viewModel: JarvisViewModel = hiltViewModel()
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val pendingOverlayCmd by incomingOverlayCommand.collectAsStateWithLifecycle()

            LaunchedEffect(pendingOverlayCmd) {
                val cmd = pendingOverlayCmd
                if (!cmd.isNullOrBlank()) {
                    incomingOverlayCommand.value = null
                    viewModel.submitCommand(cmd)
                }
            }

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
                accentPreset = state.settings.accentPreset,
                customAccentHex = state.settings.customAccentHex
            ) {
                JarvisAppShell(
                    state = state,
                    viewModel = viewModel,
                    hostActivity = this
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureOverlayCommand(intent)
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            lifecycleScope.launch {
                localLlmProvider.unloadModel()
            }
        }
    }

    private fun captureOverlayCommand(intent: Intent?) {
        val cmd = intent?.getStringExtra(JarvisOverlayService.EXTRA_QUICK_COMMAND)
        if (!cmd.isNullOrBlank()) {
            incomingOverlayCommand.value = cmd
            intent.removeExtra(JarvisOverlayService.EXTRA_QUICK_COMMAND)
        }
    }
}
