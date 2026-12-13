# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Repository shape

This repo's main project is the SourdoughLab Android app under `android/`; everything below describes it. A second, unrelated standalone Android project lives in `meditation/` ("Slow Down", a personal meditation timer, see `meditation/README.md`). There is no desktop or backend module — all code that talks to Claude runs on-device via OkHttp. Product spec lives at `sourdoughlab-claude-code.md` (root, Dutch); module-level setup notes live at `android/README.md`.

## Build & run

All Gradle commands run from `android/`:

```bash
./gradlew assembleDebug          # build debug APK
./gradlew installDebug           # install on connected device/emulator
./gradlew lint                   # Android lint
./gradlew test                   # unit tests (JVM)
./gradlew connectedAndroidTest   # instrumented tests (needs device)
./gradlew :app:compileDebugKotlin  # fastest compile-check loop
```

Android Studio: open the `android/` folder (not the repo root). After every `git pull`, **Sync Gradle first**, then **Make Project** — syncing is mandatory if Compose sources or Gradle files changed; rebuild only if Make hits stale-cache errors.

The Gradle wrapper is not committed. First-time setup runs `gradle wrapper --gradle-version 8.10.2` once (Android Studio offers this automatically), then `./gradlew` works.

## Configuration

`android/local.properties` (gitignored) carries:

- `sdk.dir` — set by Android Studio.
- `ANTHROPIC_API_KEY` — exposed at compile time as `BuildConfig.ANTHROPIC_API_KEY` via a `buildConfigField` in `app/build.gradle.kts`. Empty key is allowed: `ClaudeClient` returns `Result.failure` with a clear message rather than crashing.

## Architecture

### Manual DI in `SourdoughLabApp`

`SourdoughLabApp` (Application class) owns every singleton via `by lazy`: the Room database, the three repositories, and the AI services. Hilt is intentionally not used. To wire a new repository or service, add a `by lazy` property there and reach it from a ViewModel via `(application as SourdoughLabApp).xxx`. ViewModels live in `ui/viewmodel/ViewModels.kt` as a single file of factories — keep new ones there to preserve the manual-DI pattern.

### Two Claude models, picked per surface

`ClaudeClient` is constructed twice in `SourdoughLabApp`:

- **Default Sonnet 4.6** instance (`DEFAULT_MODEL = "claude-sonnet-4-6"`) — backs `AiCoach`, `IgPostGenerator`, `AliquotVision`. The working horse for one-shot generation and image analysis.
- **Opus 4.7** instance (`OPUS_MODEL = "claude-opus-4-7"`) — backs `ChatService` only. Multi-turn troubleshooting needs the deeper model.

If you add a new AI surface, decide which model it uses and route through one of these existing client instances rather than instantiating a third `ClaudeClient`.

`ClaudeClient.sendConversation(turns, system, maxTokens)` is the multi-turn entry point used by chat. `sendText` / `send` delegate to it with a single user turn. The request body is hand-rolled with `org.json` deliberately — Moshi reflection adds R8 keep-rule complexity that wasn't worth it for one call site.

### Room with explicit migrations only

`SourdoughDatabase` is at version 4. Migrations 1→2, 2→3, 3→4 are all explicit `ALTER TABLE` / `CREATE TABLE` statements — there is no `fallbackToDestructiveMigration`. **Any schema change must add a new `Migration(N, N+1)` and bump the version**; do not relax this, since users (the developer included) have real bake history that must survive upgrades. Schemas are exported (`exportSchema = true`).

Current entities: `BakeEntity`, `AliquotReadingEntity`, `StarterFeedingEntity`, `ConversationEntity`, `MessageEntity` (chat). The chat tables (v4) use a `FOREIGN KEY ... ON DELETE CASCADE` from `chat_messages.conversationId` → `conversations.id`.

### Source layout (`app/src/main/kotlin/com/sourdoughlab/`)

- `ai/` — `ClaudeClient` plus the four feature services (`AiCoach`, `AliquotVision`, `ChatService`, `IgPostGenerator`).
- `data/db/` — Room database, DAOs, entities, type converters.
- `data/repo/` — `BakeRepository`, `StarterRepository`, `ChatRepository`. Repositories are the only layer ViewModels touch.
- `ui/nav/` — Single nav host + `Destinations` enum for bottom nav.
- `ui/screens/` — One folder per feature area: `bakes`, `calculator`, `chat`, `climate`, `vagus`.
- `ui/theme/` — Material 3 "warm bread" palette.
- `ui/viewmodel/ViewModels.kt` — All ViewModel factories in one file.

Sources live under `src/main/kotlin/` (not `java/`); the `sourceSets` block in `app/build.gradle.kts` registers this.

## Gotchas

- **Material icons auto-mirroring**: many icons (e.g. `MenuBook`, `ArrowBack`, `List`) moved from `Icons.Outlined.X` to `Icons.AutoMirrored.Outlined.X` in recent `material-icons-extended` versions. If a Kotlin file imports `androidx.compose.material.icons.automirrored.outlined.X`, the call site must use `Icons.AutoMirrored.Outlined.X` — mismatches surface as `Unresolved reference` at compile time.
- **`compileSdk = 35`, `minSdk = 26`, JVM 17**. Don't lower these casually; Compose BOM and Material 3 versions assume them.
- **No backend**. The app talks directly to `https://api.anthropic.com/v1/messages` from the device. There is no proxy to hide the key — `local.properties` is the trust boundary.
- **Climate context**: this is not a generic baking app. Code and copy assume tropical conditions (Aruba, ~28°C year-round) and the-bread-code methodology (stiff starter, low inoculation, aliquot-jar tracking, no cold retard). When making product decisions, read `sourdoughlab-claude-code.md` first — the methodology constraints there override generic sourdough advice.
