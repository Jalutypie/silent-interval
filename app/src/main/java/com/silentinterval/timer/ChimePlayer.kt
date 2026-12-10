package com.silentinterval.timer

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

object ChimePlayer {
    private const val SAMPLE_RATE = 44100
    private var track: AudioTrack? = null

    /** Plays one soft chime. volume is 0.0 to 1.0 (relative to the phone's media volume). */
    fun play(volume: Float = 1f) {
        track?.release()

        val n = SAMPLE_RATE * 2 // 2 seconds
        val samples = ShortArray(n)
        val freqs = doubleArrayOf(880.0, 1320.0, 1760.0)
        val amps = doubleArrayOf(1.0, 0.4, 0.2)

        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            var v = 0.0
            for (k in freqs.indices) v += amps[k] * sin(2 * PI * freqs[k] * t)
            val envelope = exp(-3.0 * t) * min(1.0, t / 0.01) // quick fade-in, slow fade-out
            samples[i] = (v / 1.6 * envelope * 0.8 * Short.MAX_VALUE).toInt().toShort()
        }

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
        newTrack.setVolume(volume.coerceIn(0f, 1f))
        newTrack.play()
        track = newTrack
    }
}
