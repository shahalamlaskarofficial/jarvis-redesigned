package com.jarvis.redesigned.core.voice

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.jarvis.redesigned.MainActivity
import dagger.hilt.android.AndroidEntryPoint
import java.util.Locale
import javax.inject.Inject

@AndroidEntryPoint
class JarvisVoiceService : Service() {

    @Inject
    lateinit var voiceCommandBus: VoiceCommandBus

    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var active = false
    private var languageTag = "en-IN"

    companion object {
        private const val CHANNEL_ID = "jarvis_voice_foreground"
        private const val NOTIFICATION_ID = 2001
        const val ACTION_START = "com.jarvis.redesigned.action.WAKE_START"
        const val ACTION_STOP = "com.jarvis.redesigned.action.WAKE_STOP"
        const val EXTRA_LANG_TAG = "extra_lang_tag"

        private val wakeTriggers = listOf(
            "hey jarvis", "ok jarvis", "jarvis",
            "हे जार्विस", "जार्विस",
            "জার্ভিস", "জাৰ্ভিছ"
        )

        fun start(context: Context, languageTag: String) {
            val intent = Intent(context, JarvisVoiceService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_LANG_TAG, languageTag)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, JarvisVoiceService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }

        fun extractAfterWakeWord(transcript: String): String? {
            val trimmed = transcript.trim()
            val lower = trimmed.lowercase(Locale.ROOT)
            for (trigger in wakeTriggers) {
                val idx = lower.indexOf(trigger)
                if (idx >= 0) {
                    return trimmed.substring(idx + trigger.length).trim()
                }
            }
            return null
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            shutdownService()
            return START_NOT_STICKY
        }

        languageTag = intent?.getStringExtra(EXTRA_LANG_TAG) ?: "en-IN"
        createNotificationChannel()
        val notification = buildNotification()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        active = true
        voiceCommandBus.setWakeWordRunning(true)
        mainHandler.post { startWakeLoop() }

        return START_STICKY
    }

    private fun startWakeLoop() {
        if (!active) return
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            shutdownService()
            return
        }

        runCatching { recognizer?.destroy() }
        recognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}

                override fun onError(error: Int) {
                    if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                        shutdownService()
                        return
                    }
                    scheduleRestart(900L)
                }

                override fun onResults(results: Bundle?) {
                    val spoken = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    val commandAfterWake = extractAfterWakeWord(spoken)
                    if (commandAfterWake != null) {
                        if (commandAfterWake.isNotEmpty()) {
                            voiceCommandBus.emitCommand(commandAfterWake)
                        } else {
                            voiceCommandBus.emitCommand("system diagnostics")
                        }
                    }
                    scheduleRestart(600L)
                }
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            startListening(intent)
        }
    }

    private fun scheduleRestart(delayMs: Long) {
        if (!active) return
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.postDelayed({ startWakeLoop() }, delayMs)
    }

    private fun shutdownService() {
        active = false
        voiceCommandBus.setWakeWordRunning(false)
        mainHandler.removeCallbacksAndMessages(null)
        runCatching { recognizer?.destroy() }
        recognizer = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        active = false
        voiceCommandBus.setWakeWordRunning(false)
        mainHandler.removeCallbacksAndMessages(null)
        runCatching { recognizer?.destroy() }
        recognizer = null
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            "JARVIS Wake-Word Listening",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Visible indicator whenever JARVIS hands-free microphone listening is enabled."
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, JarvisVoiceService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("JARVIS Wake-Word Active")
            .setContentText("Say \"Hey Jarvis\" + command. Tap Stop to disable microphone.")
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(android.R.drawable.ic_media_pause, "Stop", stopIntent)
            .build()
    }
}
