package com.meditationtimer.breath

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.meditationtimer.MainActivity
import com.meditationtimer.R
import com.meditationtimer.data.MeditationDatabase
import com.meditationtimer.data.SessionEntity
import com.meditationtimer.timer.AMBIENT_SAMPLE_RATE
import com.meditationtimer.timer.LoopingSound
import com.meditationtimer.timer.TONE_SAMPLE_RATE
import com.meditationtimer.timer.ambientLoop
import com.meditationtimer.timer.toneLoop
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

sealed interface BreathState {
    data object Idle : BreathState
    /** Generating sounds and voice clips; nothing is audible yet. */
    data object Preparing : BreathState
    data class Active(val run: BreathRun) : BreathState
    /** All cycles done; "Rest" has been said. */
    data object Finished : BreathState
}

/** Process-wide breathing state, written by [BreathService] and observed by the UI. */
object BreathSession {
    val state = MutableStateFlow<BreathState>(BreathState.Idle)
}

/**
 * Runs a Vagus Res(e)t session. Like the gong timer it is a foreground service with a wake lock,
 * so the audio carries on with the screen off. Every cue is fired by comparing the session's
 * elapsed time with a fixed schedule; nothing is chained, so nothing drifts.
 */
class BreathService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var job: Job? = null
    private var audio: BreathAudio? = null
    private val tone = LoopingSound(scope)
    private val ambient = LoopingSound(scope)
    private var wakeLock: PowerManager.WakeLock? = null
    private var focusRequest: AudioFocusRequest? = null

    private var settings = BreathSettings()
    private var run: BreathRun? = null
    private var cues: List<Cue> = emptyList()
    /** Index of the next cue to fire, counted from the start of the session across all cycles. */
    private var nextCue = 0
    private var startedAtWall = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> start()
            ACTION_PAUSE -> pause()
            ACTION_RESUME -> resume()
            ACTION_STOP -> stop()
            else -> stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun start() {
        job?.cancel()
        releaseAll()
        settings = BreathSettingsStore(getSharedPreferences(BreathSettingsStore.PREFS_NAME, Context.MODE_PRIVATE)).load()
        val pattern = settings.pattern
        val totalCycles = cyclesFor(settings.minutes, pattern)
        cues = cueSchedule(pattern, settings.spokenCues, settings.spokenCounts)
        run = null

        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            buildNotification(),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0,
        )
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SlowDown:breath")
            .apply { acquire(totalCycles * pattern.cycleMs + PAUSE_ALLOWANCE_MS) }

        job = scope.launch {
            BreathSession.state.value = BreathState.Preparing
            val player = BreathAudio(this@BreathService, settings.breathVolume, settings.voiceVolume).also { audio = it }
            val words = cues.filterIsInstance<Cue.Speak>().map { it.word }.distinct() +
                if (settings.spokenCues) listOf("Rest") else emptyList()
            player.prepare(pattern, words)
            requestFocus()

            startedAtWall = System.currentTimeMillis()
            nextCue = 0
            publish(BreathRun.start(pattern, totalCycles, SystemClock.elapsedRealtime()))
            startBackground()

            while (true) {
                val current = run ?: break
                if (current.paused) {
                    delay(50)
                    continue
                }
                val elapsed = current.elapsedMs(SystemClock.elapsedRealtime())
                if (elapsed >= current.totalMs) break
                while (true) {
                    val at = (nextCue / cues.size) * pattern.cycleMs + cues[nextCue % cues.size].atMs
                    if (at > elapsed) break
                    // After a stall, drop stale cues instead of playing them late and out of step.
                    if (elapsed - at <= MAX_LATE_MS) fire(cues[nextCue % cues.size], player)
                    nextCue++
                }
                delay(TICK_MS)
            }

            tone.fadeOut()
            ambient.fadeOut()
            if (settings.spokenCues) {
                if (player.voiceReady) player.say("Rest") else player.playTone()
            }
            save(durationMs = totalCycles * pattern.cycleMs, completed = true)
            BreathSession.state.value = BreathState.Finished
            delay(REST_TAIL_MS)
            shutDown()
        }
    }

    private fun fire(cue: Cue, player: BreathAudio) {
        when (cue) {
            is Cue.Breath -> player.playBreath(cue.inhale)
            is Cue.Speak -> if (player.voiceReady) player.say(cue.word)
            is Cue.PhaseChange -> {
                if (settings.vibrate) vibrate()
                if (settings.spokenCues && !player.voiceReady) player.playTone()
            }
        }
    }

    private fun pause() {
        val current = run ?: return
        if (current.paused) return
        audio?.stopAll()
        stopBackground()
        publish(current.paused(SystemClock.elapsedRealtime()))
    }

    /** Only ever called from a tap: a session interrupted by a call never restarts by itself. */
    private fun resume() {
        val current = run ?: return
        if (!current.paused) return
        requestFocus()
        nextCue = current.baseCycles * cues.size
        publish(current.resumed(SystemClock.elapsedRealtime()))
        startBackground()
    }

    private fun stop() {
        val current = run
        job?.cancel()
        audio?.stopAll()
        if (BreathSession.state.value !is BreathState.Finished) stopBackground()
        if (BreathSession.state.value is BreathState.Finished) return // already saved, just ringing out
        val elapsed = current?.elapsedMs(SystemClock.elapsedRealtime()) ?: 0L
        scope.launch {
            // A stop inside the very first cycle is not worth a line in the history.
            if (current != null && elapsed >= current.pattern.cycleMs) save(elapsed, completed = false)
            BreathSession.state.value = BreathState.Idle
            shutDown()
        }
    }

    private fun publish(newRun: BreathRun) {
        run = newRun
        BreathSession.state.value = BreathState.Active(newRun)
    }

    private suspend fun save(durationMs: Long, completed: Boolean) {
        MeditationDatabase.get(this).sessions().insert(
            SessionEntity(
                startedAt = startedAtWall,
                plannedMinutes = settings.minutes,
                meditatedSeconds = (durationMs / 1000).toInt(),
                completed = completed,
                moodBefore = "",
                pattern = settings.pattern.label,
            )
        )
    }

    private fun requestFocus() {
        val request = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setOnAudioFocusChangeListener { change ->
                // A phone call or another player took over. Regaining focus does not resume.
                if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) pause()
            }
            .build()
            .also { focusRequest = it }
        getSystemService(AudioManager::class.java).requestAudioFocus(request)
    }

    private fun vibrate() {
        val vibrator = getSystemService(Vibrator::class.java) ?: return
        vibrator.vibrate(VibrationEffect.createOneShot(40, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    /** The optional tone and ambient sounds that play under the breathing. */
    private fun startBackground() {
        val s = settings
        if (s.toneHz > 0) tone.start(TONE_SAMPLE_RATE, s.toneVolume) { toneLoop(s.toneHz) }
        if (s.ambient.isNotEmpty()) ambient.start(AMBIENT_SAMPLE_RATE, s.ambientVolume) { ambientLoop(s.ambient) }
    }

    private fun stopBackground() {
        tone.stopNow()
        ambient.stopNow()
    }

    private fun releaseAll() {
        stopBackground()
        audio?.release()
        audio = null
        focusRequest?.let { getSystemService(AudioManager::class.java).abandonAudioFocusRequest(it) }
        focusRequest = null
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = null
    }

    private fun shutDown() {
        releaseAll()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        releaseAll()
        // Killed mid-session: don't leave the UI on a frozen breathing screen.
        if (BreathSession.state.value !is BreathState.Finished) BreathSession.state.value = BreathState.Idle
        super.onDestroy()
    }

    private fun buildNotification(): Notification {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Breathing session", NotificationManager.IMPORTANCE_LOW)
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Vagus Res(e)t in progress")
            .setContentText(settings.pattern.label)
            .setContentIntent(open)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    companion object {
        private const val ACTION_START = "com.meditationtimer.breath.START"
        private const val ACTION_PAUSE = "com.meditationtimer.breath.PAUSE"
        private const val ACTION_RESUME = "com.meditationtimer.breath.RESUME"
        private const val ACTION_STOP = "com.meditationtimer.breath.STOP"
        private const val CHANNEL_ID = "breath"
        private const val NOTIFICATION_ID = 2
        private const val TICK_MS = 10L
        private const val MAX_LATE_MS = 300L
        private const val REST_TAIL_MS = 2_500L
        private const val PAUSE_ALLOWANCE_MS = 30 * 60_000L

        /** Starts a session with the settings currently stored. */
        fun start(context: Context) {
            BreathSession.state.value = BreathState.Preparing
            context.startForegroundService(Intent(context, BreathService::class.java).setAction(ACTION_START))
        }

        fun pause(context: Context) = send(context, ACTION_PAUSE)
        fun resume(context: Context) = send(context, ACTION_RESUME)
        fun stop(context: Context) = send(context, ACTION_STOP)

        private fun send(context: Context, action: String) {
            context.startService(Intent(context, BreathService::class.java).setAction(action))
        }
    }
}
