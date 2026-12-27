package com.meditationtimer.breath

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

const val SAMPLE_RATE = 22_050

/**
 * A breath as soft band-passed noise, exactly [durationMs] long so it never needs stretching.
 * Inhale: the band rises 500 to 1500 Hz and the volume swells late. Exhale: the band falls
 * 1000 to 300 Hz and the volume peaks early, then fades for a long time. Both start and end at
 * zero, so there are no clicks.
 */
fun breathNoise(durationMs: Long, inhale: Boolean): ShortArray {
    val n = (durationMs * SAMPLE_RATE / 1000).toInt()
    val (fromHz, toHz) = if (inhale) 500.0 to 1500.0 else 1000.0 to 300.0
    val random = Random(if (inhale) 1 else 2)
    val out = DoubleArray(n)
    // Two state-variable band-pass filters in series.
    var low1 = 0.0; var band1 = 0.0
    var low2 = 0.0; var band2 = 0.0
    val damping = 0.9
    var peak = 1e-9
    for (i in 0 until n) {
        val u = i.toDouble() / n
        val centre = fromHz * (toHz / fromHz).pow(u)
        val f = 2 * sin(PI * centre / SAMPLE_RATE)
        val noise = random.nextDouble() * 2 - 1

        low1 += f * band1
        band1 += f * (noise - low1 - damping * band1)
        low2 += f * band2
        band2 += f * (band1 - low2 - damping * band2)

        val envelope = if (inhale) sin(PI * u.pow(1.5)) else sin(PI * sqrt(u)).pow(1.5)
        out[i] = band2 * envelope
        peak = maxOf(peak, abs(out[i]))
    }
    return ShortArray(n) { (out[it] / peak * 0.6 * Short.MAX_VALUE).toInt().toShort() }
}

/** A short, soft tone used at phase changes when no voice is available. */
fun softTone(): ShortArray {
    val n = SAMPLE_RATE / 4
    return ShortArray(n) {
        val u = it.toDouble() / n
        (sin(2 * PI * 396.0 * it / SAMPLE_RATE) * sin(PI * u).pow(2) * 0.35 * Short.MAX_VALUE).toInt().toShort()
    }
}
