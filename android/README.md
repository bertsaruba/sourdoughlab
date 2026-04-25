# SourdoughLab — Android

Climate-aware sourdough baking app, MVP scaffold.
See `../sourdoughlab-claude-code.md` for the product spec.

## Stack

- Kotlin 2.0 + Jetpack Compose (Material 3)
- Room (SQLite) for offline-first storage
- Navigation Compose with bottom nav
- OkHttp + Moshi for the (later) Claude API + backend calls
- Coil for image loading
- Manual DI (no Hilt) — kept small for MVP

## First-time setup

1. Open this `android/` folder in **Android Studio Ladybug** or newer.
2. Android Studio will offer to install Gradle 8.10.2 + create the wrapper. Accept.
3. Copy `local.properties.example` to `local.properties` and paste your Anthropic API key.
4. Sync Gradle, then Run.

If you'd rather use the CLI: `gradle wrapper --gradle-version 8.10.2` once, then `./gradlew assembleDebug`.

## Project layout

```
app/src/main/kotlin/com/sourdoughlab/
├── SourdoughLabApp.kt        Application class — owns DB + repo singletons
├── MainActivity.kt            Hosts the Compose nav graph
├── ui/
│   ├── theme/                 Material 3 theme (warm bread palette)
│   ├── nav/                   NavGraph + bottom nav destinations
│   └── screens/               One folder per MVP screen (stubbed)
├── data/
│   ├── db/                    Room database, entities, DAOs
│   └── repo/                  Repositories backing the ViewModels
└── ai/
    └── ClaudeClient.kt        Stub — wired to BuildConfig.ANTHROPIC_API_KEY
```

## MVP screen status

| Screen          | Route       | State |
| --------------- | ----------- | ----- |
| Bakes (list)    | `bakes`     | stub  |
| New / Edit Bake | `bakes/new` | stub  |
| Vagus (starter) | `vagus`     | stub  |
| Calculator      | `calculator`| stub  |
| Climate         | `climate`   | stub  |

Next: fill in the Bake Logger screen so Bake #2 (Sun 26 Apr 2026) can be logged.
