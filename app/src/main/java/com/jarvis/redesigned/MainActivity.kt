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

    @Inject lateinit var localLlmProvider: LocalLlmProvider

    private val incomingExternalCommand = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        captureExternalIntent(intent)

        setContent {
            val viewModel: JarvisViewModel = hiltViewModel()
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val pendingCmd by incomingExternalCommand.collectAsStateWithLifecycle()

            LaunchedEffect(pendingCmd) {
                val cmd = pendingCmd
                if (!cmd.isNullOrBlank()) {
                    incomingExternalCommand.value = null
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
                JarvisAppShell(state = state, viewModel = viewModel, hostActivity = this)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureExternalIntent(intent)
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            lifecycleScope.launch { localLlmProvider.unloadModel() }
        }
    }

    private fun captureExternalIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_SEND -> {
                val shared = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
                if (shared.isNotEmpty()) {
                    incomingExternalCommand.value = if (shared.startsWith("http://") || shared.startsWith("https://")) {
                        "analyze website $shared"
                    } else {
                        "Summarize or help with this shared text:\n$shared"
                    }
                }
            }
            Intent.ACTION_PROCESS_TEXT -> {
                val selected = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()?.trim().orEmpty()
                if (selected.isNotEmpty()) {
                    incomingExternalCommand.value = "Explain or assist with this selected text:\n$selected"
                }
            }
            Intent.ACTION_VIEW -> {
                val uri = intent.data
                if (uri != null && uri.scheme == "jarvis") {
                    val q = uri.getQueryParameter("q") ?: uri.getQueryParameter("cmd")
                    if (!q.isNullOrBlank()) incomingExternalCommand.value = q.trim()
                }
            }
            else -> {
                val overlayCmd = intent.getStringExtra(JarvisOverlayService.EXTRA_QUICK_COMMAND)
                if (!overlayCmd.isNullOrBlank()) {
                    incomingExternalCommand.value = overlayCmd
                    intent.removeExtra(JarvisOverlayService.EXTRA_QUICK_COMMAND)
                }
            }
        }
    }
}
