package com.example.sunnyrun.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.sunnyrun.game.SoundEffect
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure Kotlin procedural PCM sound synthesizer using Android AudioTrack.
 * Generates all sound effects in memory at startup with zero external audio files.
 */
class ProceduralSoundEngine {
    private val sampleRate = 22050
    private val executor = Executors.newFixedThreadPool(4)
    private val isEnabled = AtomicBoolean(true)
    private val isReleased = AtomicBoolean(false)

    private val clips: Map<SoundEffect, ShortArray> = mapOf(
        SoundEffect.LANE_SWIPE to synthSwipe(),
        SoundEffect.JUMP to synthJump(),
        SoundEffect.SLIDE to synthSlide(),
        SoundEffect.COIN to synthCoin(),
        SoundEffect.POWER_UP to synthPowerUp(),
        SoundEffect.SHIELD_BREAK to synthShieldBreak(),
        SoundEffect.CRASH to synthCrash(),
        SoundEffect.BUTTON to synthButton()
    )

    fun setEnabled(enabled: Boolean) {
        isEnabled.set(enabled)
    }

    fun play(effect: SoundEffect, pitch: Float = 1.0f) {
        if (!isEnabled.get() || isReleased.get()) return
        val pcm = clips[effect] ?: return
        val clampedPitch = pitch.coerceIn(0.75f, 1.65f)

        executor.execute {
            if (isReleased.get() || !isEnabled.get()) return@execute
            var track: AudioTrack? = null
            try {
                val byteLength = pcm.size * 2
                val targetRate = (sampleRate * clampedPitch).toInt()
                val audioFormat = AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(targetRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()

                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()

                track = AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(audioFormat)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(byteLength)
                    .build()

                if (track.state == AudioTrack.STATE_INITIALIZED) {
                    track.write(pcm, 0, pcm.size)
                    track.play()
                    val durationMs = ((pcm.size.toDouble() / targetRate) * 1000.0).toLong() + 35L
                    Thread.sleep(durationMs)
                }
            } catch (_: Throwable) {
                // Gracefully ignore transient audio hardware unavailability
            } finally {
                try {
                    track?.stop()
                } catch (_: Throwable) {
                }
                try {
                    track?.release()
                } catch (_: Throwable) {
                }
            }
        }
    }

    fun release() {
        isReleased.set(true)
        executor.shutdownNow()
    }

    private fun synthSwipe(): ShortArray {
        val count = (sampleRate * 0.085f).toInt()
        val out = ShortArray(count)
        val rng = Random(11)
        var lp = 0f
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val env = sin(t * PI).toFloat() * 0.34f
            val freq = 340f + 260f * t
            phase += 2.0 * PI * freq / sampleRate
            val noise = rng.nextFloat() * 2f - 1f
            lp += (noise - lp) * 0.22f
            val sample = (sin(phase).toFloat() * 0.35f + lp * 0.65f) * env
            out[i] = toPcm16(sample)
        }
        return out
    }

    private fun synthJump(): ShortArray {
        val count = (sampleRate * 0.145f).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = 260f + 420f * (t * (1.6f - 0.6f * t))
            phase += 2.0 * PI * freq / sampleRate
            val env = (1f - t) * (1f - exp((-t * 36f).toDouble()).toFloat()) * 0.42f
            val sample = (sin(phase).toFloat() * 0.8f + sin(phase * 2.0).toFloat() * 0.2f) * env
            out[i] = toPcm16(sample)
        }
        return out
    }

    private fun synthSlide(): ShortArray {
        val count = (sampleRate * 0.16f).toInt()
        val out = ShortArray(count)
        val rng = Random(29)
        var lp = 0f
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val env = sin(t * PI).toFloat() * (1f - 0.35f * t) * 0.36f
            val freq = 420f - 240f * t
            phase += 2.0 * PI * freq / sampleRate
            val noise = rng.nextFloat() * 2f - 1f
            lp += (noise - lp) * 0.18f
            val sample = (lp * 0.72f + sin(phase).toFloat() * 0.28f) * env
            out[i] = toPcm16(sample)
        }
        return out
    }

    private fun synthCoin(): ShortArray {
        val count = (sampleRate * 0.15f).toInt()
        val out = ShortArray(count)
        val split = (count * 0.36f).toInt()
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = if (i < split) 987.77f else 1318.51f // B5 -> E6 bright chime
            phase += 2.0 * PI * freq / sampleRate
            val env = exp((-t * 5.2f).toDouble()).toFloat() * 0.42f
            val sample = (sin(phase).toFloat() * 0.78f + sin(phase * 2.0).toFloat() * 0.22f) * env
            out[i] = toPcm16(sample)
        }
        return out
    }

    private fun synthPowerUp(): ShortArray {
        val notes = floatArrayOf(523.25f, 659.25f, 783.99f, 1046.50f) // C5 E5 G5 C6
        val noteLen = (sampleRate * 0.078f).toInt()
        val count = noteLen * notes.size
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val nIdx = (i / noteLen).coerceAtMost(notes.lastIndex)
            val localT = (i % noteLen).toFloat() / noteLen
            phase += 2.0 * PI * notes[nIdx] / sampleRate
            val env = exp((-localT * 3.0f).toDouble()).toFloat() * 0.40f
            val sample = (sin(phase).toFloat() * 0.75f + sin(phase * 2.0).toFloat() * 0.25f) * env
            out[i] = toPcm16(sample)
        }
        return out
    }

    private fun synthShieldBreak(): ShortArray {
        val count = (sampleRate * 0.24f).toInt()
        val out = ShortArray(count)
        val rng = Random(73)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = 720f - 480f * t
            phase += 2.0 * PI * freq / sampleRate
            val env = exp((-t * 6.0f).toDouble()).toFloat() * 0.48f
            val sparkle = (rng.nextFloat() * 2f - 1f) * 0.35f
            val sample = (sin(phase).toFloat() * 0.65f + sparkle) * env
            out[i] = toPcm16(sample)
        }
        return out
    }

    private fun synthCrash(): ShortArray {
        val count = (sampleRate * 0.30f).toInt()
        val out = ShortArray(count)
        val rng = Random(101)
        var lp = 0f
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = 145f - 95f * t
            phase += 2.0 * PI * freq / sampleRate
            val noise = rng.nextFloat() * 2f - 1f
            lp += (noise - lp) * 0.14f
            val env = exp((-t * 5.8f).toDouble()).toFloat() * 0.62f
            val sample = (sin(phase).toFloat() * 0.62f + lp * 0.58f) * env
            out[i] = toPcm16(sample)
        }
        return out
    }

    private fun synthButton(): ShortArray {
        val count = (sampleRate * 0.055f).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = 580f + 160f * t
            phase += 2.0 * PI * freq / sampleRate
            val env = exp((-t * 8.5f).toDouble()).toFloat() * 0.32f
            out[i] = toPcm16(sin(phase).toFloat() * env)
        }
        return out
    }

    private fun toPcm16(sample: Float): Short =
        (sample.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
}
