package com.jarvis.redesigned.core.modes

import com.jarvis.redesigned.core.engine.NativeCommandEngine
import com.jarvis.redesigned.data.preferences.AnimationQuality
import com.jarvis.redesigned.data.preferences.AssistantMode
import com.jarvis.redesigned.data.preferences.JarvisPreferences
import com.jarvis.redesigned.data.preferences.ThemeMode
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ContextModeManager @Inject constructor(
    private val preferences: JarvisPreferences,
    private val nativeEngine: NativeCommandEngine
) {
    suspend fun applyMode(mode: AssistantMode): String {
        preferences.updateAssistantMode(mode)
        return when (mode) {
            AssistantMode.STANDARD -> {
                preferences.updateAnimationQuality(AnimationQuality.ADAPTIVE)
                preferences.updateTtsAutoSpeak(true)
                "Standard mode active. Adaptive animations and balanced voice replies restored."
            }
            AssistantMode.GAMING -> {
                preferences.updateAnimationQuality(AnimationQuality.BATTERY_SAVER)
                preferences.updateTtsAutoSpeak(false)
                "Gaming mode active: animation overhead minimized for max FPS/RAM and auto-TTS muted."
            }
            AssistantMode.STUDY -> {
                preferences.updateTtsAutoSpeak(false)
                nativeEngine.execute("volume mute")
                "Study mode active: media muted, voice auto-readoff paused, and AI tuned for concise high-yield study help."
            }
            AssistantMode.DRIVING -> {
                preferences.updateTtsAutoSpeak(true)
                preferences.updateAnimationQuality(AnimationQuality.ADAPTIVE)
                "Driving mode active: hands-free TTS voice readback enabled and AI replies locked to brief spoken summaries."
            }
            AssistantMode.NIGHT -> {
                preferences.updateTheme(ThemeMode.AMOLED)
                preferences.updateTtsAutoSpeak(false)
                nativeEngine.execute("volume mute")
                nativeEngine.execute("brightness 15%")
                "Night mode active: AMOLED true-black surface enabled, media muted, and low brightness requested."
            }
        }
    }
}
