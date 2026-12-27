# Reverie — Project Context

> **Status:** Milestone 2 Complete (Complete Rituals & Daily Practice System)  
> **Package Name:** `com.reverie.app`  
> **Architecture:** Native Android · Kotlin · Jetpack Compose · Material 3 · Offline-First / Guest-First · Hilt DI

---

## 1. Product Overview

**Reverie** is a calm, editorial, guest-first native Android application focused on manifestation, mindfulness, visualization, journaling, and personal growth. It is built to work offline without requiring authentication.

The application is structured around four primary sections:

1. **Rituals** — Daily intention dashboard, live Room-backed completion ring & streak, 369 Scripting, Custom Ritual Builder, dark obsidian Focus Mode, swipeable Affirmation Cards, 4-4-6 Breathing Timer, AudioTrack Frequency Sound Studio, and AlarmManager Reminders. **(Implemented in Milestone 2)**
2. **Mind Movie** — Vision board gallery and future fullscreen slide playback. *(Milestone 1 placeholder)*
3. **Journal** — Reflective writing across four spaces (*Gratitude*, *Daily Reflection*, *Manifestation*, *Free Write*). *(Milestone 1 placeholder)*
4. **Time Capsule** — Sealed letters and voice notes unlocked at a future date. *(Milestone 1 placeholder)*

---

## 2. Technology Stack & Versions

Defined in [`gradle/libs.versions.toml`](gradle/libs.versions.toml):

- **Gradle Wrapper:** `8.8`
- **Android Gradle Plugin (AGP):** `8.6.1`
- **Kotlin:** `2.0.21` (Compose compiler plugin, `kotlinx.serialization`)
- **KSP:** `2.0.21-1.0.27`
- **SDK Targets:** `minSdk = 26`, `compileSdk = 35`, `targetSdk = 35`, Java/Kotlin target `17`
- **Jetpack Compose BOM:** `2024.12.01` (Material 3, Material Icons Extended, UI Tooling)
- **Navigation Compose:** `2.8.5`
- **Lifecycle / ViewModel Compose:** `2.8.7`
- **Room Database:** `2.6.1` (KSP, `exportSchema = true`, Kotlin codegen enabled, **v2** with `MIGRATION_1_2`)
- **DataStore Preferences:** `1.1.1`
- **Coroutines:** `1.9.0`
- **Hilt DI:** `2.52` + `hilt-navigation-compose:1.2.0`
- **Audio:** Native Android `AudioTrack` (`PCM_16BIT`, stereo, `44.1 kHz`, `AudioFocusRequest`)
- **Notifications:** `AlarmManager.setAndAllowWhileIdle` + `BroadcastReceiver` + `NotificationCompat` + Android 13+ `POST_NOTIFICATIONS`
- **Testing:** JUnit `4.13.2`, Robolectric `4.14.1`, `kotlinx-coroutines-test:1.9.0`, Turbine `1.2.0`, `androidx.room:room-testing:2.6.1`, `androidx.test:core:1.6.1`

---

## 3. Package & Module Structure

All application code lives under `app/src/main/java/com/reverie/app/`:

```text
com.reverie.app/
├── ReverieApplication.kt
├── MainActivity.kt
├── MainViewModel.kt
├── di/
│   └── AppModules.kt                  # Hilt bindings (DB, DataStore, Repos, Scheduler, Storage)
├── core/
│   ├── audio/
│   │   ├── AudioSampleGenerator.kt    # Pure stereo PCM 16-bit oscillator + ramp envelope
│   │   └── FrequencyAudioEngine.kt    # AudioTrack playback, 432/528/6Hz binaural, AudioFocus
│   ├── common/
│   │   ├── AppResult.kt
│   │   └── TimeAndDate.kt             # Locale-safe DateUtils + TimeProvider
│   ├── database/
│   │   ├── ReverieDatabase.kt         # Room v2 (12 entities, schemas 1.json & 2.json)
│   │   ├── DatabaseMigrations.kt      # Explicit MIGRATION_1_2 preserving existing rows
│   │   ├── entity/                    # UserProfile, Ritual*, Vision*, Content entities
│   │   └── dao/                       # Atomic transactions, drafts, history, affirmations
│   ├── datastore/
│   │   └── PreferencesDataSource.kt
│   ├── designsystem/                  # Theme, Palette, Typography, CelestialIllustrations, 10 components
│   ├── navigation/
│   │   ├── ReverieRoutes.kt           # Tabs + 7 hidden-bottom-bar Rituals routes
│   │   └── ReverieNavHost.kt
│   ├── notifications/
│   │   ├── ReminderScheduleCalculator.kt
│   │   └── RitualReminderScheduler.kt # AlarmManager + RitualReminderReceiver
│   └── storage/
│       └── LocalStorageManager.kt
├── data/
│   ├── remote/SyncBoundary.kt         # No-op cloud seam (zero Firebase)
│   └── repositories/
│       ├── RepositoryImpls.kt
│       └── RitualRepositoriesImpl.kt  # RitualRepositoryImpl + AffirmationRepositoryImpl
├── domain/
│   ├── models/
│   │   ├── Models.kt
│   │   └── RitualModels.kt            # RitualType, SessionStatus, DayOfWeekMask, sessionPlans()
│   ├── repositories/Repositories.kt
│   └── usecases/
│       ├── UseCases.kt
│       └── RitualUseCases.kt          # Progress/Streak calculators, Validator, Seeders, CRUD
└── features/
    ├── onboarding/                    # Milestone 1 (unchanged)
    ├── rituals/
    │   ├── RitualsScreen.kt           # Collage-matched dashboard (greeting, peach card, ring + streak)
    │   ├── RitualsViewModel.kt
    │   ├── focus/                     # Obsidian #111116 369 / Scripting Focus Mode
    │   ├── builder/                   # Custom Ritual Builder (55x5, 33x3, 5x1, 369 templates)
    │   ├── history/                   # Manage rituals + completed session & repetition history
    │   ├── affirmations/              # Swipeable HorizontalPager flip cards + favorites + CRUD
    │   ├── breathing/                 # 4-4-6 monotonic elapsedRealtime breathing timer
    │   ├── audio/                     # Frequency Sound Studio (432 Hz, 528 Hz, 6 Hz binaural)
    │   └── reminders/                 # Per-ritual/session reminders & runtime permission UI
    ├── mindmovie/                     # Milestone 1 placeholder
    ├── journal/                       # Milestone 1 placeholder
    ├── timecapsule/                   # Milestone 1 placeholder
    └── settings/                      # Milestone 1 guest profile & DataStore preferences
```

---

## 4. Room Database Schema (Version 2)

Exported schemas:
- [`1.json`](app/schemas/com.reverie.app.core.database.ReverieDatabase/1.json) (26 KB)
- [`2.json`](app/schemas/com.reverie.app.core.database.ReverieDatabase/2.json) (30 KB)

`MIGRATION_1_2` adds backward-compatible columns with defaults to:
- `rituals`: `ritualType`, `promptText`, `affirmationText`, `repetitionsPerSession`, `sessionsPerDay`, `sessionNamesCsv`, `sessionRepetitionsCsv`, `scheduleDaysMask`, `reminderEnabled`, `reminderTimesCsv`, `startDateIso`, `endDateIso`
- `ritual_sessions`: `sessionIndex`, `sessionName`, `targetRepetitions`, `completedRepetitions`, `affirmationSnapshot`, `draftText`, `updatedAtEpochMs`
- `ritual_entries`: `repetitionNumber`

Default seeding (executed once via `EnsureDefaultRitualDataUseCase`):
- Seeds the **369 Scripting** template (`Morning 3×`, `Afternoon 6×`, `Night 9×`) with **zero** completed sessions and **zero** streak.
- Seeds 8 curated affirmations (non-favorite, non-custom) for immediate swipeable card use.

---

## 5. Build & Test Status

- **Debug Build (`assembleDebug`):** PASS (`app/build/outputs/apk/debug/app-debug.apk`, 18 MB, 0 Kotlin warnings).
- **Unit & Robolectric Persistence Tests (`testDebugUnitTest`):** **26/26 PASSED** (0 failures, 0 skipped):
  - `CoreDomainAndNavigationTest` (7/7)
  - `OnboardingAndRitualsViewModelTest` (3/3)
  - `PersistenceVerificationTest` (2/2)
  - `Milestone2RitualsTest` (9/9)
  - `Milestone2PersistenceTest` (5/5 — including draft auto-save/recovery, atomic completion, reminders scheduling/cancellation, affirmations CRUD, explicit `MIGRATION_1_2`, and `FrequencyAudioEngine` focus interruption handling)
- **Android Lint (`lintDebug`):** PASS (0 errors; `ConstantLocale` fixed in Milestone 2; only version update hints and unused launch colors remain).

---

## 6. Pending Features (Future Milestones)

- **Milestone 3 (Mind Movie):** Vision board CRUD, local image picking via `LocalStorageManager`, slide editor, duration controls, optional voiceover, fullscreen slideshow playback.
- **Milestone 4 (Journal):** Four-category writing editor, mood tags, voice notes, monthly pattern visualization.
- **Milestone 5 (Time Capsule):** Sealed letter composer, unlock date scheduler, wax-seal reveal animation, reply threads.
- **Platform Polish:** Optional custom serif/sans font files in `res/font/`, `BOOT_COMPLETED` receiver to reschedule alarms after device reboot, Compose UI instrumentation tests on an emulator/device, optional cloud sync behind `SyncBoundary`.
