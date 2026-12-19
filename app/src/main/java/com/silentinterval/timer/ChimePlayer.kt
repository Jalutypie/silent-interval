package com.silentinterval.timer

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

object ChimePlayer {
    private const val SAMPLE_RATE = 44100
    private var track: AudioTrack? = null

    private val quietSamples: ShortArray by lazy { buildQuiet() }
    private val loudSamples: ShortArray by lazy { buildLoud() }

    /** Plays one chime. Quiet = soft single bell, loud = three bright bell strikes. */
    fun play(loud: Boolean = false) {
        val samples = if (loud) loudSamples else quietSamples
        val volume = if (loud) 1.0f else 0.6f // quiet level: change 0.6f to taste

        track?.release()

        val newTrack = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(samples.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        newTrack.write(samples, 0, samples.size)
        newTrack.setVolume(volume)
        newTrack.play()
        track = newTrack
    }

    private fun buildQuiet(): ShortArray {
        val n = SAMPLE_RATE * 2 // 2 seconds
        val samples = ShortArray(n)
        val freqs = doubleArrayOf(880.0, 1320.0, 1760.0)
        val amps = doubleArrayOf(1.0, 0.4, 0.2)
        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            var v = 0.0
            for (k in freqs.indices) v += amps[k] * sin(2 * PI * freqs[k] * t)
            val envelope = exp(-3.0 * t) * min(1.0, t / 0.01)
            samples[i] = (v / 1.6 * envelope * 0.8 * Short.MAX_VALUE).toInt().toShort()
        }
        return samples
    }

    private fun buildLoud(): ShortArray {
        val n = (SAMPLE_RATE * 2.5).toInt()
        val mix = DoubleArray(n)
        val strikeTimes = doubleArrayOf(0.0, 0.5, 1.0) // seconds
        val freqs = doubleArrayOf(1046.5, 1568.0, 2093.0, 3136.0)
        val amps = doubleArrayOf(1.0, 0.7, 0.5, 0.25)

        for (start in strikeTimes) {
            val s0 = (start * SAMPLE_RATE).toInt()
            for (i in s0 until n) {
                val t = (i - s0).toDouble() / SAMPLE_RATE
                var v = 0.0
                for (k in freqs.indices) v += amps[k] * sin(2 * PI * freqs[k] * t)
                mix[i] += v * exp(-4.0 * t) * min(1.0, t / 0.003)
            }
        }

        var peak = 0.0
        for (x in mix) peak = max(peak, abs(x))
        val gain = if (peak > 0) 0.95 / peak else 0.0
        return ShortArray(n) { (mix[it] * gain * Short.MAX_VALUE).toInt().toShort() }
    }
}
