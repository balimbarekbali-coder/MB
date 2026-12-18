package com.example.lionora.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

enum class SoundCue {
    SELECT,
    MOVE,
    CAPTURE,
    CASTLE,
    CHECK,
    GAME_OVER
}

/**
 * Procedural audio synthesizer for crisp wooden chess moves, captures, and royal chimes.
 * Requires no external audio assets or special permissions, and gracefully no-ops in test environments.
 */
class SoundManager {
    @Volatile
    var isEnabled: Boolean = true

    fun play(cue: SoundCue) {
        if (!isEnabled) return
        thread(start = true, isDaemon = true, name = "LionoraSound") {
            try {
                when (cue) {
                    SoundCue.SELECT -> playTone(frequency = 540.0, durationMs = 35, decay = 40.0, volume = 0.22)
                    SoundCue.MOVE -> playWoodTap(baseFreq = 210.0, durationMs = 65, volume = 0.45)
                    SoundCue.CAPTURE -> playWoodTap(baseFreq = 135.0, durationMs = 110, volume = 0.65)
                    SoundCue.CASTLE -> {
                        playWoodTap(baseFreq = 220.0, durationMs = 55, volume = 0.45)
                        Thread.sleep(75)
                        playWoodTap(baseFreq = 260.0, durationMs = 65, volume = 0.45)
                    }
                    SoundCue.CHECK -> {
                        playTone(frequency = 659.25, durationMs = 120, decay = 14.0, volume = 0.35)
                        Thread.sleep(70)
                        playTone(frequency = 880.0, durationMs = 180, decay = 12.0, volume = 0.4)
                    }
                    SoundCue.GAME_OVER -> {
                        playTone(frequency = 523.25, durationMs = 140, decay = 10.0, volume = 0.35)
                        Thread.sleep(95)
                        playTone(frequency = 659.25, durationMs = 140, decay = 10.0, volume = 0.35)
                        Thread.sleep(95)
                        playTone(frequency = 783.99, durationMs = 280, decay = 7.0, volume = 0.42)
                    }
                }
            } catch (_: Throwable) {
                // Gracefully ignore in JVM/Robolectric or restricted audio contexts
            }
        }
    }

    private fun playWoodTap(baseFreq: Double, durationMs: Int, volume: Double) {
        val sampleRate = 22050
        val count = (sampleRate * durationMs) / 1000
        val samples = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 48.0)
            val wave = sin(2.0 * PI * baseFreq * t) * 0.65 +
                sin(2.0 * PI * (baseFreq * 2.4) * t) * 0.35
            samples[i] = (wave * env * volume * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        writePcm(samples, sampleRate)
    }

    private fun playTone(frequency: Double, durationMs: Int, decay: Double, volume: Double) {
        val sampleRate = 22050
        val count = (sampleRate * durationMs) / 1000
        val samples = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * decay)
            val wave = sin(2.0 * PI * frequency * t)
            samples[i] = (wave * env * volume * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        writePcm(samples, sampleRate)
    }

    private fun writePcm(samples: ShortArray, sampleRate: Int) {
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuf <= 0) return
        val bufSize = maxOf(minBuf, samples.size * 2)
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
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
            .setBufferSizeInBytes(bufSize)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        track.write(samples, 0, samples.size)
        track.play()
        Thread.sleep((samples.size * 1000L / sampleRate) + 25L)
        track.stop()
        track.release()
    }
}
