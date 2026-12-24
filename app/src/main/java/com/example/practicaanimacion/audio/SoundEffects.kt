package com.example.practicaanimacion.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.sin

/** Short PCM arcade cues; audio failures must never interrupt a game. */
class SoundEffects(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("arcade_sound", Context.MODE_PRIVATE)
    private val executor = Executors.newSingleThreadExecutor()
    var enabled: Boolean = preferences.getBoolean("enabled", true)
        private set

    fun toggle(): Boolean {
        enabled = !enabled
        preferences.edit().putBoolean("enabled", enabled).apply()
        return enabled
    }

    private fun cue(startHz: Double, endHz: Double, durationMs: Int, volume: Double = 0.16) {
        if (!enabled) return
        executor.execute {
            try {
                val rate = 22050
                val count = rate * durationMs / 1000
                val pcm = ShortArray(count)
                var phase = 0.0
                for (index in pcm.indices) {
                    val progress = index.toDouble() / count
                    val frequency = startHz + (endHz - startHz) * progress
                    phase += 2.0 * PI * frequency / rate
                    val envelope = (1.0 - progress) * volume
                    pcm[index] = (sin(phase) * envelope * Short.MAX_VALUE).toInt().toShort()
                }
                val track = AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setBufferSizeInBytes(pcm.size * 2).setTransferMode(AudioTrack.MODE_STATIC).build()
                try {
                    if (track.state == AudioTrack.STATE_INITIALIZED) {
                        track.write(pcm, 0, pcm.size)
                        track.play()
                        Thread.sleep(durationMs.toLong() + 20)
                    }
                } finally { track.release() }
            } catch (_: Exception) { /* Devices without a working output stay playable. */ }
        }
    }

    fun move() = cue(280.0, 180.0, 40, 0.08)
    fun rotate() = cue(320.0, 520.0, 60)
    fun drop() = cue(140.0, 50.0, 100, 0.20)
    fun lineClear(lines: Int, combo: Int = 0) = cue(400.0 + combo * 50, 650.0 + lines * 90, 140)
    fun tetris() = cue(540.0, 1100.0, 240, 0.22)
    fun levelUp() = cue(440.0, 880.0, 250)
    fun achievement() = cue(600.0, 1000.0, 200)
    fun gameOver() = cue(350.0, 110.0, 420)
    fun close() = executor.shutdownNow()
}
