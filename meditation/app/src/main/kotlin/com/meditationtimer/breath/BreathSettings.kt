package com.meditationtimer.breath

import android.content.SharedPreferences
import com.meditationtimer.timer.Ambient
import com.meditationtimer.timer.TONE_FREQUENCIES

data class BreathSettings(
    val inS: Int = 4,
    val holdInS: Int = 4,
    val outS: Int = 6,
    val holdOutS: Int = 4,
    val minutes: Int = 5,
    val spokenCues: Boolean = true,
    val spokenCounts: Boolean = true,
    val breathVolume: Int = 60,
    val voiceVolume: Int = 80,
    val vibrate: Boolean = false,
    /** Background tone in Hz; 0 is off. */
    val toneHz: Int = 0,
    val toneVolume: Int = 30,
    val ambient: Set<Ambient> = emptySet(),
    val ambientVolume: Int = 40,
) {
    val pattern: BreathPattern get() = BreathPattern(inS, holdInS, outS, holdOutS)

    fun withPattern(p: BreathPattern) = copy(inS = p.inS, holdInS = p.holdInS, outS = p.outS, holdOutS = p.holdOutS)

    /** Forces every value into its allowed range. */
    fun clamped() = copy(
        inS = inS.coerceIn(IN_RANGE),
        holdInS = holdInS.coerceIn(HOLD_RANGE),
        outS = outS.coerceIn(OUT_RANGE),
        holdOutS = holdOutS.coerceIn(HOLD_RANGE),
        minutes = if (minutes in LENGTHS) minutes else 5,
        breathVolume = breathVolume.coerceIn(0, 100),
        voiceVolume = voiceVolume.coerceIn(0, 100),
        toneHz = if (toneHz in TONE_FREQUENCIES) toneHz else 0,
        toneVolume = toneVolume.coerceIn(0, 100),
        ambientVolume = ambientVolume.coerceIn(0, 100),
    )

    companion object {
        val IN_RANGE = 2..8
        val HOLD_RANGE = 0..8
        val OUT_RANGE = 2..12
        val LENGTHS = listOf(1, 3, 5, 10, 15)
    }
}

class BreathSettingsStore(private val prefs: SharedPreferences) {

    fun load(): BreathSettings {
        val d = BreathSettings()
        return BreathSettings(
            inS = prefs.getInt("in", d.inS),
            holdInS = prefs.getInt("holdIn", d.holdInS),
            outS = prefs.getInt("out", d.outS),
            holdOutS = prefs.getInt("holdOut", d.holdOutS),
            minutes = prefs.getInt("minutes", d.minutes),
            spokenCues = prefs.getBoolean("spokenCues", d.spokenCues),
            spokenCounts = prefs.getBoolean("spokenCounts", d.spokenCounts),
            breathVolume = prefs.getInt("breathVolume", d.breathVolume),
            voiceVolume = prefs.getInt("voiceVolume", d.voiceVolume),
            vibrate = prefs.getBoolean("vibrate", d.vibrate),
            toneHz = prefs.getInt("toneHz", d.toneHz),
            toneVolume = prefs.getInt("toneVolume", d.toneVolume),
            ambient = Ambient.parse(prefs.getString("ambient", "")),
            ambientVolume = prefs.getInt("ambientVolume", d.ambientVolume),
        ).clamped()
    }

    fun save(settings: BreathSettings) {
        val s = settings.clamped()
        prefs.edit()
            .putInt("in", s.inS)
            .putInt("holdIn", s.holdInS)
            .putInt("out", s.outS)
            .putInt("holdOut", s.holdOutS)
            .putInt("minutes", s.minutes)
            .putBoolean("spokenCues", s.spokenCues)
            .putBoolean("spokenCounts", s.spokenCounts)
            .putInt("breathVolume", s.breathVolume)
            .putInt("voiceVolume", s.voiceVolume)
            .putBoolean("vibrate", s.vibrate)
            .putInt("toneHz", s.toneHz)
            .putInt("toneVolume", s.toneVolume)
            .putString("ambient", Ambient.format(s.ambient))
            .putInt("ambientVolume", s.ambientVolume)
            .apply()
    }

    /** Whether the safety text has been shown before the first session. */
    var safetyShown: Boolean
        get() = prefs.getBoolean("safetyShown", false)
        set(value) = prefs.edit().putBoolean("safetyShown", value).apply()

    companion object {
        const val PREFS_NAME = "breath_settings"
    }
}
