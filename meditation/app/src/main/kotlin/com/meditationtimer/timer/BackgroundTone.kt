package com.meditationtimer.timer

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Frequencies offered for the background tone, in Hz. 0 in the settings means off. */
val TONE_FREQUENCIES = listOf(396, 432, 528, 639)

const val TONE_SAMPLE_RATE = 44_100
private const val LOOP_SECONDS = 4

/**
 * Four seconds of a soft drone at [hz] that loops without a seam: every partial completes a
 * whole number of waves in the loop. A second voice a quarter hertz higher makes it swell
 * slowly instead of sounding like a test tone.
 */
fun toneLoop(hz: Int): ShortArray {
    val n = TONE_SAMPLE_RATE * LOOP_SECONDS
    val wave = DoubleArray(n) {
        val t = it.toDouble() / TONE_SAMPLE_RATE
        sin(2 * PI * hz * t) +
            0.6 * sin(2 * PI * (hz + 0.25) * t) +
            0.18 * sin(2 * PI * 2 * hz * t) +
            0.06 * sin(2 * PI * 3 * hz * t)
    }
    val peak = wave.maxOf { abs(it) }
    return ShortArray(n) { (wave[it] / peak * 0.5 * Short.MAX_VALUE).toInt().toShort() }
}

/** Plays a generated loop continuously, fading in and out so it never starts or stops abruptly. */
class LoopingSound(private val scope: CoroutineScope) {

    private var track: AudioTrack? = null
    private var fade: Job? = null

    /** [generate] makes the loop; it runs off the main thread. */
    fun start(sampleRate: Int, volumePercent: Int, generate: () -> ShortArray) {
        stopNow()
        val target = volumePercent / 100f
        fade = scope.launch {
            val samples = withContext(Dispatchers.Default) { generate() }
            val player = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(samples.size * 2)
                .build()
            track = player
            player.write(samples, 0, samples.size)
            player.setLoopPoints(0, samples.size, -1)
            player.setVolume(0f)
            player.play()
            ramp(player, from = 0f, to = target)
        }
    }

    /** Fades out over a couple of seconds, then releases the player. */
    fun fadeOut() {
        val player = track ?: return
        track = null
        fade?.cancel()
        fade = scope.launch {
            ramp(player, from = null, to = 0f)
            runCatching { player.release() }
        }
    }

    fun stopNow() {
        fade?.cancel()
        fade = null
        runCatching { track?.release() }
        track = null
    }

    private var level = 0f

    private suspend fun ramp(player: AudioTrack, from: Float?, to: Float) {
        val start = from ?: level
        for (step in 1..FADE_STEPS) {
            level = start + (to - start) * step / FADE_STEPS
            runCatching { player.setVolume(level) }
            delay(FADE_MS / FADE_STEPS)
        }
    }

    private companion object {
        const val FADE_MS = 2_000L
        const val FADE_STEPS = 40
    }
}
