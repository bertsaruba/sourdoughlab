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
- Check out with how you feel afterwards (or skip).
- The Progress tab shows sessions, total time, day streak, minutes over the last 7 days, how
  often you ended relaxed, and the full history. Tap a history row to delete it.

The screen stays on during the countdown and the session. A session ended early is saved if it lasted at least a minute. The gong plays on the media volume.

## Build

Open the `meditation/` folder in Android Studio and run, or from this folder:

```bash
./gradlew installDebug   # install on a connected phone
./gradlew test           # unit tests
```

## Layout (`app/src/main/kotlin/com/meditationtimer/`)

- `timer/TimerService.kt` runs the session as a foreground service with a wake lock, so the
  gongs keep time with the screen off. `TimerState` is the phase the UI observes.
- `data/` holds the Room database (`sessions` table, version 2) and `computeStats`.
- `ui/` holds the Compose screens.

Any schema change needs an explicit Room `Migration` and a version bump so history survives.

The gong is synthesised by `tools/make_gong.py` into `app/src/main/res/raw/gong.wav`. Replace
that file with any recording to change the sound.
