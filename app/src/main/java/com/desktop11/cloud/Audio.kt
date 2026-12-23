package com.desktop11.cloud

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.net.Socket

/** Plays the raw sound that PulseAudio serves on a local port. */
object Audio {
    fun play(active: () -> Boolean) {
        while (active()) {
            try {
                Socket("127.0.0.1", 4711).use { s ->
                    val format = AudioFormat.Builder().setSampleRate(44100)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build()
                    val size = AudioTrack.getMinBufferSize(44100,
                        AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT) * 2
                    val track = AudioTrack.Builder().setAudioFormat(format)
                        .setAudioAttributes(AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA).build())
                        .setBufferSizeInBytes(size).build()
                    try {
                        track.play()
                        val input = s.getInputStream()
                        val buf = ByteArray(4096)
                        while (active()) {
                            val n = input.read(buf)
                            if (n < 0) break
                            track.write(buf, 0, n)
                        }
                    } finally { track.release() }
                }
            } catch (_: Exception) { }
            Thread.sleep(1000)
        }
    }
}
