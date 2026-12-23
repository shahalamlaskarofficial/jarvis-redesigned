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

data class VoiceUiState(
    val isListening: Boolean = false,
    val isSpeaking: Boolean = false,
    val rmsAmplitude: Float = 0f,
    val partialTranscript: String = "",
    val ttsReady: Boolean = false,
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

@Singleton
class VoiceManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsInitialized = false
    private var onTtsCompletedCallback: (() -> Unit)? = null

    private val _voiceState = MutableStateFlow(VoiceUiState())
    val voiceState: StateFlow<VoiceUiState> = _voiceState.asStateFlow()

    init { initTts() }

    private fun initTts() {
        tts = TextToSpeech(context) { status ->
            ttsInitialized = (status == TextToSpeech.SUCCESS)
            _voiceState.value = _voiceState.value.copy(ttsReady = ttsInitialized)
            if (ttsInitialized) {
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) { _voiceState.value = _voiceState.value.copy(isSpeaking = true) }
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
            }
        }
    }

    fun startListening(language: JarvisLanguage, onFinalResult: (String) -> Unit) {
        mainHandler.post {
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                _voiceState.value = _voiceState.value.copy(isListening = false, rmsAmplitude = 0f, voiceStatusMessage = "No Android speech recognition service installed.")
                return@post
            }
            stopSpeaking()
            destroyRecognizer()
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            speechRecognizer = recognizer
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _voiceState.value = _voiceState.value.copy(isListening = true, rmsAmplitude = 0.15f, partialTranscript = "", voiceStatusMessage = "Listening (${language.displayName})...")
                }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {
                    _voiceState.value = _voiceState.value.copy(rmsAmplitude = ((rmsdB + 2f) / 12f).coerceIn(0.08f, 1.0f))
                }
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() { _voiceState.value = _voiceState.value.copy(isListening = false, rmsAmplitude = 0f) }
                override fun onError(error: Int) {
                    val reason = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required"
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Speech service offline or timed out"
                        SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that — try again"
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected"
                        else -> "Voice input stopped (code $error)"
                    }
                    _voiceState.value = _voiceState.value.copy(isListening = false, rmsAmplitude = 0f, partialTranscript = "", voiceStatusMessage = reason)
                }
                override fun onResults(results: Bundle?) {
                    val best = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim().orEmpty()
                    _voiceState.value = _voiceState.value.copy(isListening = false, rmsAmplitude = 0f, partialTranscript = "", voiceStatusMessage = null)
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
        val desiredLocale = Locale.forLanguageTag(language.bcp47Tag)
        engine.language = if (engine.isLanguageAvailable(desiredLocale) >= TextToSpeech.LANG_AVAILABLE) desiredLocale else Locale.forLanguageTag("en-IN")
        onTtsCompletedCallback = onComplete
        engine.speak(text.replace(Regex("[*#`•]"), " ").take(900), TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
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
