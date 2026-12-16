package com.tactilex.haptics.engine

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

object SoundSynth {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile
    var enabled: Boolean = true

    enum class ToneType {
        CLICK, THUD, TICK, RISE, FALL, SPIN, CHIME
    }

    fun play(type: ToneType, intensity: Float = 0.8f) {
        if (!enabled) return
        val vol = intensity.coerceIn(0.1f, 1.0f)
        scope.launch {
            runCatching {
                val sampleRate = 24000
                val durationMs = when (type) {
                    ToneType.TICK -> 18
                    ToneType.CLICK -> 28
                    ToneType.THUD -> 85
                    ToneType.RISE -> 140
                    ToneType.FALL -> 120
                    ToneType.SPIN -> 110
                    ToneType.CHIME -> 160
                }
                val numSamples = (sampleRate * durationMs) / 1000
                val pcm = ShortArray(numSamples)
                for (i in 0 until numSamples) {
                    val t = i.toDouble() / sampleRate
                    val progress = i.toDouble() / numSamples
                    val sample = when (type) {
                        ToneType.TICK -> {
                            val env = exp(-t * 210.0)
                            sin(2.0 * PI * 2400.0 * t) * env * 0.45
                        }
                        ToneType.CLICK -> {
                            val env = exp(-t * 140.0)
                            (sin(2.0 * PI * 1450.0 * t) * 0.6 + sin(2.0 * PI * 320.0 * t) * 0.4) * env * 0.6
                        }
                        ToneType.THUD -> {
                            val freq = 130.0 - 75.0 * progress
                            val env = exp(-t * 36.0)
                            sin(2.0 * PI * freq * t) * env * 0.85
                        }
                        ToneType.RISE -> {
                            val freq = 180.0 + 520.0 * progress * progress
                            val env = progress * exp(-progress * 1.1) * 2.2
                            sin(2.0 * PI * freq * t) * env.coerceAtMost(1.0) * 0.55
                        }
                        ToneType.FALL -> {
                            val freq = 620.0 * (1.0 - progress * 0.82)
                            val env = (1.0 - progress)
                            sin(2.0 * PI * freq * t) * env * 0.55
                        }
                        ToneType.SPIN -> {
                            val mod = 0.5 + 0.5 * sin(2.0 * PI * 32.0 * t)
                            val env = sin(PI * progress)
                            sin(2.0 * PI * 220.0 * t) * mod * env * 0.6
                        }
                        ToneType.CHIME -> {
                            val env = exp(-t * 18.0)
                            (sin(2.0 * PI * 880.0 * t) * 0.5 + sin(2.0 * PI * 1320.0 * t) * 0.35) * env * 0.6
                        }
                    }
                    pcm[i] = (sample * vol * Short.MAX_VALUE).toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }

                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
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
                    .setBufferSizeInBytes(maxOf(minBuf, pcm.size * 2))
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(pcm, 0, pcm.size)
                track.play()
                Thread.sleep(durationMs.toLong() + 30L)
                track.stop()
                track.release()
            }
        }
    }
}
