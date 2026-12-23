package com.jarvis.redesigned.core.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.jarvis.redesigned.core.language.JarvisLanguage
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class VoiceProfileOption(
    val internalName: String,
    val displayName: String,
    val localeTag: String,
    val isOffline: Boolean
)

data class VoiceUiState(
    val isListening: Boolean = false,
    val isSpeaking: Boolean = false,
    val rmsAmplitude: Float = 0f,
    val partialTranscript: String = "",
    val ttsReady: Boolean = false,
    val activeVoiceLabel: String = "Calibrating British Voice...",
    val availableVoices: List<VoiceProfileOption> = emptyList(),
    val wakeWordActive: Boolean = false,
    val voiceStatusMessage: String? = null
)

@Singleton
class VoiceCommandBus @Inject constructor() {
    private val _incomingVoiceCommands = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val incomingVoiceCommands: SharedFlow<String> = _incomingVoiceCommands.asSharedFlow()

    private val _wakeWordServiceRunning = MutableStateFlow(false)
    val wakeWordServiceRunning: StateFlow<Boolean> = _wakeWordServiceRunning.asStateFlow()

    fun emitCommand(command: String) { _incomingVoiceCommands.tryEmit(command) }
    fun setWakeWordRunning(running: Boolean) { _wakeWordServiceRunning.value = running }
}

/**
 * Calibrated Iron Man J.A.R.V.I.S. Voice Engine.
 * Auto-selects the highest-quality offline British English male voice (en-GB),
 * applies composed pitch/cadence tuning, supports barge-in interruption and continuous loop.
 */
@Singleton
class VoiceManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsInitialized = false
    private var onTtsCompletedCallback: (() -> Unit)? = null

    private var currentPitch: Float = 0.88f
    private var currentRate: Float = 0.94f
    private var preferredVoiceName: String = ""

    private val _voiceState = MutableStateFlow(VoiceUiState())
    val voiceState: StateFlow<VoiceUiState> = _voiceState.asStateFlow()

    init { initTts() }

    private fun initTts() {
        tts = TextToSpeech(context) { status ->
            ttsInitialized = (status == TextToSpeech.SUCCESS)
            if (ttsInitialized) {
                refreshAvailableVoicesAndSelectBest()
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _voiceState.value = _voiceState.value.copy(isSpeaking = true)
                    }
                    override fun onDone(utteranceId: String?) {
                        _voiceState.value = _voiceState.value.copy(isSpeaking = false)
                        val cb = onTtsCompletedCallback
                        onTtsCompletedCallback = null
                        if (cb != null) mainHandler.post { cb() }
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _voiceState.value = _voiceState.value.copy(isSpeaking = false)
                        onTtsCompletedCallback = null
                    }
                })
            } else {
                _voiceState.value = _voiceState.value.copy(ttsReady = false, activeVoiceLabel = "TTS Unavailable")
            }
        }
    }

    fun applyCalibration(pitch: Float, rate: Float, selectedVoiceName: String) {
        currentPitch = pitch.coerceIn(0.65f, 1.35f)
        currentRate = rate.coerceIn(0.65f, 1.45f)
        preferredVoiceName = selectedVoiceName.trim()
        if (ttsInitialized) {
            tts?.setPitch(currentPitch)
            tts?.setSpeechRate(currentRate)
            refreshAvailableVoicesAndSelectBest()
        }
    }

    private fun refreshAvailableVoicesAndSelectBest() {
        val engine = tts ?: return
        val allVoices = runCatching { engine.voices.orEmpty() }.getOrDefault(emptySet())

        val englishVoices = allVoices
            .filter { it.locale.language.equals("en", ignoreCase = true) }
            .sortedWith(compareByDescending<Voice> { scoreJarvisBritishVoice(it) }.thenBy { it.name })

        val options = englishVoices.take(12).map { v ->
            val tag = v.locale.toLanguageTag()
            val shortName = v.name.substringAfterLast('-').uppercase(Locale.ROOT)
            val region = when (v.locale.country.uppercase(Locale.ROOT)) {
                "GB" -> "British"
                "IN" -> "Indian"
                "AU" -> "Australian"
                else -> "English"
            }
            VoiceProfileOption(
                internalName = v.name,
                displayName = "$region · $shortName${if (!v.isNetworkConnectionRequired) " (Offline)" else ""}",
                localeTag = tag,
                isOffline = !v.isNetworkConnectionRequired
            )
        }

        val chosen = englishVoices.firstOrNull { it.name == preferredVoiceName }
            ?: englishVoices.firstOrNull()

        if (chosen != null) {
            runCatching { engine.voice = chosen }
            engine.setPitch(currentPitch)
            engine.setSpeechRate(currentRate)
            val label = options.firstOrNull { it.internalName == chosen.name }?.displayName ?: chosen.locale.displayName
            _voiceState.value = _voiceState.value.copy(
                ttsReady = true,
                activeVoiceLabel = label,
                availableVoices = options
            )
        } else {
            engine.language = Locale.UK
            engine.setPitch(currentPitch)
            engine.setSpeechRate(currentRate)
            _voiceState.value = _voiceState.value.copy(
                ttsReady = true,
                activeVoiceLabel = "British English (Default)",
                availableVoices = options
            )
        }
    }

    /**
     * Ranks Android TTS voices to automatically select the closest Paul Bettany / JARVIS voice:
     * Prioritizes en-GB British English, known Google male voices (gbb, gbd, rjs, male), and offline local voices.
     */
    private fun scoreJarvisBritishVoice(voice: Voice): Int {
        var score = 0
        val name = voice.name.lowercase(Locale.ROOT)
        val country = voice.locale.country.uppercase(Locale.ROOT)

        if (country == "GB") score += 60
        else if (country == "AU") score += 20
        else if (country == "IN") score += 15

        // Known Google Android TTS British Male voice IDs
        val britishMaleHints = listOf("gbb", "gbd", "rjs", "male", "daniel", "arthur", "oliver", "george")
        if (britishMaleHints.any { name.contains(it) }) score += 45

        // Prefer offline low-latency local neural voices
        if (!voice.isNetworkConnectionRequired) score += 25
        if (voice.quality >= Voice.QUALITY_HIGH) score += 15
        if (name.contains("female") || name.contains("gba") || name.contains("gbc") || name.contains("fis")) score -= 20
        return score
    }

    fun startListening(language: JarvisLanguage, onFinalResult: (String) -> Unit) {
        mainHandler.post {
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                _voiceState.value = _voiceState.value.copy(
                    isListening = false,
                    rmsAmplitude = 0f,
                    voiceStatusMessage = "No Android speech recognition service installed."
                )
                return@post
            }

            // Instant barge-in interruption
            stopSpeaking()
            destroyRecognizer()

            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            speechRecognizer = recognizer

            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _voiceState.value = _voiceState.value.copy(
                        isListening = true,
                        rmsAmplitude = 0.2f,
                        partialTranscript = "",
                        voiceStatusMessage = "Listening..."
                    )
                }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {
                    val normalized = ((rmsdB + 2f) / 11f).coerceIn(0.10f, 1.0f)
                    _voiceState.value = _voiceState.value.copy(rmsAmplitude = normalized)
                }
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    _voiceState.value = _voiceState.value.copy(isListening = false, rmsAmplitude = 0f)
                }
                override fun onError(error: Int) {
                    val reason = when (error) {
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required"
                        SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that — tap the orb to try again"
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Standing by"
                        else -> "Voice input paused"
                    }
                    _voiceState.value = _voiceState.value.copy(
                        isListening = false,
                        rmsAmplitude = 0f,
                        partialTranscript = "",
                        voiceStatusMessage = reason
                    )
                }
                override fun onResults(results: Bundle?) {
                    val best = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim().orEmpty()
                    _voiceState.value = _voiceState.value.copy(
                        isListening = false,
                        rmsAmplitude = 0f,
                        partialTranscript = "",
                        voiceStatusMessage = null
                    )
                    if (best.isNotEmpty()) onFinalResult(best)
                }
                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                    if (partial.isNotEmpty()) _voiceState.value = _voiceState.value.copy(partialTranscript = partial)
                }
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.bcp47Tag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            recognizer.startListening(intent)
        }
    }

    fun stopListening() {
        mainHandler.post {
            runCatching { speechRecognizer?.stopListening() }
            destroyRecognizer()
            _voiceState.value = _voiceState.value.copy(isListening = false, rmsAmplitude = 0f, partialTranscript = "")
        }
    }

    fun speak(text: String, language: JarvisLanguage, onComplete: (() -> Unit)? = null) {
        if (!ttsInitialized || text.isBlank()) return
        val engine = tts ?: return

        if (language == JarvisLanguage.ENGLISH || language == JarvisLanguage.AUTO) {
            refreshAvailableVoicesAndSelectBest()
        } else {
            val desiredLocale = Locale.forLanguageTag(language.bcp47Tag)
            if (engine.isLanguageAvailable(desiredLocale) >= TextToSpeech.LANG_AVAILABLE) {
                engine.language = desiredLocale
            } else {
                engine.language = Locale.UK
            }
        }

        engine.setPitch(currentPitch)
        engine.setSpeechRate(currentRate)
        onTtsCompletedCallback = onComplete

        val spokenText = text
            .replace(Regex("```[\\s\\S]*?```"), "Code block displayed on screen.")
            .replace(Regex("[*#`•_~]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(650)

        engine.speak(spokenText, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
    }

    fun stopSpeaking() {
        onTtsCompletedCallback = null
        runCatching { tts?.stop() }
        _voiceState.value = _voiceState.value.copy(isSpeaking = false)
    }

    private fun destroyRecognizer() {
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
    }
}
