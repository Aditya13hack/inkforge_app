package com.chanakya4code.inkforge.core

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

/** Procedural SFX events synthesized as 16-bit mono 22 050 Hz PCM WAVs (Part J3, no audio assets). */
enum class SfxEvent {
    COIN,
    SPRING,
    DEATH,
    GOAL,
}

/** Pure WAV generator exposed for JVM unit tests. */
object ProceduralWav {
    const val SAMPLE_RATE_HZ = 22_050

    fun generate(event: SfxEvent): ByteArray {
        val samples = when (event) {
            SfxEvent.COIN -> twoTone(0.14f, 880.0, 1320.0, 0.35f)
            SfxEvent.SPRING -> sweep(0.22f, 260.0, 920.0, 0.38f)
            SfxEvent.DEATH -> sweep(0.28f, 180.0, 55.0, 0.45f)
            SfxEvent.GOAL -> arpeggio(0.36f, doubleArrayOf(523.25, 659.25, 783.99), 0.38f)
        }
        return encodeWav16Mono(samples, SAMPLE_RATE_HZ)
    }

    /** Encodes signed 16-bit little-endian mono PCM into a standard 44-byte RIFF/WAVE payload. */
    fun encodeWav16Mono(samples: ShortArray, sampleRate: Int): ByteArray {
        val dataSize = samples.size * 2
        val buf = ByteBuffer.allocate(44 + dataSize).order(ByteOrder.LITTLE_ENDIAN)
        buf.put("RIFF".toByteArray(Charsets.US_ASCII))
        buf.putInt(36 + dataSize)
        buf.put("WAVE".toByteArray(Charsets.US_ASCII))
        buf.put("fmt ".toByteArray(Charsets.US_ASCII))
        buf.putInt(16) // PCM chunk size
        buf.putShort(1) // AudioFormat = PCM
        buf.putShort(1) // Mono
        buf.putInt(sampleRate)
        buf.putInt(sampleRate * 2) // ByteRate
        buf.putShort(2) // BlockAlign
        buf.putShort(16) // BitsPerSample
        buf.put("data".toByteArray(Charsets.US_ASCII))
        buf.putInt(dataSize)
        for (s in samples) buf.putShort(s)
        return buf.array()
    }

    private fun twoTone(durationSec: Float, freq1: Double, freq2: Double, amp: Float): ShortArray {
        val n = (durationSec * SAMPLE_RATE_HZ).toInt()
        val half = n / 2
        return ShortArray(n) { i ->
            val t = i.toDouble() / SAMPLE_RATE_HZ
            val f = if (i < half) freq1 else freq2
            val env = (1f - i.toFloat() / n).coerceIn(0f, 1f)
            (sin(2.0 * PI * f * t) * amp * env * Short.MAX_VALUE).toInt().toShort()
        }
    }

    private fun sweep(durationSec: Float, f0: Double, f1: Double, amp: Float): ShortArray {
        val n = (durationSec * SAMPLE_RATE_HZ).toInt()
        var phase = 0.0
        return ShortArray(n) { i ->
            val frac = i.toDouble() / n
            val f = f0 + (f1 - f0) * frac
            phase += 2.0 * PI * f / SAMPLE_RATE_HZ
            val env = (1.0 - frac).coerceIn(0.0, 1.0)
            (sin(phase) * amp * env * Short.MAX_VALUE).toInt().toShort()
        }
    }

    private fun arpeggio(durationSec: Float, freqs: DoubleArray, amp: Float): ShortArray {
        val n = (durationSec * SAMPLE_RATE_HZ).toInt()
        val seg = (n / freqs.size).coerceAtLeast(1)
        return ShortArray(n) { i ->
            val idx = (i / seg).coerceAtMost(freqs.size - 1)
            val t = i.toDouble() / SAMPLE_RATE_HZ
            val localFrac = (i % seg).toDouble() / seg
            val env = (1.0 - localFrac * 0.55).coerceIn(0.0, 1.0)
            (sin(2.0 * PI * freqs[idx] * t) * amp * env * Short.MAX_VALUE).toInt().toShort()
        }
    }
}

/**
 * SoundPool SFX player backed by procedurally generated WAVs in cacheDir (Part J3).
 */
class SoundManager(context: Context) {
    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(6)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private val soundIds = HashMap<SfxEvent, Int>()
    @Volatile var enabled: Boolean = true

    init {
        val sfxDir = File(context.applicationContext.cacheDir, "sfx").apply { mkdirs() }
        for (event in SfxEvent.entries) {
            runCatching {
                val wavFile = File(sfxDir, "${event.name.lowercase()}.wav")
                if (!wavFile.exists() || wavFile.length() < 44L) {
                    FileOutputStream(wavFile).use { out -> out.write(ProceduralWav.generate(event)) }
                }
                soundIds[event] = soundPool.load(wavFile.absolutePath, 1)
            }.onFailure {
                InkLog.w("SoundManager", "Failed generating SFX $event", it)
            }
        }
    }

    /** Plays [event] if enabled, scaling pitch rate by [rate] (clamped 0.7..1.5). */
    fun play(event: SfxEvent, rate: Float = 1f) {
        if (!enabled) return
        val id = soundIds[event] ?: return
        runCatching {
            soundPool.play(id, 0.9f, 0.9f, 1, 0, rate.coerceIn(0.7f, 1.5f))
        }
    }

    fun release() {
        runCatching { soundPool.release() }
    }
}
