package com.meditationtimer.breath

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.SoundPool
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Everything audible in a breathing session. [prepare] does all the slow work (generating the
 * breath sounds, rendering the spoken words to clips) so that playing a cue later is immediate.
 */
class BreathAudio(private val context: Context, breathVolume: Int, voiceVolume: Int) {

    private val breathGain = breathVolume / 100f
    private val voiceGain = voiceVolume / 100f

    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    private var inhale: AudioTrack? = null
    private var exhale: AudioTrack? = null
    private var tone: AudioTrack? = null
    private var pool: SoundPool? = null
    private val clips = HashMap<String, Int>()

    /** False when text-to-speech could not be used; the caller then falls back to [playTone]. */
    var voiceReady = false
        private set

    suspend fun prepare(pattern: BreathPattern, words: List<String>) {
        withContext(Dispatchers.Default) {
            inhale = track(breathNoise(pattern.inS * 1000L, inhale = true), breathGain)
            exhale = track(breathNoise(pattern.outS * 1000L, inhale = false), breathGain)
            tone = track(softTone(), voiceGain)
        }
        voiceReady = words.isEmpty() || (withTimeoutOrNull(VOICE_TIMEOUT_MS) { prepareVoice(words) } ?: false)
    }

    fun playBreath(isInhale: Boolean) = restart(if (isInhale) inhale else exhale)

    fun playTone() = restart(tone)

    fun say(word: String) {
        val id = clips[word] ?: return
        pool?.play(id, voiceGain, voiceGain, 1, 0, 1f)
    }

    /** Silences everything at once, for pause and stop. */
    fun stopAll() {
        listOf(inhale, exhale, tone).forEach { track ->
            runCatching { track?.takeIf { it.playState == AudioTrack.PLAYSTATE_PLAYING }?.pause() }
        }
        pool?.autoPause()
    }

    fun release() {
        listOf(inhale, exhale, tone).forEach { runCatching { it?.release() } }
        inhale = null; exhale = null; tone = null
        pool?.release()
        pool = null
        clips.clear()
    }

    private fun track(samples: ShortArray, gain: Float): AudioTrack =
        AudioTrack.Builder()
            .setAudioAttributes(attributes)
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(samples.size * 2)
            .build()
            .apply {
                write(samples, 0, samples.size)
                setVolume(gain)
            }

    private fun restart(track: AudioTrack?) {
        track ?: return
        runCatching {
            if (track.playState != AudioTrack.PLAYSTATE_STOPPED) track.stop()
            track.reloadStaticData()
            track.play()
        }
    }

    private suspend fun prepareVoice(words: List<String>): Boolean {
        val dir = File(context.cacheDir, "voice-v1").apply { mkdirs() }
        val files = words.associateWith { File(dir, "${it.lowercase()}.wav") }
        val missing = files.filterValues { !it.exists() }
        if (missing.isNotEmpty() && !synthesize(missing)) return false

        val loaded = CompletableDeferred<Boolean>()
        val pending = ConcurrentHashMap.newKeySet<Int>()
        var allQueued = false
        val soundPool = SoundPool.Builder().setMaxStreams(4).setAudioAttributes(attributes).build()
        pool = soundPool
        soundPool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status != 0) loaded.complete(false)
            pending.remove(sampleId)
            if (allQueued && pending.isEmpty()) loaded.complete(true)
        }
        for ((word, file) in files) {
            val id = soundPool.load(file.path, 1)
            pending += id
            clips[word] = id
        }
        allQueued = true
        if (pending.isEmpty()) loaded.complete(true)
        return loaded.await()
    }

    /** Renders each word to a wav file with the platform's text-to-speech. */
    private suspend fun synthesize(targets: Map<String, File>): Boolean {
        val ready = CompletableDeferred<Int>()
        val tts = TextToSpeech(context.applicationContext) { ready.complete(it) }
        try {
            if (ready.await() != TextToSpeech.SUCCESS) return false
            if (tts.setLanguage(Locale.US) < TextToSpeech.LANG_AVAILABLE) return false
            tts.setSpeechRate(0.9f)

            val done = CompletableDeferred<Boolean>()
            val remaining = ConcurrentHashMap.newKeySet<String>().apply { addAll(targets.keys) }
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String) {}

                override fun onDone(utteranceId: String) {
                    // Written under a temporary name so a half-finished file is never reused.
                    val target = targets[utteranceId] ?: return
                    File(target.path + ".tmp").renameTo(target)
                    remaining.remove(utteranceId)
                    if (remaining.isEmpty()) done.complete(true)
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String) {
                    done.complete(false)
                }
            })
            for ((word, file) in targets) {
                val result = tts.synthesizeToFile(word, null, File(file.path + ".tmp"), word)
                if (result != TextToSpeech.SUCCESS) return false
            }
            return done.await()
        } finally {
            tts.shutdown()
        }
    }

    private companion object {
        const val VOICE_TIMEOUT_MS = 12_000L
    }
}
