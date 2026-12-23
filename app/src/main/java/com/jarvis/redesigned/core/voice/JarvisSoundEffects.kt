package com.jarvis.redesigned.core.voice

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Pure-Kotlin PCM Acoustic Synthesizer for subtle Stark-style HUD audio cues.
 * Zero external MP3 assets, near-zero RAM, non-blocking playback.
 */
@Singleton
class JarvisSoundEffects @Inject constructor() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sampleRate = 22050

    fun playBootChord() {
        scope.launch {
            playHarmonicSweep(
                freqs = doubleArrayOf(220.0, 330.0, 440.0, 659.25),
                durationMs = 340,
                volume = 0.14
            )
        }
    }

    fun playListenPing() {
        scope.launch {
            playTone(freqHz = 740.0, durationMs = 70, volume = 0.14)
            playTone(freqHz = 987.77, durationMs = 95, volume = 0.16)
        }
    }

    fun playActionExecuted() {
        scope.launch {
            playTone(freqHz = 587.33, durationMs = 65, volume = 0.13)
            playTone(freqHz = 880.0, durationMs = 110, volume = 0.15)
        }
    }

    private fun playTone(freqHz: Double, durationMs: Int, volume: Double) {
        val numSamples = (sampleRate * durationMs) / 1000
        if (numSamples <= 0) return
        val pcm = ShortArray(numSamples)
        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate
            val env = sin(PI * i / numSamples) * exp(-2.2 * i / numSamples)
            val wave = sin(2.0 * PI * freqHz * t) + 0.25 * sin(4.0 * PI * freqHz * t)
            pcm[i] = (wave * env * volume * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        writePcm(pcm)
    }

    private fun playHarmonicSweep(freqs: DoubleArray, durationMs: Int, volume: Double) {
        val numSamples = (sampleRate * durationMs) / 1000
        if (numSamples <= 0) return
        val pcm = ShortArray(numSamples)
        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate
            val progress = i.toDouble() / numSamples
            val env = sin(PI * progress) * exp(-1.5 * progress)
            var mix = 0.0
            for (f in freqs) {
                mix += sin(2.0 * PI * f * t)
            }
            mix /= freqs.size.coerceAtLeast(1)
            pcm[i] = (mix * env * volume * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        writePcm(pcm)
    }

    private fun writePcm(pcm: ShortArray) {
        runCatching {
            val byteLen = pcm.size * 2
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(byteLen.coerceAtLeast(2048))
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            track.write(pcm, 0, pcm.size)
            track.play()
            Thread.sleep(((pcm.size * 1000L) / sampleRate) + 40L)
            track.stop()
            track.release()
        }
    }
}
