package com.meditationtimer.timer

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh
import kotlin.random.Random

/** Ambient sounds that can be mixed under a session. Stored by [name], so don't rename entries. */
enum class Ambient(val label: String, internal val weight: Double) {
    WAVES("Waves", 1.0),
    NIGHT("Night", 0.55),
    FIRE("Campfire", 0.8),
    FOREST("Forest", 0.8),
    STREAM("Stream", 0.7);

    companion object {
        fun parse(stored: String?): Set<Ambient> =
            stored.orEmpty().split(',').mapNotNull { name -> entries.firstOrNull { it.name == name } }.toSet()

        fun format(sounds: Set<Ambient>): String = sounds.sortedBy { it.ordinal }.joinToString(",") { it.name }
    }
}

const val AMBIENT_SAMPLE_RATE = 22_050
private const val RATE = AMBIENT_SAMPLE_RATE
private const val LOOP_SECONDS = 20
private const val CROSSFADE_SECONDS = 2

/**
 * A 20-second loop of the chosen sounds mixed together. Everything is synthesised (filtered
 * noise plus small events such as chirps, crackles and bubbles), so no recordings are bundled.
 * The end is cross-faded into the beginning, so the loop has no audible seam.
 */
fun ambientLoop(sounds: Set<Ambient>): ShortArray {
    val n = RATE * LOOP_SECONDS
    val fade = RATE * CROSSFADE_SECONDS
    val mix = DoubleArray(n + fade)
    for (sound in sounds) {
        val layer = when (sound) {
            Ambient.WAVES -> waves(mix.size)
            Ambient.NIGHT -> night(mix.size)
            Ambient.FIRE -> fire(mix.size)
            Ambient.FOREST -> forest(mix.size)
            Ambient.STREAM -> stream(mix.size)
        }
        val gain = sound.weight / rms(layer)
        for (i in mix.indices) mix[i] += layer[i] * gain
    }
    val level = rms(mix).coerceAtLeast(1e-9) * 3.5
    return ShortArray(n) { i ->
        val sample = if (i < fade) {
            val f = i.toDouble() / fade
            mix[i] * f + mix[n + i] * (1 - f)
        } else {
            mix[i]
        }
        // tanh keeps the occasional loud crackle or chirp from clipping.
        (tanh(sample / level) * 0.7 * Short.MAX_VALUE).toInt().toShort()
    }
}

private fun rms(samples: DoubleArray): Double = sqrt(samples.sumOf { it * it } / samples.size).coerceAtLeast(1e-9)

/** One-pole low-pass filter. */
private class LowPass(cutoffHz: Double) {
    private var a = coefficient(cutoffHz)
    private var y = 0.0

    fun setCutoff(hz: Double) {
        a = coefficient(hz)
    }

    fun next(x: Double): Double {
        y += a * (x - y)
        return y
    }

    private fun coefficient(hz: Double) = 1 - exp(-2 * PI * hz / RATE)
}

private fun Random.noise() = nextDouble() * 2 - 1

/** Random gaps between events that happen on average [perSecond] times a second. */
private fun Random.gapSamples(perSecond: Double): Int = (-ln(1 - nextDouble()) / perSecond * RATE).toInt() + 1

/** Adds a sine note with a smooth envelope, gliding from [fromHz] to [toHz]. */
private fun note(out: DoubleArray, start: Int, seconds: Double, fromHz: Double, toHz: Double, amp: Double) {
    val length = (seconds * RATE).toInt()
    var phase = 0.0
    for (i in 0 until length) {
        val at = start + i
        if (at >= out.size) return
        val u = i.toDouble() / length
        phase += 2 * PI * (fromHz + (toHz - fromHz) * u) / RATE
        out[at] += sin(phase) * sin(PI * u).pow(2) * amp
    }
}

/** Surf: noise that gets louder and brighter as each wave breaks, then draws back. */
private fun waves(n: Int): DoubleArray {
    val random = Random(11)
    val a = LowPass(300.0)
    val b = LowPass(300.0)
    val rumble = LowPass(90.0)
    fun shape(p: Double) = if (p < 0.3) (p / 0.3).pow(2) else exp(-(p - 0.3) * 4)
    return DoubleArray(n) {
        val t = it.toDouble() / RATE
        // Two wave trains whose periods both fit the loop exactly.
        val swell = (shape((t / 10) % 1) + 0.6 * shape(((t + 3.3) / (20.0 / 3)) % 1)).coerceAtMost(1.0)
        val cutoff = 250 + 1400 * swell
        a.setCutoff(cutoff)
        b.setCutoff(cutoff)
        val x = random.noise()
        b.next(a.next(x)) * (0.12 + 0.88 * swell) + rumble.next(x) * 0.5
    }
}

/** Night: three crickets at different pitches and rhythms over very quiet air. */
private fun night(n: Int): DoubleArray {
    val random = Random(12)
    val air = LowPass(400.0)
    val out = DoubleArray(n) { air.next(random.noise()) * 0.25 }
    fun cricket(hz: Double, everySeconds: Double, offset: Double, pulses: Int, amp: Double) {
        var t = offset
        while (t * RATE < n) {
            repeat(pulses) { pulse -> note(out, ((t + pulse * 0.028) * RATE).toInt(), 0.018, hz, hz, amp) }
            t += everySeconds
        }
    }
    cricket(4300.0, everySeconds = 0.5, offset = 0.0, pulses = 3, amp = 0.25)
    cricket(3700.0, everySeconds = 0.8, offset = 0.21, pulses = 4, amp = 0.12)
    cricket(5100.0, everySeconds = 0.1, offset = 0.05, pulses = 2, amp = 0.04)
    return out
}

/** Campfire: a low, slowly moving roar with small crackles and the odd louder pop. */
private fun fire(n: Int): DoubleArray {
    val random = Random(13)
    val roar = LowPass(120.0)
    val drift = LowPass(0.5)
    val top = LowPass(2000.0)
    val out = DoubleArray(n) {
        val x = random.noise()
        roar.next(x) * 6 * (0.6 + 12 * drift.next(random.noise())).coerceIn(0.3, 1.2) + (x - top.next(x)) * 0.02
    }
    var at = 0
    while (true) {
        at += random.gapSamples(perSecond = 9.0)
        if (at >= n) break
        val length = (RATE * (0.003 + random.nextDouble() * 0.009)).toInt()
        val amp = 0.15 + random.nextDouble().pow(3) * 1.6
        var previous = 0.0
        for (i in 0 until length) {
            if (at + i >= n) break
            val x = random.noise()
            out[at + i] += (x - previous) * amp * exp(-5.0 * i / length)
            previous = x
        }
    }
    return out
}

/** Forest: wind in the leaves, with a few kinds of bird calling now and then. */
private fun forest(n: Int): DoubleArray {
    val random = Random(14)
    val a = LowPass(500.0)
    val b = LowPass(500.0)
    val out = DoubleArray(n) {
        val t = it.toDouble() / RATE
        val gust = 0.5 + 0.3 * sin(2 * PI * t / 10) + 0.2 * sin(2 * PI * t / (20.0 / 3) + 1)
        a.setCutoff(300 + 450 * gust)
        b.setCutoff(300 + 450 * gust)
        b.next(a.next(random.noise())) * (0.4 + 0.6 * gust) * 3
    }
    var at = 0
    while (true) {
        at += random.gapSamples(perSecond = 0.45)
        if (at >= n) break
        val amp = 0.08 + random.nextDouble() * 0.14
        var t = at
        when (random.nextInt(3)) {
            0 -> repeat(2 + random.nextInt(4)) { // falling whistles
                note(out, t, 0.09, 3200.0, 2400.0, amp)
                t += (0.15 * RATE).toInt()
            }
            1 -> repeat(6 + random.nextInt(5)) { i -> // quick trill
                val hz = 4200.0 + if (i % 2 == 0) 200 else -200
                note(out, t, 0.04, hz, hz, amp * 0.8)
                t += (0.055 * RATE).toInt()
            }
            else -> { // two-note call
                note(out, t, 0.15, 3000.0, 3050.0, amp)
                note(out, t + (0.2 * RATE).toInt(), 0.2, 2400.0, 2350.0, amp)
            }
        }
    }
    return out
}

/** Stream: a steady rush of water with many small rising bubbles. */
private fun stream(n: Int): DoubleArray {
    val random = Random(15)
    val high = LowPass(3500.0)
    val low = LowPass(700.0)
    val wobble = LowPass(8.0)
    val out = DoubleArray(n) {
        val x = random.noise()
        (high.next(x) - low.next(x)) * (0.7 + 6 * wobble.next(random.noise())).coerceIn(0.4, 1.0)
    }
    var at = 0
    while (true) {
        at += random.gapSamples(perSecond = 25.0)
        if (at >= n) break
        val hz = 500 + random.nextDouble() * 1300
        note(out, at, 0.025 + random.nextDouble() * 0.045, hz, hz * (1.3 + random.nextDouble() * 0.5), 0.05 + random.nextDouble() * 0.2)
    }
    return out
}
