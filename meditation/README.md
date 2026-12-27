# Slow Down

A personal, offline Android meditation timer. Standalone Gradle project: it shares nothing with
the SourdoughLab app in `../android/`.

## What it does

- Pick a duration (default 20 minutes, in 5-minute steps from 5 to 120) and a start countdown
  (default 10 seconds, in 5-second steps from 0 to 60). Both are remembered.
- Check in with how you feel: Relaxed, Tense or Nervous overdrive.
- Both check-in and check-out have an optional free-text note, for example for physical
  sensations. Notes show up in the history.
- After the countdown a gong sounds, then again every 5 minutes, and three times at the end.
- Optional background tone during the meditation: a soft generated drone at 396, 432, 528 or
  639 Hz with its own volume. It fades in after the opening gong and out before the closing ones.
- Optional ambient sounds under the session: Waves, Night, Campfire, Forest and Stream, in any
  mix, with one volume. They are synthesised in `timer/Ambient.kt`, not recordings. The same
  picker is in Vagus Res(e)t.
- Check out with how you feel afterwards (or skip).
- The Progress tab shows sessions, total time, day streak, minutes over the last 7 days, how
  often you ended relaxed, and the full history. Tap a history row to delete it.

The screen stays on during the countdown and the session. A session ended early is saved if it lasted at least a minute. The gong plays on the media volume.

## Vagus Res(e)t (paced breathing)

The middle tab is a guided breathing mode: In, Hold, Out, Hold, with a spoken cue, a generated
breath sound and counted holds, and a circle that grows and shrinks with the breath.

- The pattern is four editable lengths (in 2 to 8 s, holds 0 to 8 s, out 2 to 12 s). A hold set
  to 0 is skipped. Presets: Reset 4-4-6-4 and Gentle 4-0-6-0; anything else shows as Custom.
- Session length is 1, 3, 5, 10 or 15 minutes, rounded to whole cycles (5 min of 4-4-6-4 is
  17 cycles, 5:06). The session ends with "Rest".
- Spoken cues, spoken counts, both volumes, vibration and an optional background tone (the
  same 396 to 639 Hz drone as the gong timer) are settings, all remembered.
- Pause silences everything; Resume starts again at the beginning of an In. A phone call pauses
  the session and it only resumes on a tap.
- Sessions are saved in the same history, with their pattern. A session stopped inside its
  first cycle is not saved.

How it works (`breath/`): `BreathPattern.kt` is pure logic. Phase, second, circle size and the
cue schedule are all computed from elapsed time on one monotonic clock (`BreathRun`), by both the
service and the screen, so they cannot drift apart. `BreathSounds.kt` generates the breath noise
at exactly the phase length (kept low and low-passed so it is soft, not hissy). `BreathAudio.kt` renders the words with the phone's text-to-speech
into clips before the session starts, at a lower pitch and with the top end rolled off for a
warmer voice, and plays them with `SoundPool`; without text-to-speech a
soft tone marks each phase change instead. `BreathService.kt` runs the session in the foreground.

## Build

Open the `meditation/` folder in Android Studio and run, or from this folder:

```bash
./gradlew installDebug   # install on a connected phone
./gradlew test           # unit tests
```

## Layout (`app/src/main/kotlin/com/meditationtimer/`)

- `timer/TimerService.kt` runs the gong session as a foreground service with a wake lock, so the
  gongs keep time with the screen off. `TimerState` is the phase the UI observes.
- `data/` holds the Room database (`sessions` table, version 3) and `computeStats`.
- `ui/` holds the Compose screens.

Any schema change needs an explicit Room `Migration` and a version bump so history survives.

The gong is synthesised by `tools/make_gong.py` into `app/src/main/res/raw/gong.wav`. Replace
that file with any recording to change the sound.
