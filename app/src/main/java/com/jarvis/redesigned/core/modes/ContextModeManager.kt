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
            AssistantMode.STANDARD -> { preferences.updateAnimationQuality(AnimationQuality.ADAPTIVE); preferences.updateTtsAutoSpeak(true); "Personal Assistant mode active." }
            AssistantMode.DEVELOPER -> { preferences.updateTtsAutoSpeak(false); preferences.updateMultiAgent(true); "Developer Mode active: tuned for code generation, debugging, reviews & GitHub workflows." }
            AssistantMode.GAMING -> { preferences.updateAnimationQuality(AnimationQuality.BATTERY_SAVER); preferences.updateTtsAutoSpeak(false); "Gaming mode active: animation overhead minimized & TTS muted." }
            AssistantMode.STUDY -> { preferences.updateTtsAutoSpeak(false); nativeEngine.execute("volume mute"); "Study mode active: media muted & AI tuned for high-yield study clarity." }
            AssistantMode.DRIVING -> { preferences.updateTtsAutoSpeak(true); preferences.updateAnimationQuality(AnimationQuality.ADAPTIVE); "Driving mode active: hands-free TTS readback enabled." }
            AssistantMode.NIGHT -> { preferences.updateTheme(ThemeMode.AMOLED); preferences.updateTtsAutoSpeak(false); nativeEngine.execute("volume mute"); nativeEngine.execute("brightness 15%"); "Night mode active: pure Obsidian surface, muted audio & dim display." }
        }
    }
}
