package dev.voidcore.voidblocks.audio

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** Every sound in the game is calculated here, so there are no audio files to ship or license. */
internal object Synth {
    const val RATE = 22050

    private fun note(midi: Int) = 440.0 * 2.0.pow((midi - 69) / 12.0)
    private fun samples(seconds: Double) = (seconds * RATE).toInt()

    /** Adds a tone. Writing past the end wraps to the start, which makes loops seamless. */
    private fun DoubleArray.tone(
        at: Double, midi: Int, length: Double, gain: Double, decay: Double,
        attack: Double = 0.004, overtone: Double = 0.25,
    ) {
        val f = 2 * PI * note(midi) / RATE
        val start = samples(at)
        val n = samples(length)
        for (i in 0 until n) {
            val t = i.toDouble() / RATE
            val envelope = min(1.0, t / attack) * exp(-t * decay) * min(1.0, (n - i) / (0.02 * RATE))
            this[(start + i) % size] += gain * envelope * (sin(f * i) + overtone * sin(2 * f * i))
        }
    }

    private fun DoubleArray.toPcm(peak: Double): ShortArray {
        val scale = peak * Short.MAX_VALUE / (maxOf { abs(it) }.takeIf { it > 0 } ?: 1.0)
        return ShortArray(size) { (this[it] * scale).toInt().toShort() }
    }

    fun place(): ShortArray {
        val out = DoubleArray(samples(0.12))
        val noise = Random(1)
        var phase = 0.0
        for (i in out.indices) {
            val t = i.toDouble() / RATE
            phase += 2 * PI * (170 + 190 * exp(-t * 45)) / RATE
            out[i] = sin(phase) * exp(-t * 34) * min(1.0, t / 0.002) * min(1.0, (out.size - i) / 200.0) +
                0.18 * noise.nextDouble(-1.0, 1.0) * exp(-t * 260)
        }
        return out.toPcm(0.6)
    }

    fun pick(): ShortArray =
        DoubleArray(samples(0.06)).apply { tone(0.0, 81, 0.05, 1.0, 70.0) }.toPcm(0.22)

    fun clear(): ShortArray = DoubleArray(samples(0.6)).apply {
        listOf(72, 76, 79, 84).forEachIndexed { i, n -> tone(i * 0.045, n, 0.42, 1.0, 9.0) }
    }.toPcm(0.55)

    fun combo(): ShortArray = DoubleArray(samples(0.6)).apply {
        tone(0.0, 72, 0.55, 1.0, 7.0, overtone = 0.5)
        tone(0.07, 79, 0.48, 0.8, 7.0, overtone = 0.5)
    }.toPcm(0.55)

    /** A quick upward whoosh: the opposite of the thud a piece lands with. */
    fun undo(): ShortArray {
        val out = DoubleArray(samples(0.2))
        var phase = 0.0
        for (i in out.indices) {
            val x = i.toDouble() / out.size
            phase += 2 * PI * (230 + 420 * x * x) / RATE
            out[i] = (sin(phase) + 0.2 * sin(2 * phase)) * sin(PI * x)
        }
        return out.toPcm(0.4)
    }

    fun over(): ShortArray = DoubleArray(samples(1.0)).apply {
        listOf(67, 64, 60).forEachIndexed { i, n -> tone(i * 0.17, n, 0.6, 1.0, 5.0) }
    }.toPcm(0.45)

    /** A calm 32 second loop: soft chords with sparse plucked notes over them. */
    fun music(): ShortArray {
        val bar = 4.0
        val chords = listOf(
            listOf(48, 55, 64, 71), listOf(45, 52, 60, 67), listOf(41, 53, 60, 64), listOf(43, 55, 59, 64),
            listOf(48, 55, 64, 71), listOf(45, 52, 60, 67), listOf(50, 53, 57, 65), listOf(43, 50, 59, 65),
        )
        val melody = listOf(72, 74, 76, 79, 81, 84)
        val random = Random(8)
        val out = DoubleArray(samples(bar * chords.size))
        chords.forEachIndexed { i, chord ->
            chord.forEach { out.tone(i * bar, it, bar + 1.2, 0.30, 0.35, attack = 0.9, overtone = 0.12) }
            for (step in 0 until 8) if (random.nextDouble() < 0.5) {
                out.tone(i * bar + step * bar / 8, melody.random(random), 1.6, 0.26, 3.2, overtone = 0.15)
            }
        }
        return out.toPcm(0.6)
    }

    fun wav(pcm: ShortArray): ByteArray {
        val bytes = pcm.size * 2
        val b = ByteBuffer.allocate(44 + bytes).order(ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()).putInt(36 + bytes).put("WAVEfmt ".toByteArray())
        b.putInt(16).putShort(1).putShort(1).putInt(RATE).putInt(RATE * 2).putShort(2).putShort(16)
        b.put("data".toByteArray()).putInt(bytes)
        pcm.forEach { b.putShort(it) }
        return b.array()
    }
}
