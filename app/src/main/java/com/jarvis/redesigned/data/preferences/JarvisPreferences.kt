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
enum class CloudProviderType { GEMINI, OPENAI_COMPATIBLE }

data class JarvisSettings(
    val themeMode: ThemeMode = ThemeMode.AMOLED,
    val accentPreset: AccentPreset = AccentPreset.CYAN_ARC,
    val animationQuality: AnimationQuality = AnimationQuality.ADAPTIVE,
    val preferredAiMode: PreferredAiMode = PreferredAiMode.AUTO_FREE_FIRST,
    val selectedCloudProvider: String = "Gemini Free-Tier",
    val selectedCloudModel: String = "gemini-2.5-flash",
    val selectedLocalModel: String = "Not Installed",
    val cloudEnabled: Boolean = false,
    val requireCloudConsent: Boolean = true,
    val trustedAutonomyEnabled: Boolean = true,
    val emergencyDisableActive: Boolean = false,
    // Phase 2 AI, Voice & Language Configuration
    val cloudProviderType: CloudProviderType = CloudProviderType.GEMINI,
    val geminiApiKey: String = "",
    val customProviderName: String = "Custom OpenAI-Compatible",
    val customBaseUrl: String = "https://api.groq.com/openai/v1",
    val customApiKey: String = "",
    val customModelId: String = "llama-3.1-8b-instant",
    val customProviderFreeTier: Boolean = true,
    val selectedLocalModelPath: String = "",
    val languageCode: String = "AUTO",
    val ttsAutoSpeak: Boolean = true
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

        val CLOUD_PROVIDER_TYPE = stringPreferencesKey("cloud_provider_type")
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val CUSTOM_PROVIDER_NAME = stringPreferencesKey("custom_provider_name")
        val CUSTOM_BASE_URL = stringPreferencesKey("custom_base_url")
        val CUSTOM_API_KEY = stringPreferencesKey("custom_api_key")
        val CUSTOM_MODEL_ID = stringPreferencesKey("custom_model_id")
        val CUSTOM_PROVIDER_FREE_TIER = booleanPreferencesKey("custom_provider_free_tier")
        val LOCAL_MODEL_PATH = stringPreferencesKey("local_model_path")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val TTS_AUTO_SPEAK = booleanPreferencesKey("tts_auto_speak")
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
            selectedCloudProvider = prefs[Keys.CLOUD_PROVIDER] ?: "Gemini Free-Tier",
            selectedCloudModel = prefs[Keys.CLOUD_MODEL] ?: "gemini-2.5-flash",
            selectedLocalModel = prefs[Keys.LOCAL_MODEL] ?: "Not Installed",
            cloudEnabled = prefs[Keys.CLOUD_ENABLED] ?: false,
            requireCloudConsent = prefs[Keys.REQUIRE_CLOUD_CONSENT] ?: true,
            trustedAutonomyEnabled = prefs[Keys.TRUSTED_AUTONOMY] ?: true,
            emergencyDisableActive = prefs[Keys.EMERGENCY_DISABLE] ?: false,
            cloudProviderType = runCatching {
                CloudProviderType.valueOf(prefs[Keys.CLOUD_PROVIDER_TYPE] ?: CloudProviderType.GEMINI.name)
            }.getOrDefault(CloudProviderType.GEMINI),
            geminiApiKey = prefs[Keys.GEMINI_API_KEY] ?: "",
            customProviderName = prefs[Keys.CUSTOM_PROVIDER_NAME] ?: "Custom OpenAI-Compatible",
            customBaseUrl = prefs[Keys.CUSTOM_BASE_URL] ?: "https://api.groq.com/openai/v1",
            customApiKey = prefs[Keys.CUSTOM_API_KEY] ?: "",
            customModelId = prefs[Keys.CUSTOM_MODEL_ID] ?: "llama-3.1-8b-instant",
            customProviderFreeTier = prefs[Keys.CUSTOM_PROVIDER_FREE_TIER] ?: true,
            selectedLocalModelPath = prefs[Keys.LOCAL_MODEL_PATH] ?: "",
            languageCode = prefs[Keys.LANGUAGE_CODE] ?: "AUTO",
            ttsAutoSpeak = prefs[Keys.TTS_AUTO_SPEAK] ?: true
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

    suspend fun updateCloudProviderType(type: CloudProviderType) {
        context.jarvisDataStore.edit {
            it[Keys.CLOUD_PROVIDER_TYPE] = type.name
            it[Keys.CLOUD_PROVIDER] = when (type) {
                CloudProviderType.GEMINI -> "Gemini Free-Tier"
                CloudProviderType.OPENAI_COMPATIBLE -> it[Keys.CUSTOM_PROVIDER_NAME] ?: "Custom OpenAI-Compatible"
            }
        }
    }

    suspend fun updateGeminiCredentials(apiKey: String, model: String) {
        context.jarvisDataStore.edit {
            it[Keys.GEMINI_API_KEY] = apiKey.trim()
            it[Keys.CLOUD_MODEL] = model.trim().ifEmpty { "gemini-2.5-flash" }
        }
    }

    suspend fun updateCustomProvider(
        name: String,
        baseUrl: String,
        apiKey: String,
        modelId: String,
        isFreeTier: Boolean
    ) {
        context.jarvisDataStore.edit {
            val cleanName = name.trim().ifEmpty { "Custom OpenAI-Compatible" }
            it[Keys.CUSTOM_PROVIDER_NAME] = cleanName
            it[Keys.CUSTOM_BASE_URL] = baseUrl.trim().trimEnd('/')
            it[Keys.CUSTOM_API_KEY] = apiKey.trim()
            it[Keys.CUSTOM_MODEL_ID] = modelId.trim()
            it[Keys.CUSTOM_PROVIDER_FREE_TIER] = isFreeTier
            if (it[Keys.CLOUD_PROVIDER_TYPE] == CloudProviderType.OPENAI_COMPATIBLE.name) {
                it[Keys.CLOUD_PROVIDER] = cleanName
            }
        }
    }

    suspend fun updateRequireCloudConsent(require: Boolean) {
        context.jarvisDataStore.edit { it[Keys.REQUIRE_CLOUD_CONSENT] = require }
    }

    suspend fun updateLocalModel(name: String, path: String) {
        context.jarvisDataStore.edit {
            it[Keys.LOCAL_MODEL] = name.ifEmpty { "Not Installed" }
            it[Keys.LOCAL_MODEL_PATH] = path
        }
    }

    suspend fun updateLanguageCode(code: String) {
        context.jarvisDataStore.edit { it[Keys.LANGUAGE_CODE] = code }
    }

    suspend fun updateTtsAutoSpeak(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.TTS_AUTO_SPEAK] = enabled }
    }

    suspend fun updateTrustedAutonomy(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.TRUSTED_AUTONOMY] = enabled }
    }

    suspend fun setEmergencyDisable(active: Boolean) {
        context.jarvisDataStore.edit { it[Keys.EMERGENCY_DISABLE] = active }
    }
}
