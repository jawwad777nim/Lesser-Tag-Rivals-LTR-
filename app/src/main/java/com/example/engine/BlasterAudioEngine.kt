package com.example.engine

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class BlasterAudioEngine {
    private val sampleRate = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    var enabled: Boolean = true

    fun playLaserShot(pitchScale: Float = 1.0f) {
        if (!enabled) return
        scope.launch {
            val samples = synthesizeSweep(
                durationMs = 150,
                startFreq = 1650.0 * pitchScale,
                endFreq = 180.0 * pitchScale,
                amplitude = 0.45,
                decay = 5.0
            )
            playPcm(samples)
        }
    }

    fun playHitConfirm(isCrit: Boolean) {
        if (!enabled) return
        scope.launch {
            val durationMs = if (isCrit) 180 else 110
            val count = (sampleRate * durationMs) / 1000
            val pcm = ShortArray(count)
            for (i in 0 until count) {
                val t = i.toDouble() / sampleRate
                val env = exp(-t * 14.0)
                val f1 = if (isCrit) 1046.5 else 880.0
                val f2 = if (i > count / 2) {
                    if (isCrit) 1567.98 else 1318.5
                } else {
                    f1
                }
                val wave = sin(2.0 * PI * f2 * t) * 0.65 + sin(4.0 * PI * f2 * t) * 0.25
                pcm[i] = (wave * env * 0.45 * Short.MAX_VALUE).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            playPcm(pcm)
        }
    }

    fun playDamageHit() {
        if (!enabled) return
        scope.launch {
            val samples = synthesizeSweep(
                durationMs = 210,
                startFreq = 260.0,
                endFreq = 58.0,
                amplitude = 0.60,
                decay = 6.5
            )
            playPcm(samples)
        }
    }

    fun playElimination() {
        if (!enabled) return
        scope.launch {
            val samples = synthesizeSweep(
                durationMs = 420,
                startFreq = 720.0,
                endFreq = 90.0,
                amplitude = 0.55,
                decay = 3.2
            )
            playPcm(samples)
        }
    }

    fun playReload() {
        if (!enabled) return
        scope.launch {
            val samples = synthesizeSweep(
                durationMs = 260,
                startFreq = 280.0,
                endFreq = 1280.0,
                amplitude = 0.30,
                decay = 2.0
            )
            playPcm(samples)
        }
    }

    fun playEmptyClick() {
        if (!enabled) return
        scope.launch {
            val samples = synthesizeSweep(
                durationMs = 45,
                startFreq = 420.0,
                endFreq = 180.0,
                amplitude = 0.32,
                decay = 24.0
            )
            playPcm(samples)
        }
    }

    private fun synthesizeSweep(
        durationMs: Int,
        startFreq: Double,
        endFreq: Double,
        amplitude: Double,
        decay: Double
    ): ShortArray {
        val count = (sampleRate * durationMs) / 1000
        val pcm = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val progress = i.toDouble() / count
            val freq = startFreq + (endFreq - startFreq) * progress
            phase += 2.0 * PI * freq / sampleRate
            val env = exp(-progress * decay)
            val sample = (sin(phase) * 0.8 + sin(phase * 2.0) * 0.2) * env * amplitude
            pcm[i] = (sample * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return pcm
    }

    private fun playPcm(pcm: ShortArray) {
        try {
            val byteSize = pcm.size * 2
            val minBuffer = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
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
                .setBufferSizeInBytes(maxOf(minBuffer, byteSize))
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            track.write(pcm, 0, pcm.size)
            track.play()
            Thread.sleep((pcm.size * 1000L / sampleRate) + 40L)
            track.stop()
            track.release()
        } catch (_: Throwable) {
            // Audio output may be unavailable in headless environments
        }
    }
}
