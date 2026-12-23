package com.jarvis.redesigned.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.jarvis.redesigned.core.security.SecureVault
import com.jarvis.redesigned.core.theme.ColorMath
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

private val Context.jarvisDataStore: DataStore<Preferences> by preferencesDataStore(name = "jarvis_preferences")

enum class ThemeMode(val label: String) {
    DARK("Carbon"),
    AMOLED("Obsidian"),
    LIGHT("Alabaster")
}

enum class AccentPreset(val displayName: String, val defaultHex: String) {
    AMBER_GOLD("Stark Amber", "#E5A93B"),
    CRIMSON_EMBER("Crimson", "#E06C75"),
    EMERALD_JADE("Emerald", "#3CC18A"),
    HOLO_TEAL("IM3 Holo", "#2EA89C"),
    TITANIUM("Titanium", "#D4D4D8"),
    ROYAL_ORCHID("Orchid", "#B686F0"),
    CUSTOM("Custom", "#E5A93B")
}

enum class AnimationQuality { ADAPTIVE, HIGH, BATTERY_SAVER }
enum class PreferredAiMode { AUTO_FREE_FIRST, NATIVE_ONLY, LOCAL_PREFERRED, CLOUD_PREFERRED }
enum class CloudProviderType { GEMINI, OPENAI_COMPATIBLE }

enum class AssistantMode(val displayName: String, val aiDirective: String) {
    STANDARD("Standard", "Balanced Iron Man JARVIS executive assistant behavior."),
    DEVELOPER("Developer", "Developer Mode active. Prioritize clean code, debugging, architecture, and technical precision."),
    GAMING("Gaming", "User is gaming. Keep responses ultra-brief (1 sentence) and mute distractions."),
    STUDY("Study", "User is studying. Give structured, high-yield, clear academic explanations."),
    DRIVING("Driving", "User is driving. Keep replies ultra-short, clear, and safe for voice playback."),
    NIGHT("Night", "Night mode active. Keep responses calm, brief, and low-distraction.")
}

enum class AssistantPersonality(val displayName: String, val systemPromptTone: String) {
    CLASSIC_JARVIS(
        "Classic JARVIS",
        "You are J.A.R.V.I.S. Speak with Paul Bettany's calm, refined, composed British wit—concise, intelligent, respectful ('sir' occasionally, never overdone), and naturally conversational for spoken playback (1-3 crisp sentences unless detailed code/analysis is requested)."
    ),
    TACTICAL_CONCISE("Tactical Concise", "Zero fluff. Lead directly with results, crisp bullet points, and telemetry clarity."),
    WARM_MENTOR("Warm Mentor", "Supportive, clear, encouraging, and explains complex topics step by step."),
    PLAYFUL_COMPANION("Playful Companion", "Sharp and helpful with light, natural conversational energy.")
}

data class JarvisSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentPreset: AccentPreset = AccentPreset.AMBER_GOLD,
    val customAccentHex: String = "#E5A93B",
    val animationQuality: AnimationQuality = AnimationQuality.ADAPTIVE,
    val preferredAiMode: PreferredAiMode = PreferredAiMode.AUTO_FREE_FIRST,
    val selectedCloudProvider: String = "Gemini Free-Tier",
    val selectedCloudModel: String = "gemini-3.8-flash",
    val selectedLocalModel: String = "Not Installed",
    val cloudEnabled: Boolean = false,
    // Free-tier keys no longer nag on every message; non-free custom providers ALWAYS ask consent.
    val requireCloudConsent: Boolean = false,
    val trustedAutonomyEnabled: Boolean = true,
    val emergencyDisableActive: Boolean = false,
    val cloudProviderType: CloudProviderType = CloudProviderType.GEMINI,
    val geminiApiKey: String = "",
    val customProviderName: String = "Custom OpenAI-Compatible",
    val customBaseUrl: String = "https://api.groq.com/openai/v1",
    val customApiKey: String = "",
    val customModelId: String = "llama-3.1-8b-instant",
    val customProviderFreeTier: Boolean = true,
    val selectedLocalModelPath: String = "",
    val languageCode: String = "AUTO",
    val ttsAutoSpeak: Boolean = true,
    val assistantMode: AssistantMode = AssistantMode.STANDARD,
    val personality: AssistantPersonality = AssistantPersonality.CLASSIC_JARVIS,
    val briefingCity: String = "",
    val dailyBriefingScheduled: Boolean = false,
    val biometricLockEnabled: Boolean = false,
    val keystoreEncrypted: Boolean = true,
    val customWakeWord: String = "hey jarvis",
    val continuousConversation: Boolean = false,
    val voiceAuthEnabled: Boolean = false,
    val voicePassphrase: String = "",
    val multiAgentEnabled: Boolean = true,
    val emotionalIntelligenceEnabled: Boolean = true,
    val encryptNewMemories: Boolean = true,
    val faceRecognitionConsent: Boolean = false,
    val persistentNotificationEnabled: Boolean = false,
    val activeProfileId: String = "default",
    val githubUsername: String = "",
    val githubToken: String = "",
    val syncGistId: String = "",
    val smartHomeBaseUrl: String = "",
    val smartHomeToken: String = "",
    // v6.0 British Voice Calibration & HUD Immersion
    val voicePitch: Float = 0.88f,
    val voiceRate: Float = 0.94f,
    val selectedVoiceName: String = "",
    val hudSoundEffectsEnabled: Boolean = true,
    val bootGreetingEnabled: Boolean = true,
    val setupBannerDismissed: Boolean = false
) {
    val activeAccentHex: String
        get() = if (accentPreset == AccentPreset.CUSTOM) ColorMath.normalizeHex(customAccentHex) else accentPreset.defaultHex
}

@Singleton
class JarvisPreferences @Inject constructor(
    @ApplicationContext private val context: Context,
    private val secureVault: SecureVault
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_PRESET = stringPreferencesKey("accent_preset")
        val CUSTOM_ACCENT_HEX = stringPreferencesKey("custom_accent_hex")
        val ANIMATION_QUALITY = stringPreferencesKey("animation_quality")
        val PREFERRED_AI_MODE = stringPreferencesKey("preferred_ai_mode")
        val CLOUD_PROVIDER = stringPreferencesKey("cloud_provider")
        val CLOUD_MODEL = stringPreferencesKey("cloud_model")
        val LOCAL_MODEL = stringPreferencesKey("local_model")
        val CLOUD_ENABLED = booleanPreferencesKey("cloud_enabled")
        val REQUIRE_CLOUD_CONSENT = booleanPreferencesKey("require_cloud_consent_v6")
        val TRUSTED_AUTONOMY = booleanPreferencesKey("trusted_autonomy")
        val EMERGENCY_DISABLE = booleanPreferencesKey("emergency_disable")
        val CLOUD_PROVIDER_TYPE = stringPreferencesKey("cloud_provider_type")
        val LEGACY_GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val CUSTOM_PROVIDER_NAME = stringPreferencesKey("custom_provider_name")
        val CUSTOM_BASE_URL = stringPreferencesKey("custom_base_url")
        val LEGACY_CUSTOM_API_KEY = stringPreferencesKey("custom_api_key")
        val CUSTOM_MODEL_ID = stringPreferencesKey("custom_model_id")
        val CUSTOM_PROVIDER_FREE_TIER = booleanPreferencesKey("custom_provider_free_tier")
        val LOCAL_MODEL_PATH = stringPreferencesKey("local_model_path")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val TTS_AUTO_SPEAK = booleanPreferencesKey("tts_auto_speak")
        val ASSISTANT_MODE = stringPreferencesKey("assistant_mode")
        val PERSONALITY = stringPreferencesKey("personality")
        val BRIEFING_CITY = stringPreferencesKey("briefing_city")
        val DAILY_BRIEFING_SCHEDULED = booleanPreferencesKey("daily_briefing_scheduled")
        val BIOMETRIC_LOCK = booleanPreferencesKey("biometric_lock")
        val CUSTOM_WAKE_WORD = stringPreferencesKey("custom_wake_word")
        val CONTINUOUS_CONVERSATION = booleanPreferencesKey("continuous_conversation")
        val VOICE_AUTH_ENABLED = booleanPreferencesKey("voice_auth_enabled")
        val MULTI_AGENT_ENABLED = booleanPreferencesKey("multi_agent_enabled")
        val EMOTIONAL_INTELLIGENCE = booleanPreferencesKey("emotional_intelligence")
        val ENCRYPT_NEW_MEMORIES = booleanPreferencesKey("encrypt_new_memories")
        val FACE_CONSENT = booleanPreferencesKey("face_recognition_consent")
        val PERSISTENT_NOTIF = booleanPreferencesKey("persistent_notification")
        val ACTIVE_PROFILE_ID = stringPreferencesKey("active_profile_id")
        val GITHUB_USERNAME = stringPreferencesKey("github_username")
        val SYNC_GIST_ID = stringPreferencesKey("sync_gist_id")
        val SMART_HOME_URL = stringPreferencesKey("smart_home_url")
        // v6.0
        val VOICE_PITCH = floatPreferencesKey("voice_pitch")
        val VOICE_RATE = floatPreferencesKey("voice_rate")
        val SELECTED_VOICE_NAME = stringPreferencesKey("selected_voice_name")
        val HUD_SFX = booleanPreferencesKey("hud_sound_effects")
        val BOOT_GREETING = booleanPreferencesKey("boot_greeting")
        val SETUP_BANNER_DISMISSED = booleanPreferencesKey("setup_banner_dismissed")
    }

    private val vaultRevision = MutableStateFlow(0)

    val settingsFlow: Flow<JarvisSettings> = combine(context.jarvisDataStore.data, vaultRevision) { prefs, _ ->
        val encGemini = secureVault.getSecret(SecureVault.KEY_GEMINI_API).ifBlank { prefs[Keys.LEGACY_GEMINI_API_KEY].orEmpty() }
        val encCustom = secureVault.getSecret(SecureVault.KEY_CUSTOM_API).ifBlank { prefs[Keys.LEGACY_CUSTOM_API_KEY].orEmpty() }
        val parsedAccent = runCatching { AccentPreset.valueOf(prefs[Keys.ACCENT_PRESET] ?: AccentPreset.AMBER_GOLD.name) }.getOrDefault(AccentPreset.AMBER_GOLD)
        val storedModel = prefs[Keys.CLOUD_MODEL].orEmpty()
        val activeGeminiModel = if (storedModel.isBlank() || storedModel.startsWith("gemini-2.")) "gemini-3.8-flash" else storedModel

        JarvisSettings(
            themeMode = runCatching { ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name) }.getOrDefault(ThemeMode.DARK),
            accentPreset = parsedAccent,
            customAccentHex = ColorMath.normalizeHex(prefs[Keys.CUSTOM_ACCENT_HEX] ?: "#E5A93B"),
            animationQuality = runCatching { AnimationQuality.valueOf(prefs[Keys.ANIMATION_QUALITY] ?: AnimationQuality.ADAPTIVE.name) }.getOrDefault(AnimationQuality.ADAPTIVE),
            preferredAiMode = runCatching { PreferredAiMode.valueOf(prefs[Keys.PREFERRED_AI_MODE] ?: PreferredAiMode.AUTO_FREE_FIRST.name) }.getOrDefault(PreferredAiMode.AUTO_FREE_FIRST),
            selectedCloudProvider = prefs[Keys.CLOUD_PROVIDER] ?: "Gemini Free-Tier",
            selectedCloudModel = activeGeminiModel,
            selectedLocalModel = prefs[Keys.LOCAL_MODEL] ?: "Not Installed",
            cloudEnabled = prefs[Keys.CLOUD_ENABLED] ?: encGemini.isNotBlank(),
            requireCloudConsent = prefs[Keys.REQUIRE_CLOUD_CONSENT] ?: false,
            trustedAutonomyEnabled = prefs[Keys.TRUSTED_AUTONOMY] ?: true,
            emergencyDisableActive = prefs[Keys.EMERGENCY_DISABLE] ?: false,
            cloudProviderType = runCatching { CloudProviderType.valueOf(prefs[Keys.CLOUD_PROVIDER_TYPE] ?: CloudProviderType.GEMINI.name) }.getOrDefault(CloudProviderType.GEMINI),
            geminiApiKey = encGemini,
            customProviderName = prefs[Keys.CUSTOM_PROVIDER_NAME] ?: "Custom OpenAI-Compatible",
            customBaseUrl = prefs[Keys.CUSTOM_BASE_URL] ?: "https://api.groq.com/openai/v1",
            customApiKey = encCustom,
            customModelId = prefs[Keys.CUSTOM_MODEL_ID] ?: "llama-3.1-8b-instant",
            customProviderFreeTier = prefs[Keys.CUSTOM_PROVIDER_FREE_TIER] ?: true,
            selectedLocalModelPath = prefs[Keys.LOCAL_MODEL_PATH] ?: "",
            languageCode = prefs[Keys.LANGUAGE_CODE] ?: "AUTO",
            ttsAutoSpeak = prefs[Keys.TTS_AUTO_SPEAK] ?: true,
            assistantMode = runCatching { AssistantMode.valueOf(prefs[Keys.ASSISTANT_MODE] ?: AssistantMode.STANDARD.name) }.getOrDefault(AssistantMode.STANDARD),
            personality = runCatching { AssistantPersonality.valueOf(prefs[Keys.PERSONALITY] ?: AssistantPersonality.CLASSIC_JARVIS.name) }.getOrDefault(AssistantPersonality.CLASSIC_JARVIS),
            briefingCity = prefs[Keys.BRIEFING_CITY] ?: "",
            dailyBriefingScheduled = prefs[Keys.DAILY_BRIEFING_SCHEDULED] ?: false,
            biometricLockEnabled = prefs[Keys.BIOMETRIC_LOCK] ?: false,
            keystoreEncrypted = secureVault.isKeystoreReady(),
            customWakeWord = prefs[Keys.CUSTOM_WAKE_WORD] ?: "hey jarvis",
            continuousConversation = prefs[Keys.CONTINUOUS_CONVERSATION] ?: false,
            voiceAuthEnabled = prefs[Keys.VOICE_AUTH_ENABLED] ?: false,
            voicePassphrase = secureVault.getSecret(SecureVault.KEY_VOICE_PASSPHRASE),
            multiAgentEnabled = prefs[Keys.MULTI_AGENT_ENABLED] ?: true,
            emotionalIntelligenceEnabled = prefs[Keys.EMOTIONAL_INTELLIGENCE] ?: true,
            encryptNewMemories = prefs[Keys.ENCRYPT_NEW_MEMORIES] ?: true,
            faceRecognitionConsent = prefs[Keys.FACE_CONSENT] ?: false,
            persistentNotificationEnabled = prefs[Keys.PERSISTENT_NOTIF] ?: false,
            activeProfileId = prefs[Keys.ACTIVE_PROFILE_ID] ?: "default",
            githubUsername = prefs[Keys.GITHUB_USERNAME] ?: "",
            githubToken = secureVault.getSecret(SecureVault.KEY_GITHUB_TOKEN),
            syncGistId = prefs[Keys.SYNC_GIST_ID] ?: "",
            smartHomeBaseUrl = prefs[Keys.SMART_HOME_URL] ?: "",
            smartHomeToken = secureVault.getSecret(SecureVault.KEY_SMART_HOME_TOKEN),
            voicePitch = (prefs[Keys.VOICE_PITCH] ?: 0.88f).coerceIn(0.65f, 1.35f),
            voiceRate = (prefs[Keys.VOICE_RATE] ?: 0.94f).coerceIn(0.65f, 1.45f),
            selectedVoiceName = prefs[Keys.SELECTED_VOICE_NAME] ?: "",
            hudSoundEffectsEnabled = prefs[Keys.HUD_SFX] ?: true,
            bootGreetingEnabled = prefs[Keys.BOOT_GREETING] ?: true,
            setupBannerDismissed = prefs[Keys.SETUP_BANNER_DISMISSED] ?: false
        )
    }

    suspend fun migrateLegacySecretsToKeystore() {
        val current = context.jarvisDataStore.data.first()
        val legacyGemini = current[Keys.LEGACY_GEMINI_API_KEY].orEmpty()
        val legacyCustom = current[Keys.LEGACY_CUSTOM_API_KEY].orEmpty()
        if (legacyGemini.isNotBlank() || legacyCustom.isNotBlank()) {
            if (legacyGemini.isNotBlank()) secureVault.putSecret(SecureVault.KEY_GEMINI_API, legacyGemini)
            if (legacyCustom.isNotBlank()) secureVault.putSecret(SecureVault.KEY_CUSTOM_API, legacyCustom)
            context.jarvisDataStore.edit {
                it.remove(Keys.LEGACY_GEMINI_API_KEY)
                it.remove(Keys.LEGACY_CUSTOM_API_KEY)
            }
            vaultRevision.value += 1
        }
    }

    suspend fun clearEncryptedCredentials() {
        secureVault.clearAllSecrets()
        context.jarvisDataStore.edit {
            it.remove(Keys.LEGACY_GEMINI_API_KEY)
            it.remove(Keys.LEGACY_CUSTOM_API_KEY)
            it[Keys.CLOUD_ENABLED] = false
        }
        vaultRevision.value += 1
    }

    suspend fun updateTheme(mode: ThemeMode) { context.jarvisDataStore.edit { it[Keys.THEME_MODE] = mode.name } }
    suspend fun updateAccent(preset: AccentPreset) { context.jarvisDataStore.edit { it[Keys.ACCENT_PRESET] = preset.name } }
    suspend fun updateCustomAccentHex(hex: String) {
        val normalized = ColorMath.normalizeHex(hex)
        context.jarvisDataStore.edit {
            it[Keys.CUSTOM_ACCENT_HEX] = normalized
            it[Keys.ACCENT_PRESET] = AccentPreset.CUSTOM.name
        }
    }
    suspend fun updateAnimationQuality(quality: AnimationQuality) { context.jarvisDataStore.edit { it[Keys.ANIMATION_QUALITY] = quality.name } }
    suspend fun updatePreferredAiMode(mode: PreferredAiMode) { context.jarvisDataStore.edit { it[Keys.PREFERRED_AI_MODE] = mode.name } }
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
        secureVault.putSecret(SecureVault.KEY_GEMINI_API, apiKey.trim())
        context.jarvisDataStore.edit {
            it.remove(Keys.LEGACY_GEMINI_API_KEY)
            it[Keys.CLOUD_MODEL] = model.trim().ifEmpty { "gemini-3.8-flash" }
            if (apiKey.trim().isNotEmpty()) {
                it[Keys.CLOUD_ENABLED] = true
                it[Keys.CLOUD_PROVIDER_TYPE] = CloudProviderType.GEMINI.name
                it[Keys.CLOUD_PROVIDER] = "Gemini Free-Tier"
                it[Keys.SETUP_BANNER_DISMISSED] = true
            }
        }
        vaultRevision.value += 1
    }
    suspend fun updateCustomProvider(name: String, baseUrl: String, apiKey: String, modelId: String, isFreeTier: Boolean) {
        secureVault.putSecret(SecureVault.KEY_CUSTOM_API, apiKey.trim())
        context.jarvisDataStore.edit {
            it.remove(Keys.LEGACY_CUSTOM_API_KEY)
            val cleanName = name.trim().ifEmpty { "Custom OpenAI-Compatible" }
            it[Keys.CUSTOM_PROVIDER_NAME] = cleanName
            it[Keys.CUSTOM_BASE_URL] = baseUrl.trim().trimEnd('/')
            it[Keys.CUSTOM_MODEL_ID] = modelId.trim()
            it[Keys.CUSTOM_PROVIDER_FREE_TIER] = isFreeTier
            if (it[Keys.CLOUD_PROVIDER_TYPE] == CloudProviderType.OPENAI_COMPATIBLE.name) it[Keys.CLOUD_PROVIDER] = cleanName
            if (baseUrl.isNotBlank() && modelId.isNotBlank()) {
                it[Keys.CLOUD_ENABLED] = true
                it[Keys.SETUP_BANNER_DISMISSED] = true
            }
        }
        vaultRevision.value += 1
    }
    suspend fun updateRequireCloudConsent(require: Boolean) { context.jarvisDataStore.edit { it[Keys.REQUIRE_CLOUD_CONSENT] = require } }
    suspend fun updateLocalModel(name: String, path: String) {
        context.jarvisDataStore.edit {
            it[Keys.LOCAL_MODEL] = name.ifEmpty { "Not Installed" }
            it[Keys.LOCAL_MODEL_PATH] = path
            if (path.isNotBlank()) it[Keys.SETUP_BANNER_DISMISSED] = true
        }
    }
    suspend fun updateLanguageCode(code: String) { context.jarvisDataStore.edit { it[Keys.LANGUAGE_CODE] = code } }
    suspend fun updateTtsAutoSpeak(enabled: Boolean) { context.jarvisDataStore.edit { it[Keys.TTS_AUTO_SPEAK] = enabled } }
    suspend fun updateAssistantMode(mode: AssistantMode) { context.jarvisDataStore.edit { it[Keys.ASSISTANT_MODE] = mode.name } }
    suspend fun updatePersonality(personality: AssistantPersonality) { context.jarvisDataStore.edit { it[Keys.PERSONALITY] = personality.name } }
    suspend fun updateBriefingConfig(city: String, scheduled: Boolean) {
        context.jarvisDataStore.edit {
            it[Keys.BRIEFING_CITY] = city.trim()
            it[Keys.DAILY_BRIEFING_SCHEDULED] = scheduled
        }
    }
    suspend fun updateTrustedAutonomy(enabled: Boolean) { context.jarvisDataStore.edit { it[Keys.TRUSTED_AUTONOMY] = enabled } }
    suspend fun updateBiometricLock(enabled: Boolean) { context.jarvisDataStore.edit { it[Keys.BIOMETRIC_LOCK] = enabled } }
    suspend fun setEmergencyDisable(active: Boolean) { context.jarvisDataStore.edit { it[Keys.EMERGENCY_DISABLE] = active } }
    suspend fun updateCustomWakeWord(phrase: String) { context.jarvisDataStore.edit { it[Keys.CUSTOM_WAKE_WORD] = phrase.trim().lowercase().ifEmpty { "hey jarvis" } } }
    suspend fun updateContinuousConversation(enabled: Boolean) { context.jarvisDataStore.edit { it[Keys.CONTINUOUS_CONVERSATION] = enabled } }
    suspend fun updateVoiceAuth(enabled: Boolean, passphrase: String) {
        secureVault.putSecret(SecureVault.KEY_VOICE_PASSPHRASE, passphrase.trim())
        context.jarvisDataStore.edit { it[Keys.VOICE_AUTH_ENABLED] = enabled }
        vaultRevision.value += 1
    }
    suspend fun updateMultiAgent(enabled: Boolean) { context.jarvisDataStore.edit { it[Keys.MULTI_AGENT_ENABLED] = enabled } }
    suspend fun updateEmotionalIntelligence(enabled: Boolean) { context.jarvisDataStore.edit { it[Keys.EMOTIONAL_INTELLIGENCE] = enabled } }
    suspend fun updateEncryptNewMemories(enabled: Boolean) { context.jarvisDataStore.edit { it[Keys.ENCRYPT_NEW_MEMORIES] = enabled } }
    suspend fun updateFaceConsent(enabled: Boolean) { context.jarvisDataStore.edit { it[Keys.FACE_CONSENT] = enabled } }
    suspend fun updatePersistentNotification(enabled: Boolean) { context.jarvisDataStore.edit { it[Keys.PERSISTENT_NOTIF] = enabled } }
    suspend fun updateActiveProfile(profileId: String) { context.jarvisDataStore.edit { it[Keys.ACTIVE_PROFILE_ID] = profileId } }
    suspend fun updateGitHubConfig(username: String, token: String) {
        if (token.isNotBlank()) secureVault.putSecret(SecureVault.KEY_GITHUB_TOKEN, token.trim())
        context.jarvisDataStore.edit { it[Keys.GITHUB_USERNAME] = username.trim() }
        vaultRevision.value += 1
    }
    suspend fun updateSyncGistId(gistId: String) { context.jarvisDataStore.edit { it[Keys.SYNC_GIST_ID] = gistId.trim() } }
    suspend fun updateSmartHomeConfig(baseUrl: String, token: String) {
        if (token.isNotBlank()) secureVault.putSecret(SecureVault.KEY_SMART_HOME_TOKEN, token.trim())
        context.jarvisDataStore.edit { it[Keys.SMART_HOME_URL] = baseUrl.trim().trimEnd('/') }
        vaultRevision.value += 1
    }

    // v6.0 Voice Calibration & Immersion
    suspend fun updateVoiceCalibration(pitch: Float, rate: Float) {
        context.jarvisDataStore.edit {
            it[Keys.VOICE_PITCH] = pitch.coerceIn(0.65f, 1.35f)
            it[Keys.VOICE_RATE] = rate.coerceIn(0.65f, 1.45f)
        }
    }
    suspend fun updateSelectedVoiceName(name: String) {
        context.jarvisDataStore.edit { it[Keys.SELECTED_VOICE_NAME] = name }
    }
    suspend fun updateHudSoundEffects(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.HUD_SFX] = enabled }
    }
    suspend fun updateBootGreeting(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.BOOT_GREETING] = enabled }
    }
    suspend fun dismissSetupBanner() {
        context.jarvisDataStore.edit { it[Keys.SETUP_BANNER_DISMISSED] = true }
    }
}
