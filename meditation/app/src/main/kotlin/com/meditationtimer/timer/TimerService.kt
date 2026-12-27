package com.meditationtimer.timer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.meditationtimer.MainActivity
import com.meditationtimer.R
import com.meditationtimer.data.MeditationDatabase
import com.meditationtimer.data.SessionEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Runs one meditation session: countdown, opening gong, a gong every 5 minutes, three gongs at
 * the end. A foreground service with a wake lock, so it keeps time with the screen off.
 */
class TimerService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var sessionJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private val tone = LoopingSound(scope)
    private val ambient = LoopingSound(scope)

    // Set once the opening gong has sounded; used to save a session that is ended early.
    private var startedAtWall = 0L
    private var startedAtElapsed = 0L
    private var plannedMinutes = 0
    private var moodBefore = ""
    private var noteBefore: String? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> start(
                minutes = intent.getIntExtra(EXTRA_MINUTES, 20),
                countdownSeconds = intent.getIntExtra(EXTRA_COUNTDOWN, 10),
                mood = intent.getStringExtra(EXTRA_MOOD).orEmpty(),
                note = intent.getStringExtra(EXTRA_NOTE),
                toneHz = intent.getIntExtra(EXTRA_TONE_HZ, 0),
                toneVolume = intent.getIntExtra(EXTRA_TONE_VOLUME, 0),
                ambientSounds = Ambient.parse(intent.getStringExtra(EXTRA_AMBIENT)),
                ambientVolume = intent.getIntExtra(EXTRA_AMBIENT_VOLUME, 0),
            )
            ACTION_STOP -> stopEarly()
            // Restarted by the system without an intent: nothing to resume.
            else -> stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun start(
        minutes: Int,
        countdownSeconds: Int,
        mood: String,
        note: String?,
        toneHz: Int,
        toneVolume: Int,
        ambientSounds: Set<Ambient>,
        ambientVolume: Int,
    ) {
        // A previous session may still be ringing out its closing gongs; it is already saved.
        sessionJob?.cancel()
        tone.stopNow()
        ambient.stopNow()
        wakeLock?.takeIf { it.isHeld }?.release()
        plannedMinutes = minutes
        moodBefore = mood
        noteBefore = note
        startedAtElapsed = 0L

        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            buildNotification(),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0,
        )
        val totalMs = minutes * 60_000L
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MeditationTimer:session")
            .apply { acquire(countdownSeconds * 1000L + totalMs + 60_000L) }

        sessionJob = scope.launch {
            val countdownEnd = SystemClock.elapsedRealtime() + countdownSeconds * 1000L
            while (true) {
                val left = countdownEnd - SystemClock.elapsedRealtime()
                if (left <= 0) break
                TimerState.phase.value = Phase.Countdown(((left + 999) / 1000).toInt())
                delay(100)
            }

            gong()
            if (toneHz > 0) tone.start(TONE_SAMPLE_RATE, toneVolume) { toneLoop(toneHz) }
            if (ambientSounds.isNotEmpty()) {
                ambient.start(AMBIENT_SAMPLE_RATE, ambientVolume) { ambientLoop(ambientSounds) }
            }
            startedAtWall = System.currentTimeMillis()
            startedAtElapsed = SystemClock.elapsedRealtime()
            val pendingGongs = ArrayDeque(intervalGongTimes(totalMs))
            while (true) {
                val elapsed = SystemClock.elapsedRealtime() - startedAtElapsed
                if (elapsed >= totalMs) break
                if (pendingGongs.isNotEmpty() && elapsed >= pendingGongs.first()) {
                    pendingGongs.removeFirst()
                    gong()
                }
                TimerState.phase.value = Phase.Running(elapsed, totalMs)
                delay(200)
            }

            tone.fadeOut()
            ambient.fadeOut()
            val id = save(meditatedMs = totalMs, completed = true)
            TimerState.phase.value = Phase.Finished(id, completed = true)
            repeat(3) {
                gong()
                delay(END_GONG_SPACING_MS)
            }
            delay(GONG_TAIL_MS) // let the last gong ring out before the service goes away
            shutDown()
        }
    }

    private fun stopEarly() {
        val job = sessionJob
        if (job == null || !job.isActive) {
            if (TimerState.phase.value !is Phase.Finished) TimerState.phase.value = Phase.Idle
            shutDown()
            return
        }
        // Already finished and ringing out: let the closing gongs play.
        if (TimerState.phase.value is Phase.Finished) return
        job.cancel()
        tone.stopNow()
        ambient.stopNow()
        val meditatedMs = if (startedAtElapsed == 0L) 0L else SystemClock.elapsedRealtime() - startedAtElapsed
        scope.launch {
            TimerState.phase.value = if (meditatedMs >= MIN_SAVED_MS) {
                Phase.Finished(save(meditatedMs, completed = false), completed = false)
            } else {
                Phase.Idle
            }
            shutDown()
        }
    }

    private suspend fun save(meditatedMs: Long, completed: Boolean): Long =
        MeditationDatabase.get(this).sessions().insert(
            SessionEntity(
                startedAt = startedAtWall,
                plannedMinutes = plannedMinutes,
                meditatedSeconds = (meditatedMs / 1000).toInt(),
                completed = completed,
                moodBefore = moodBefore,
                noteBefore = noteBefore,
            )
        )

    private fun gong() {
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        val sessionId = getSystemService(AudioManager::class.java).generateAudioSessionId()
        // A fresh player per strike so the closing gongs can overlap.
        MediaPlayer.create(this, R.raw.gong, attributes, sessionId)?.apply {
            setOnCompletionListener { it.release() }
            start()
        }
    }

    private fun shutDown() {
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        tone.stopNow()
        ambient.stopNow()
        scope.cancel()
        wakeLock?.takeIf { it.isHeld }?.release()
        // Killed mid-session (not after a normal finish): don't leave the UI on a frozen timer.
        if (TimerState.phase.value !is Phase.Finished) TimerState.phase.value = Phase.Idle
        super.onDestroy()
    }

    private fun buildNotification(): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Meditation session", NotificationManager.IMPORTANCE_LOW)
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Meditation in progress")
            .setContentText("$plannedMinutes minutes")
            .setContentIntent(open)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    companion object {
        private const val ACTION_START = "com.meditationtimer.START"
        private const val ACTION_STOP = "com.meditationtimer.STOP"
        private const val EXTRA_MINUTES = "minutes"
        private const val EXTRA_COUNTDOWN = "countdown"
        private const val EXTRA_MOOD = "mood"
        private const val EXTRA_NOTE = "note"
        private const val EXTRA_TONE_HZ = "toneHz"
        private const val EXTRA_TONE_VOLUME = "toneVolume"
        private const val EXTRA_AMBIENT = "ambient"
        private const val EXTRA_AMBIENT_VOLUME = "ambientVolume"
        private const val CHANNEL_ID = "session"
        private const val NOTIFICATION_ID = 1
        private const val END_GONG_SPACING_MS = 3_000L
        private const val GONG_TAIL_MS = 5_000L

        fun start(
            context: Context,
            minutes: Int,
            countdownSeconds: Int,
            moodBefore: String,
            noteBefore: String?,
            toneHz: Int,
            toneVolume: Int,
            ambient: Set<Ambient>,
            ambientVolume: Int,
        ) {
            // Show the countdown immediately rather than waiting for the service to spin up.
            TimerState.phase.value =
                if (countdownSeconds > 0) Phase.Countdown(countdownSeconds) else Phase.Running(0, minutes * 60_000L)
            context.startForegroundService(
                Intent(context, TimerService::class.java)
                    .setAction(ACTION_START)
                    .putExtra(EXTRA_MINUTES, minutes)
                    .putExtra(EXTRA_COUNTDOWN, countdownSeconds)
                    .putExtra(EXTRA_MOOD, moodBefore)
                    .putExtra(EXTRA_NOTE, noteBefore)
                    .putExtra(EXTRA_TONE_HZ, toneHz)
                    .putExtra(EXTRA_TONE_VOLUME, toneVolume)
                    .putExtra(EXTRA_AMBIENT, Ambient.format(ambient))
                    .putExtra(EXTRA_AMBIENT_VOLUME, ambientVolume)
            )
        }

        fun stop(context: Context) {
            context.startService(Intent(context, TimerService::class.java).setAction(ACTION_STOP))
        }
    }
}
