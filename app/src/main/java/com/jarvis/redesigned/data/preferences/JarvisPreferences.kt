package com.jarvis.redesigned.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.jarvisDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "jarvis_preferences"
)

enum class ThemeMode { AMOLED, DARK, LIGHT }
enum class AccentPreset { CYAN_ARC, EMERALD_PULSE, AMBER_STARK, VIOLET_NEURAL }
enum class AnimationQuality { ADAPTIVE, HIGH, BATTERY_SAVER }
enum class PreferredAiMode { AUTO_FREE_FIRST, NATIVE_ONLY, LOCAL_PREFERRED, CLOUD_PREFERRED }

data class JarvisSettings(
    val themeMode: ThemeMode = ThemeMode.AMOLED,
    val accentPreset: AccentPreset = AccentPreset.CYAN_ARC,
    val animationQuality: AnimationQuality = AnimationQuality.ADAPTIVE,
    val preferredAiMode: PreferredAiMode = PreferredAiMode.AUTO_FREE_FIRST,
    val selectedCloudProvider: String = "None (Free-First Native)",
    val selectedCloudModel: String = "gemini-2.5-flash",
    val selectedLocalModel: String = "Not Installed",
    val cloudEnabled: Boolean = false,
    val requireCloudConsent: Boolean = true,
    val trustedAutonomyEnabled: Boolean = true,
    val emergencyDisableActive: Boolean = false
)

@Singleton
class JarvisPreferences @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_PRESET = stringPreferencesKey("accent_preset")
        val ANIMATION_QUALITY = stringPreferencesKey("animation_quality")
        val PREFERRED_AI_MODE = stringPreferencesKey("preferred_ai_mode")
        val CLOUD_PROVIDER = stringPreferencesKey("cloud_provider")
        val CLOUD_MODEL = stringPreferencesKey("cloud_model")
        val LOCAL_MODEL = stringPreferencesKey("local_model")
        val CLOUD_ENABLED = booleanPreferencesKey("cloud_enabled")
        val REQUIRE_CLOUD_CONSENT = booleanPreferencesKey("require_cloud_consent")
        val TRUSTED_AUTONOMY = booleanPreferencesKey("trusted_autonomy")
        val EMERGENCY_DISABLE = booleanPreferencesKey("emergency_disable")
    }

    val settingsFlow: Flow<JarvisSettings> = context.jarvisDataStore.data.map { prefs ->
        JarvisSettings(
            themeMode = runCatching {
                ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.AMOLED.name)
            }.getOrDefault(ThemeMode.AMOLED),
            accentPreset = runCatching {
                AccentPreset.valueOf(prefs[Keys.ACCENT_PRESET] ?: AccentPreset.CYAN_ARC.name)
            }.getOrDefault(AccentPreset.CYAN_ARC),
            animationQuality = runCatching {
                AnimationQuality.valueOf(prefs[Keys.ANIMATION_QUALITY] ?: AnimationQuality.ADAPTIVE.name)
            }.getOrDefault(AnimationQuality.ADAPTIVE),
            preferredAiMode = runCatching {
                PreferredAiMode.valueOf(prefs[Keys.PREFERRED_AI_MODE] ?: PreferredAiMode.AUTO_FREE_FIRST.name)
            }.getOrDefault(PreferredAiMode.AUTO_FREE_FIRST),
            selectedCloudProvider = prefs[Keys.CLOUD_PROVIDER] ?: "None (Free-First Native)",
            selectedCloudModel = prefs[Keys.CLOUD_MODEL] ?: "gemini-2.5-flash",
            selectedLocalModel = prefs[Keys.LOCAL_MODEL] ?: "Not Installed",
            cloudEnabled = prefs[Keys.CLOUD_ENABLED] ?: false,
            requireCloudConsent = prefs[Keys.REQUIRE_CLOUD_CONSENT] ?: true,
            trustedAutonomyEnabled = prefs[Keys.TRUSTED_AUTONOMY] ?: true,
            emergencyDisableActive = prefs[Keys.EMERGENCY_DISABLE] ?: false
        )
    }

    suspend fun updateTheme(mode: ThemeMode) {
        context.jarvisDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun updateAccent(preset: AccentPreset) {
        context.jarvisDataStore.edit { it[Keys.ACCENT_PRESET] = preset.name }
    }

    suspend fun updateAnimationQuality(quality: AnimationQuality) {
        context.jarvisDataStore.edit { it[Keys.ANIMATION_QUALITY] = quality.name }
    }

    suspend fun updatePreferredAiMode(mode: PreferredAiMode) {
        context.jarvisDataStore.edit { it[Keys.PREFERRED_AI_MODE] = mode.name }
    }

    suspend fun updateCloudConfig(provider: String, model: String, enabled: Boolean) {
        context.jarvisDataStore.edit {
            it[Keys.CLOUD_PROVIDER] = provider
            it[Keys.CLOUD_MODEL] = model
            it[Keys.CLOUD_ENABLED] = enabled
        }
    }

    suspend fun updateTrustedAutonomy(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.TRUSTED_AUTONOMY] = enabled }
    }

    suspend fun setEmergencyDisable(active: Boolean) {
        context.jarvisDataStore.edit { it[Keys.EMERGENCY_DISABLE] = active }
    }
}
