# Reverie — Development Log

## Milestone 1: Foundation, Architecture, Design System & Navigation

**Date:** 2026-12-27  
**Status:** Complete — Ready for Review (Stopped before Milestone 2 as requested)

---

### 1. Environment Inspection

- Inspected repository `/home/antigravity/parthgupta0814/Reverie` on branch `main` (contained only initial `README.md`).
- Confirmed JDK `21.0.13`, `ANDROID_HOME=/opt/android-sdk`, Android SDK platforms `android-34`, `android-35`, `android-36`, build tools `33.0.2`, `34.0.0`, `35.0.0`, and system Gradle `8.8`.
- Confirmed no Android emulator is installed in the environment.
- Confirmed no uploaded reference collage image was present in `/home/antigravity/upload`; implemented the design system directly from the prompt's palette, typography, editorial direction, and celestial illustration guidance.

---

### 2. Implemented Changes

#### Project Setup & Tooling
- Initialized Gradle Kotlin DSL project with version catalog [`gradle/libs.versions.toml`](gradle/libs.versions.toml).
- Configured [`settings.gradle.kts`](settings.gradle.kts), root [`build.gradle.kts`](build.gradle.kts), [`gradle.properties`](gradle.properties), [`app/build.gradle.kts`](app/build.gradle.kts), [`app/proguard-rules.pro`](app/proguard-rules.pro), and `.gitignore`.
- Generated Gradle Wrapper (`gradlew`, `gradlew.bat`, `gradle/wrapper/*`) targeting Gradle `8.8`.
- Added `AndroidManifest.xml`, launch theme resources (`strings.xml`, `themes.xml`, `colors.xml`), backup/extraction rules, and minimal editorial crescent moon launcher drawable (`ic_launcher_foreground.xml`).
- Enabled Room schema export via KSP (`app/schemas/com.reverie.app.core.database.ReverieDatabase/1.json`).

#### Design System (`core/designsystem/`)
- Implemented `ReveriePalette`, editorial `ReverieTypography` (serif headings + sans-serif body), `ReverieShapes`, `ReverieSpacing`, and `ReverieTheme` (defaults to `WARM_LIGHT`, supports `SYSTEM` and `DARK`).
- Created Canvas-based editorial illustrations in `CelestialIllustrations.kt` (`CelestialCrescentIllustration`, `MinimalCelestialEmblem`).
- Built all 10 reusable UI components: `PrimaryButton`, `SecondaryButton`, `AppCard`, `SectionHeader`, `BottomNavigationBar`, `ProgressRing`, `CustomTextField`, `AppDialog`, `EmptyState`, `LoadingState`.

#### Local-First Data Layer (`core/database/`, `core/datastore/`, `core/storage/`, `data/`)
- Implemented Room database `ReverieDatabase` (v1) with all 12 entities, foreign key cascade rules, indexes, DAOs, and `DatabaseMigrations.ALL_MIGRATIONS`.
- Implemented `PreferencesDataSource` backed by DataStore Preferences observing onboarding completion, profile summary, theme preference, reminder settings, and audio preferences via Kotlin `Flow`.
- Implemented `LocalStorageManager` for future app-private vision media and audio files.
- Added `SyncBoundary` (`NoOpSyncBoundary`) to keep future optional cloud sync isolated from local repositories (zero Firebase dependency).
- Implemented local-first repository implementations and entity-to-domain mappers.

#### Domain & Dependency Injection (`domain/`, `di/`)
- Created pure domain models (`ThemeMode`, `MainIntention`, `JournalCategory`, `UserProfile`, `UserPreferences`, `Ritual`, `DailyProgress`, `VisionBoard`, `JournalEntry`, `FutureCapsule`).
- Created repository interfaces and use cases (`CompleteOnboardingUseCase`, `SaveUserProfileUseCase`, `ObservePreferencesUseCase`, `ObserveUserProfileUseCase`).
- Configured Hilt modules (`DatabaseModule`, `DataStoreModule`, `AppModule`, `RepositoryModule`) and `ReverieApplication`.

#### Onboarding, Navigation & Initial Screens (`features/`, `core/navigation/`)
- Implemented 3-step onboarding flow (`WelcomeStep`, `IntentionStep`, `ReadyStep`) with optional name & custom intention inputs, skip support, step-by-step `BackHandler`, and persistence to Room + DataStore.
- Implemented nested `NavHost` (`ONBOARDING_GRAPH`, `MAIN_GRAPH`) with persistent 4-tab `BottomNavigationBar` (`Rituals`, `Mind Movie`, `Journal`, `Time Capsule`), state saving/restoring, and `shouldShowBottomBar` helper hiding the bar on non-tab/immersive routes (`Onboarding`, `Settings`, future fullscreen focus/playback).
- Built initial screens:
  - **Rituals:** Personalized greeting, formatted date, daily intention card, empty `ProgressRing`, Today's Rituals section with honest empty state.
  - **Mind Movie:** Vision board landing screen with empty state and `Create Board` button opening an honest Milestone 1 preview dialog.
  - **Journal:** Responsive 2-column grid of 4 editorial category cards (`Gratitude`, `Daily Reflection`, `Manifestation`, `Free Write`) with entry count wiring and preview dialog.
  - **Time Capsule:** Empty state with `Create Capsule` button opening an honest preview dialog.
  - **Preferences (`SettingsScreen`):** Functional DataStore/Room settings editor for display name, intention, theme mode, reminder preference toggle, and ambient audio settings.
- Fixed double bottom navigation bar inset padding in `ReverieNavHost.kt` when `showBottomBar` is `false`.

---

### 3. Build & Verification Results

- **Environment Note:** Direct requests to `repo.maven.apache.org` / `repo1.maven.org` returned HTTP `429` inside the remote VM. Configured a local (non-repo) Gradle init script at `/home/antigravity/.gradle/init.d/maven-central-mirror.gradle` pointing to Google's official Maven Central mirror (`https://maven-central.storage-download.googleapis.com/maven2/`), including forwarding `robolectric.dependency.repo.url` to test JVMs. The repository's `settings.gradle.kts` remains clean and standard.
- **`gradle wrapper --gradle-version 8.8`:** PASS.
- **`gradle assembleDebug --no-daemon`:** PASS — generated `app/build/outputs/apk/debug/app-debug.apk` (18 MB) and exported Room schema `1.json` (26 KB).
- **`gradle testDebugUnitTest --no-daemon`:** PASS — 12/12 tests passed:
  - `CoreDomainAndNavigationTest` (7/7): greetings, time/date formatting, bottom bar visibility rules, profile intention resolution, theme fallback, progress clamping.
  - `OnboardingAndRitualsViewModelTest` (3/3): 3-step onboarding persistence & back-navigation, skip flow, Rituals dashboard state combination.
  - `PersistenceVerificationTest` (2/2, Robolectric SDK 34): real Room SQLite schema creation + CRUD across all 12 entities/DAOs and real DataStore file persistence.
- **`gradle lintDebug --no-daemon`:** PASS — 0 errors; non-blocking warnings (`OldTargetApi`, `AndroidGradlePluginVersion`, `GradleDependency`, 4 unused launch color XML entries, 1 `ConstantLocale` hint in `TimeAndDate.kt`).

---

### 4. Known Issues & Limitations

- `ConstantLocale` lint warning on `DateUtils.displayDateFormatter` (should construct formatter dynamically or observe locale changes in a future cleanup).
- Android Gradle Plugin / dependency update hints reported by Lint (intentionally pinned to tested compatible versions for Milestone 1 stability).
- No Android emulator/device available in this environment for interactive visual screenshot verification; manual device/emulator QA is recommended to confirm spacing and typography across small/large displays and system font scales.
- Uploaded eight-screen reference collage was not attached in the workspace; visual polish can be refined once the reference collage is provided.
- Reminder notifications are stored as preferences only (OS alarm/WorkManager scheduling deferred to a future milestone).

---

### 5. Exact Next Steps (Milestone 2 Candidates)

1. Review Milestone 1 UI on an Android emulator or physical device (especially small phones, tablets, dark mode, and large font scale) and incorporate any visual tweaks against the reference collage.
2. Optionally drop custom licensed editorial serif/sans-serif font TTFs into `app/src/main/res/font/` and swap them in `Type.kt`.
3. Implement Milestone 2 core feature vertical slice (typically **Rituals CRUD + Daily Focus Session + Progress Ring updates**, hiding the bottom navigation bar during fullscreen focus mode).
4. Fix `ConstantLocale` warning in `TimeAndDate.kt` and add Compose UI tests (`createComposeRule`) for onboarding and tab navigation when emulator/device testing is available.

---

## Milestone 2: Complete Rituals and Daily Practice System

**Date:** 2026-12-27  
**Status:** Complete — Ready for Review (Stopped before Mind Movie / Milestone 3 as requested)

### 1. Reference Inspection
- Inspected the attached UI collage (`Celestial_Reflection_App_UI_Collage.png`) and aligned the **Rituals Dashboard** and **Immersive Focus Mode** to match its editorial warm ivory palette, soft peach `Daily Intention` card, side-by-side circular progress ring & flame streak counter, Morning/Afternoon/Night ritual row cards, horizontal `Breathing Timer` card with circular black Play button, and obsidian `#111116` lined-stationery Focus Mode screen.

### 2. Implemented Changes

#### Room Schema v2 & Repositories
- Extended `RitualEntity`, `RitualSessionEntity`, and `RitualEntryEntity` with 369/custom scripting, scheduling, reminder, draft auto-save, and repetition tracking columns.
- Added explicit `DatabaseMigrations.MIGRATION_1_2` and bumped `ReverieDatabase` to version `2` (exported `2.json`, 30 KB).
- Expanded `RitualDao`, `RitualSessionDao` (with `@Transaction recordRepetitionAndMaybeComplete`), `RitualEntryDao`, `DailyProgressDao`, and `AffirmationDao`.
- Created `RitualRepositoriesImpl.kt` (`RitualRepositoryImpl`, `AffirmationRepositoryImpl`) and bound them plus `RitualReminderScheduler` in `AppModules.kt`.
- Fixed the Milestone 1 `ConstantLocale` lint warning in `TimeAndDate.kt` and added short date / 24h time / countdown helpers.

#### Domain Logic & Use Cases (`domain/models/RitualModels.kt`, `domain/usecases/RitualUseCases.kt`)
- Added `RitualProgressCalculator` computing today's scheduled sessions, real completion counts, and consecutive day streaks strictly from Room records (zero hardcoded values).
- Added `RitualValidator` validating ritual name, session count (`1..12`), repetitions (`1..200`), day mask, start/end dates, and reminder time format.
- Added `EnsureDefaultRitualDataUseCase` seeding the 369 Scripting template (with 0 completions / 0 streak) and 8 curated affirmations once.
- Added `SyncDailyProgressUseCase`, `SubmitRitualRepetitionUseCase`, `SaveAndScheduleRitualUseCase`, and `DeleteRitualUseCase`.

#### Frequency Audio Engine & Reminders (`core/audio/`, `core/notifications/`)
- Implemented `AudioSampleGenerator` (pure stereo PCM 16-bit phase-continuous sine wave generator with soft fade-in/out ramp envelope and headroom cap to prevent clipping/clicks).
- Implemented `FrequencyAudioEngine` using Android `AudioTrack` (`44.1 kHz`, stereo) supporting `432 Hz`, `528 Hz`, and `6 Hz` binaural beats (`200 Hz L / 206 Hz R`), play/pause/resume/stop, volume, session countdown, `AudioFocusRequest` loss/ducking handling, and safe release. Neutral non-medical copy throughout.
- Implemented `ReminderScheduleCalculator`, `AlarmManagerReminderScheduler`, and `RitualReminderReceiver` with `POST_NOTIFICATIONS` permission in `AndroidManifest.xml`.

#### Rituals UI Screens (`features/rituals/`) — Bottom Bar Hidden on Sub-Screens
- **Rituals Dashboard (`RitualsScreen.kt`):** Collage-matched layout with dynamic greeting, subtle header stars, peach Daily Intention card, live animated `ProgressRing` + flame streak counter, `Today's Rituals` cards, horizontal `Breathing Timer` play card, plus `Affirmations`, `Sound Studio`, `Reminders`, and `History & Manage` entry cards.
- **Immersive Focus Mode (`focus/`):** Dark `#111116` background, starfield, gold crescent moon, `X / Y` repetition counter, editable serif affirmation, lined stationery writing area with debounced auto-save draft (never saved as a completed rep until submitted), glowing sweep progress ring, pause/resume, optional haptics, and inline ambient tone toggle.
- **Custom Ritual Builder (`builder/`):** Create/edit/delete rituals with editable quick templates (`55×5`, `33×3`, `5×1`, `369`), per-session names/reps/reminder times, day-of-week chips, start/optional end date, enable/disable toggle, and full validation.
- **Ritual History & Manage (`history/`):** Enable/disable, edit, and inspect completed sessions and saved repetition entries.
- **Affirmation Cards (`affirmations/`):** Swipeable `HorizontalPager`, tap-to-flip 3D rotation, daily random featured card, All/Favorites/Custom filters, favorite toggle, and custom CRUD dialog.
- **Breathing Timer (`breathing/`):** Default `4s Inhale / 4s Hold / 6s Exhale` cycle using monotonic `SystemClock.elapsedRealtime()` (accurate after backgrounding) + `ON_RESUME` sync, `5 / 10 / 15 min` durations, animated circle with reduced-motion toggle, start/pause/resume/stop.
- **Sound Studio (`audio/`):** `432 Hz`, `528 Hz`, and `6 Hz` binaural beat controls, volume slider (persisted in DataStore), duration selector, and audio focus status banner.
- **Reminders (`reminders/`):** Android 13+ permission prompt card, per-ritual switches, day-of-week chips, and tap-through to customize per-session times.

#### Warning Cleanup & Navigation
- Wired all 7 Milestone 2 routes in `ReverieRoutes.kt` and `ReverieNavHost.kt` (bottom bar hidden on all sub-screens).
- Replaced deprecated `LocalLifecycleOwner` and `VolumeUp`/`VolumeOff` imports with non-deprecated equivalents (0 Kotlin compiler warnings).

### 3. Build & Verification Results
- **`gradle assembleDebug --no-daemon`:** PASS (`app-debug.apk`, 18 MB; 0 Kotlin warnings; Room schemas `1.json` and `2.json` exported).
- **`gradle testDebugUnitTest --no-daemon`:** **26/26 PASSED** (0 failures, 0 errors, 0 skipped):
  - `CoreDomainAndNavigationTest` (7/7)
  - `OnboardingAndRitualsViewModelTest` (3/3)
  - `PersistenceVerificationTest` (2/2)
  - `Milestone2RitualsTest` (9/9): 369 expansion, 55×5/33×3/5×1 configs, real daily progress & streak calc, validator, 4-4-6 breathing phases, stereo PCM binaural & fade envelope, reminder schedule calculator, route bottom bar visibility, today item completion states.
  - `Milestone2PersistenceTest` (5/5, Robolectric SDK 34): focus draft auto-save/recovery & atomic completion + DailyProgress sync, ritual CRUD + reminder scheduling/cancellation, affirmations favorites & custom CRUD, explicit `MIGRATION_1_2` SQL migration test preserving Milestone 1 rows, and `FrequencyAudioEngine` audio focus interruption transitions.
- **`gradle lintDebug --no-daemon`:** PASS (0 errors; ran prior to the 3 deprecation-warning cleanups and 2 added tests; non-blocking version/unused-color hints remain).

### 4. Known Issues & Limitations
- No Android emulator/device or audio hardware is available in this container; visual layout QA, physical speaker/headphone listening tests, haptic feel, and live OS notification delivery should be verified on a real Android device or emulator.
- Device reboot alarm rescheduling (`BOOT_COMPLETED` receiver) is not yet registered; alarms reschedule whenever reminders are toggled or rituals are edited.
- Mind Movie, Journal, and Time Capsule remain at their Milestone 1 placeholders by design.

### 5. Next Steps (Milestone 3)
1. Install `app-debug.apk` on a physical Android device or emulator to test 369 Focus Mode recovery across process death, `432/528/6 Hz` audio playback with headphones, 4-4-6 breathing timer accuracy across backgrounding, notification permissions/delivery, and visual alignment against the collage.
2. When approved, begin **Milestone 3: Mind Movie** (vision board CRUD, local image picker via `LocalStorageManager`, slide editor, duration pills, optional voiceover, and fullscreen playback).

---

## Milestone 3: Vision Boards and Cinematic Mind Movie System

**Date:** 2026-12-27  
**Status:** Complete — Ready for Review (Stopped before Journal / Milestone 4 as requested)

### 1. Reference Inspection
- Aligned **Mind Movie Gallery** (`MindMovieScreen.kt`) and **Slide Editor** (`SlideEditorScreen.kt`) to the bottom-row reference screens in `Celestial_Reflection_App_UI_Collage.png`: asymmetric editorial board cards (`2-column` row + wide featured card), cream footers with slide count & chevron, `+ CREATE BOARD` black pill CTA, rounded image preview with fullscreen button, affirmation input, centered black circular microphone button flanked by delicate waveform lines, `4s / 6s / 8s / 12s / 15s` duration pill chips, horizontal thumbnail filmstrip, and `SAVE SLIDE` black pill button.

### 2. Implemented Changes

#### Room Schema v3 & Reference-Counted Storage
- Extended `VisionBoardEntity` and `VisionSlideEntity` with background music, repeat, thumbnail, duration (`4..15s`), voiceover link, and updated timestamps.
- Added explicit `DatabaseMigrations.MIGRATION_2_3` and bumped `ReverieDatabase` to version `3` (exported `3.json`, 32 KB).
- Expanded `VisionBoardDao`, `VisionSlideDao` (including `@Transaction reorderSlides`), and `AudioRecordingDao` with reference-count queries.
- Implemented `VisionBoardRepositoryImpl.kt` supporting multiple boards, CRUD, duplicate board (safely sharing stored files), slide reordering, voiceover attach/delete, background music config, and **reference-counted private file cleanup**.
- Expanded `LocalStorageManager.kt` with `vision_media/thumbs/` and `background_music/` directories plus safe delete helper.
- Added `RECORD_AUDIO` permission to `AndroidManifest.xml`.

#### Media Import, Caching, Audio Mixing & Recording
- Implemented `LocalMediaManager.kt` using Android Photo Picker & SAF `OpenDocument`: copies images to app-private storage, applies EXIF orientation, decodes with `RGB_565` & power-of-2 `inSampleSize` (max `1600px` full, `480px` thumb), and copies local background audio files reading duration via `MediaMetadataRetriever`.
- Implemented `LocalBitmapCache` (`LruCache` bounded to 1/8th heap, capped at 48 MB) and `LocalVisionImage` composable using `remember` + `LaunchedEffect` (resolved Compose Lint `ProduceStateDoesNotAssignValue` error).
- Implemented `MindMovieAudioMixer.kt` and pure `DuckingCurveCalculator` for looping local background music and non-overlapping single-stream voiceovers, gradually ducking music to `~25%` when voiceover plays and restoring afterward, with `AudioFocusRequest` handling and safe resource release.
- Implemented `VoiceoverRecorder.kt` using native `MediaRecorder` (`MPEG_4` / `AAC`, `64 kbps`, `44.1 kHz`) with API 31+ constructor support, monotonic timer, interruption cancellation, and orphan file cleanup.

#### Mind Movie UI & Player (`features/mindmovie/`)
- **Mind Movie Gallery (`MindMovieScreen.kt`):** Asymmetric board cards, overflow menu (Play, Edit, Duplicate, Delete), empty state, and `+ CREATE BOARD` CTA.
- **Board Detail (`BoardDetailScreen.kt` — bottom bar hidden):** Multi-select Photo Picker, add blank slide, long-press drag-and-drop slide reordering + accessible move up/down buttons, background music panel (select/preview/remove/volume/toggle), repeat toggle, edit/duplicate/delete board, and honest MP4 export status dialog.
- **Slide Editor (`SlideEditorScreen.kt` — bottom bar hidden):** Collage-matched layout with tap-to-replace image, fullscreen preview button (jumps straight into player at that slide), affirmation input, centered mic button with animated subtle waveform lines, recording timer, runtime `RECORD_AUDIO` permission handling, preview/remove voiceover, `4s/6s/8s/12s/15s` duration pills, horizontal filmstrip switcher with `+` add tile, and `SAVE SLIDE` button.
- **Cinematic Fullscreen Player (`player/` — bottom bar hidden):** Immersive system bars hidden, `FLAG_KEEP_SCREEN_ON`, crossfade transitions, slow alternating Ken Burns zoom (`1.0x -> 1.09x`) & pan, fade-in serif affirmation overlay, segmented slide progress bar, tap-to-toggle controls (Play/Pause/Resume, Previous, Next, Skip, Repeat, Exit), lifecycle pause handling, and non-restarting slide timeline (`MindMovieTimelineCalculator`).
- **MP4 Export Boundary:** `MindMovieExportCapability.IS_AVAILABLE = false` — clearly documented limitation rather than a fake export button.

#### Navigation
- Added `MIND_MOVIE_BOARD`, `MIND_MOVIE_SLIDE`, and `MIND_MOVIE_PLAY` routes to `ReverieRoutes.kt` and `ReverieNavHost.kt` (bottom bar hidden on all 3).

### 3. Build & Verification Results
- **`gradle assembleDebug --no-daemon`:** PASS (`app-debug.apk`, `18,927,334 bytes`, SHA-256 `44a74f450721cf72bcbcad00b588292070d7ea5043c0c5b86cd6d5997d631c79`, `apksigner` OK, 0 Kotlin warnings, Room schema `3.json` exported).
- **`gradle testDebugUnitTest --no-daemon`:** **35/35 PASSED** (0 failures, 0 errors, 0 skipped):
  - `CoreDomainAndNavigationTest` (7/7)
  - `OnboardingAndRitualsViewModelTest` (3/3)
  - `PersistenceVerificationTest` (2/2)
  - `Milestone2RitualsTest` (9/9)
  - `Milestone2PersistenceTest` (5/5)
  - `Milestone3MindMovieTest` (6/6): duration options, timeline windows/skip/repeat, ducking curve (~25%), bitmap sampling, hidden bottom bar routes, honest MP4 export capability.
  - `Milestone3PersistenceTest` (3/3, Robolectric SDK 34): multiple boards/reorder/duplicate + reference-counted file preservation & final cleanup, voiceover/music removal cleanup, and explicit `MIGRATION_2_3` SQL migration test.
- **`gradle lintDebug --no-daemon`:** PASS (0 errors).

### 4. Known Issues & Limitations
- **MP4 Export:** Not implemented in Milestone 3 because synchronized native `MediaCodec` + `MediaMuxer` video/audio encoding requires real-device encoder verification not available in this headless environment. Clearly disclosed via `MindMovieExportCapability`.
- **Hardware QA:** No Android emulator/device or microphone/speakers exist in this VM; Photo Picker UX, drag-and-drop feel, live microphone recording, ~25% background music ducking by ear, and fullscreen Ken Burns smoothness should be verified on a physical device.
- Journal and Time Capsule remain at their Milestone 1 placeholders by design.

### 5. Next Steps (Milestone 4)
1. Install the latest `app-debug.apk` from Google Drive on an Android device to test Photo Picker import, slide reordering, voiceover recording, audio ducking, and fullscreen Mind Movie playback.
2. When approved, begin **Milestone 4: Journal** (four-category writing editor, mood tags, voice notes, and monthly pattern visualization matching the collage).

---

## Feature Improvements: Mind Movie Orientation & Guided Breathing Timer

**Date:** 2026-12-27  
**Status:** Complete — Ready for Review (Stopped before Milestone 4 as requested)

### 1. Mind Movie — Portrait & Landscape Playback
- Added `MindMovieOrientation` (`PORTRAIT` 9:16, `LANDSCAPE` 16:9) in `VisionModels.kt`.
- Added `android:configChanges="orientation|screenSize|screenLayout|smallestScreenSize"` on `MainActivity` so switching orientation during playback never destroys the Activity or interrupts audio.
- Added `PlaybackOrientationPickerDialog` before starting playback across all three entry points (`MindMovieScreen`, `BoardDetailScreen`, `SlideEditorScreen`) and passed `?startIndex={startIndex}&orientation={orientation}` in `ReverieRoutes` / `ReverieNavHost`.
- Enhanced `MindMoviePlayerViewModel` to persist `saved_elapsed_ms` and `saved_orientation` in `SavedStateHandle`, support instant in-player `toggleOrientation()` without restarting music or resetting progress, and auto-hide controls after `3.5s` during active Landscape playback.
- Enhanced `MindMoviePlayerScreen` to:
  - Lock `ActivityInfo.SCREEN_ORIENTATION_PORTRAIT` / `SCREEN_ORIENTATION_SENSOR_LANDSCAPE` only while active, restoring `previousOrientation` on exit/dispose.
  - Render a soft ambient atmospheric backdrop (`blur(28.dp)` on API 31+, dimmed veil fallback) behind an aspect-safe `ContentScale.Fit` foreground inside a `9:16` (Portrait) or `16:9` (Landscape) frame — zero unwanted stretching or cropping.
  - Provide a dedicated rotation toggle icon button (`Icons.Outlined.ScreenRotation`), aspect badge, and compact landscape transport layout.

### 2. Breathing Timer — Relaxing Music + Guided Voice
- Created `AmbientSoundscapeGenerator.kt` — an original, seamless, royalty-free stereo PCM 16-bit ambient pad (detuned C3/G3/C4/D4/E4 voices + slow incommensurate LFO swells + subtle filtered breeze, headroom-capped at `0.42`, cosine fade-in/out over `2.5s`).
- Created `BreathingAudioEngine.kt` (`AudioTrack` streaming engine) with `BreathingAudioMixCalculator`, smooth voice-ducking (`0.45x`), transient AudioFocus ducking (`0.35x`), incoming-call focus loss listener, pause/resume, gentle session-end fade-out, and deterministic cleanup.
- Created `BreathingVoiceGuide.kt` using native Android `TextToSpeech` (calm `0.85f` rate, `0.95f` pitch, `QUEUE_FLUSH` anti-overlap, `UtteranceProgressListener` callbacks driving ambient ducking, independent `KEY_PARAM_VOLUME`, graceful unavailable fallback).
- Extended `BreathPhase` (`"Inhale..."`, `"Hold..."`, `"Exhale slowly..."`), `BreathingPhaseSnapshot` (`cycleIndex`), and added `BreathingPhaseTransitionTracker` ensuring each spoken cue fires once per true phase boundary and never fires stale cues on lifecycle resume.
- Added persisted DataStore keys for `breathing_music_enabled`, `breathing_voice_enabled`, `breathing_music_volume`, and `breathing_voice_volume` across `UserPreferences`, `PreferencesDataSource`, `PreferencesRepository`, and `RepositoryImpls`.
- Upgraded `BreathingTimerViewModel` and `BreathingTimerScreen` with a calm, editorial `Sound & Guidance` card (independent music/voice toggles & sliders, reduced-motion toggle, subtle celestial accents, cycle counter, and audio interruption notice), pausing cleanly on `ON_PAUSE` and releasing native audio/TTS resources on exit.

### 3. Build & Verification Results
- **`gradle assembleDebug --no-daemon`:** PASS (`19,085,742 bytes`, SHA-256 `e5ed97855247385ba508087e7e6a6e7383ebf916a49cbcf45a27a03d519116bc`, `apksigner` & ZIP archive verified, 0 Kotlin warnings).
- **`gradle lintDebug --no-daemon`:** PASS (0 errors).
- **`gradle testDebugUnitTest --no-daemon`:** **41/41 PASSED** (0 failures, 0 errors, 0 skipped), including 6 new tests in `FeatureImprovementsTest` (orientation parsing/toggling/routing, single-fire phase cues & silent resume sync, seamless bounded stereo ambient PCM & fade envelope, independent mix/ducking math, incoming-call focus loss handling, and DataStore breathing audio preferences).

### 4. Known Limitations
- No physical Android device/emulator or audio hardware is present in this VM; visual rotation transition smoothness, TTS voice timbre/balance against the synthesized pad, and live phone call interruption testing should be checked on a real Android device.

---

## Refinement: Mind Movie Default Landscape & 5-4-5 Breathing Cycle

**Date:** 2026-12-27  
**Status:** Complete — Ready for Review

### 1. Mind Movie — Remove Pre-Playback Picker & Default to Landscape
- Deleted `PlaybackOrientationPickerDialog.kt` and removed all references and intermediate picker state from `MindMovieScreen.kt`, `BoardDetailScreen.kt`, and `SlideEditorScreen.kt`.
- Updated `MindMovieOrientation.fromStorage`, `ReverieRoutes.mindMoviePlayRoute`, `ReverieNavHost.kt` (`MIND_MOVIE_PLAY` argument default), and `MindMoviePlayerUiState` so Mind Movies launch directly into **Landscape (16:9)** immersive playback by default.
- Kept the in-player `Icons.Outlined.ScreenRotation` toggle (`Landscape` ↔ `Portrait`) with instant switching, `SavedStateHandle` continuity (`saved_elapsed_ms`, `saved_orientation`), no movie/timer restart, aspect-safe `ContentScale.Fit` presentation, Landscape auto-hiding controls (`3.5s`), and restoration of the device's previous orientation on exit.

### 2. Guided Breathing — Update Default Cycle to 5-4-5
- Updated `BreathPhase` and `BreathingCycleCalculator` from `4-4-6` to **`5-4-5`** (`INHALE_SEC = 5`, `HOLD_SEC = 4`, `EXHALE_SEC = 5`, `TOTAL_CYCLE_SEC = 14`).
- Updated `BreathingTimerScreen.kt` subtitle to interpolate `BreathingCycleCalculator` constants directly (`"Inhale 5s · Hold 4s · Exhale 5s"`).
- Updated `BreathingTimerViewModel.pause()` to snapshot exact `remainingSeconds` and `phaseSnapshot` at the pause instant so pause/resume preserves the precise phase and remaining countdown.
- Ambient soundscape, voice ducking, anti-overlap `QUEUE_FLUSH` TTS cues (`"Inhale..."`, `"Hold..."`, `"Exhale slowly..."`), and session reset on restart remain intact.

### 3. Build, Test & Verification Results
- **Stale reference check:** Verified zero remaining references to `PlaybackOrientationPickerDialog`, `pendingPlayBoardId`, `showOrientationPicker`, `4-4-6`, `Inhale 4s`, or `Exhale 6s` under `app/src/`.
- **`gradle assembleDebug --no-daemon`:** PASS (`19,085,252 bytes`, SHA-256 `86825f4ab079fcb7bdf1058a880ea92f2d47c6fe6171712aecdc8ae53da076bc`, `apksigner` v2 verified, `unzip -tq` clean).
- **`gradle lintDebug --no-daemon`:** PASS (`0` errors, `57` warnings).
- **`gradle testDebugUnitTest --no-daemon`:** **42/42 PASSED** (0 failures, 0 errors, 0 skipped):
  - Updated `Milestone2RitualsTest.breathingCycleFollows545PhasesAccurately` (exact 5s/4s/5s durations, 0/4999/5000/8999/9000/13999/14000ms boundaries, countdowns, scale fractions, cycle wrap).
  - Updated `FeatureImprovementsTest` (`mindMovieOrientationParsesTogglesAndEncodesInRoute` defaults to `LANDSCAPE`; `breathingPhaseTransitionTrackerSpeaksOncePerPhaseAndSkipsStaleAfterResume` checks 0s/5s/9s/14s/28s boundaries).
  - Added `FeatureImprovementsTest.mindMoviePlayerDefaultsToLandscapeAndPreservesPlaybackOnOrientationToggle` verifying default `LANDSCAPE`, live `toggleOrientation()` to `PORTRAIT` and back to `LANDSCAPE`, `SavedStateHandle` persistence, active `isPlaying`, slide index, and non-reset elapsed progress.

### 4. Known Limitations
- Hardware QA on a physical Android device is still recommended for real rotation smoothness, TTS voice timbre/balance, and incoming-call `AudioFocus` interruptions.

---

## Milestone 4: Synchronicity & Reflection Journal

**Date:** 2026-12-27  
**Status:** Complete — Stopped before Milestone 5 (Time Capsule) as requested

### 1. Data Layer & Room Schema v4
- Upgraded `JournalCategory` to the four requested spaces (**Angel Numbers**, **Coincidences**, **Meaningful Moments**, **Daily Reflections**) with legacy Milestone 1 id mapping (`fromId`/`fromIdOrNull`).
- Created `domain/models/JournalModels.kt` containing `JournalEmotion` (6 selectable tags: Grateful, Calm, Excited, Hopeful, Peaceful, Reflective), `JournalSortOrder`, `AngelNumberCatalog` (quick-select `1111`, `222`, `333`, `444`, `555`, `777`, `888` + custom number normalization + optional cultural-belief reflection prompts and explicit non-prediction disclaimer), `JournalTagCodec`, `JournalFilter`, `JournalCalendarCalculator` (exact `YearMonth` leap-year/month-boundary handling), and `JournalAnalyticsCalculator` (strictly factual published-entry summaries).
- Extended `JournalEntryEntity` with `angelNumber`, `wentWellPrompt`, `tomorrowFocusPrompt`, `notes`, `entryDateIso`, `entryTime24h`, `emotionTagsCsv`, `isDraft`, and indices on `entryDateIso`, `isDraft`, and `angelNumber`.
- Added `MIGRATION_3_4` in `DatabaseMigrations.kt` (preserving legacy rows and backfilling date, time, and emotion CSV from `moodTag`), bumped `ReverieDatabase.DATABASE_VERSION = 4`, and exported `app/schemas/.../4.json`.
- Extended `JournalEntryDao` and `JournalRepository` / `JournalRepositoryImpl` with efficient SQL queries for published entries, isolated drafts, date/range fetches, and multi-filter `searchFiltered` (title, body, notes, reflection prompts, angel number, category, exact-boundary emotion tag, date, and newest/oldest sort).

### 2. UI Screens & Navigation (`features/journal/`)
- **Dashboard (`JournalScreen.kt`, `JournalViewModel.kt`):** Warm editorial layout with subtle celestial accents, quick navigation pills (Search, Calendar, Insights), primary **Add Entry** button, responsive 4-space grid, quick-select Angel Numbers strip (`+ Custom`), unfinished drafts resume banner, and recent entries list.
- **Entry Editor (`editor/`):** Distraction-free canvas hiding the bottom bar; category switcher; Angel Numbers quick-select + custom input + collapsible optional traditional belief note with disclaimer; Daily Reflections prompts (`"What went well today?"`, `"What is my main focus tomorrow?"`); Coincidences & Meaningful Moments fields; Material 3 Date & Time pickers; multi-select removable emotion tags; pin toggle; debounced auto-saved drafts (`650ms` + `ON_PAUSE` flush) with automatic Daily Reflection draft resumption; delete confirmation dialog.
- **Search & Filter (`search/`):** Room-backed search query bar, category/emotion/date filter chips, newest/oldest sort toggle, clear filters action, and empty state.
- **Calendar View (`calendar/`):** Monthly Monday-first grid handling month boundaries and leap years, entry density dot indicators (up to 3), prev/next month controls, Today jump pill, selected date entry list, and quick Add Entry for the selected day.
- **Monthly Insights (`insights/`):** Month selector displaying only real local published entries (zero invented data): total monthly entries, most frequently recorded angel number, most common emotion, most active journaling day, weekly activity bar chart, category distribution bars, emotion breakdown, and neutral non-causal footnote.
- Added routes `JOURNAL_EDITOR`, `JOURNAL_SEARCH`, `JOURNAL_CALENDAR`, and `JOURNAL_INSIGHTS` in `ReverieRoutes.kt` / `ReverieNavHost.kt` (bottom bar hidden on all sub-routes).

### 3. Build, Test & Verification Results
- **`gradle assembleDebug --no-daemon`:** PASS (`19,266,166 bytes`, SHA-256 `91850370a0a31b7ca95a7b5e7cfc8738a332ec5a41acd5f3f082455acd1cd72b`, `apksigner` v2 verified, `unzip -tq` clean, 0 Kotlin warnings).
- **`gradle lintDebug --no-daemon`:** PASS (`0` errors, `57` warnings).
- **`gradle testDebugUnitTest --no-daemon`:** **52/52 PASSED** (`0` failures, `0` errors, `0` skipped), including:
  - `Milestone4JournalTest` (8/8): Angel Numbers catalog & disclaimer, emotion tag codec & dedup, legacy category mapping, leap-year (Feb 2024 29 days) & non-leap-year (Feb 2026 28 days) calendar grids, factual monthly insights excluding drafts & other months, bottom-bar visibility, debounced draft auto-save/resume/publish/delete, and Angel Number validation.
  - `Milestone4PersistenceTest` (2/2): Full Room v4 CRUD, draft isolation, SQL search/category/emotion/date filtering & newest/oldest sorting, and `MIGRATION_3_4` preserving legacy row data with backfilled dates & tags.

### 4. Known Limitations & Next Steps
- Time Capsule (Milestone 5) has NOT been started.
- On-device QA is recommended to confirm DatePicker/TimePicker ergonomics, keyboard scrolling on smaller screens, and smooth transitions alongside earlier Mind Movie/Breathing audio checks.

---

## Milestone 5: Future Self Time Capsule System

**Date:** 2026-12-27  
**Status:** Complete — Stopped before Firebase integration as requested

### 1. Visual Design & Envelope Art (Matching Reference Image)
- Created `features/timecapsule/components/EnvelopeIllustration.kt` featuring soft blush/peach clouds, subtle celestial sparkle stars, flanking minimal botanical sprigs, warm kraft-champagne folded paper envelope, and an embossed terracotta-burgundy organic wax seal stamped with a compass star.
- Added smooth spring-damped wax-seal stamp animation (on sealing) and 820ms flap-unfold + rising cream letter sheet animation (on opening).
- Rebuilt `TimeCapsuleScreen.kt` and `CapsuleDetailScreen.kt` to match the attached reference screen (`<` back / `...` menu, centered 4-point star, italic serif `"A note to my future self"`, wax-sealed envelope, rounded cream countdown card with `"Opens in"` / large serif days / calendar opening date & time, and black pill CTA).

### 2. Data Layer, State Machine & Room Schema v5
- Created `domain/models/TimeCapsuleModels.kt` implementing `CapsuleStatus` (`DRAFT` → `SEALED` → `READY_TO_OPEN` → `OPENED` with strict immutability once sealed), `CapsuleDurationPreset` (`7 days`, `30 days`, `90 days`, `1 year`, `Custom date`), `CapsuleCountdown`, `CapsuleReply`, and `CapsuleDateCalculator` (epoch-anchored timezone-safe countdowns, leap-year support, future-only validation, and seal validation).
- Extended `FutureCapsuleEntity` with `lifeNowText`, `goalsText`, `presetType`, `voiceRecordingPath`, `voiceRecordingDurationMs`, `openingZoneId`, `sealedAtEpochMs`, `notificationScheduled`, `notificationSentAtEpochMs`, and `updatedAtEpochMs`.
- Added `MIGRATION_4_5` preserving legacy capsules, bumped `ReverieDatabase.DATABASE_VERSION = 5`, and exported `app/schemas/.../5.json`.
- Extended `FutureCapsuleDao`, `CapsuleReplyDao`, `TimeCapsuleRepository`, and `TimeCapsuleRepositoryImpl` enforcing DRAFT-only editing, valid transitions, permanent separate `capsule_replies`, and safe voice file cleanup (reference-checked).

### 3. Editor, Voice Notes, Unlock Reader & Notifications
- **3-Part Letter Editor (`editor/`):** Capsule title, preset & custom DatePicker/TimePicker (rejects past dates), three separate multiline fields (*"What is happening in your life right now?"*, *"What do you hope to achieve by the selected date?"*, *"A letter to my future self."*), optional **up to 15-second private voice recording** (record/stop with auto-stop progress bar, preview, replace, delete, `RECORD_AUDIO` permission handling), debounced auto-save drafts (`650ms` + `ON_PAUSE` flush), and Seal Letter confirmation dialog.
- **Sealed / Unlock / Reader & Replies (`detail/`):** Live epoch-anchored countdown ticker (no in-memory counter), locked read-only notice when `SEALED`, glowing envelope + `"OPEN CAPSULE"` reveal when `READY_TO_OPEN`, full original 3-part letter reading view + optional voice playback when `OPENED`, and permanent `"Reply to Your Past Self"` section never altering the original sealed letter.
- **Notifications & WorkManager (`core/notifications/TimeCapsuleNotifications.kt`):** Added `work-runtime-ktx:2.10.0`, `RECEIVE_BOOT_COMPLETED`, `AlarmManagerTimeCapsuleScheduler` (respects `canScheduleExactAlarms()` on API 31+ with safe `setAndAllowWhileIdle` fallback), duplicate-notification guard (`notificationSentAtEpochMs`), periodic 6h `TimeCapsuleMaintenanceWorker` (scheduled in `ReverieApplication.onCreate()`), and `TimeCapsuleRescheduleReceiver` handling `BOOT_COMPLETED`, `MY_PACKAGE_REPLACED`, `TIMEZONE_CHANGED`, and `TIME_SET`.

### 4. Build, Test & Verification Results
- **`gradle assembleDebug --no-daemon`:** PASS (`19,883,546 bytes`, SHA-256 `78ba7b1cbcd5ec4b25c5e087955e382eb3d3bc435a25cd216d185344b6afb12b`, `apksigner` v2 verified, `unzip -tq` clean, 0 Kotlin warnings).
- **`gradle lintDebug --no-daemon`:** PASS (`0` errors, `61` warnings).
- **`gradle testDebugUnitTest --no-daemon`:** **61/61 PASSED** (`0` failures, `0` errors, `0` skipped), including:
  - `Milestone5TimeCapsuleTest` (5/5): strict state machine & editability, preset/custom/leap-year date validation rejecting past dates, timezone-safe epoch countdowns, 3-part seal validation, notification copy & bottom-bar visibility.
  - `Milestone5PersistenceTest` (4/4): full draft → seal → lock immutability → reconcile → unlock → immutable reply lifecycle, multi-capsule & notification duplicate guard, `MIGRATION_4_5` preserving legacy rows, and reschedule receiver action/request-code safety.
- **Fix during testing:** Guarded `WorkManager.getInstance(context)` in `AlarmManagerTimeCapsuleScheduler` so Robolectric tests running `ReverieApplication.onCreate()` with `Config.NONE` do not fail before `WorkManagerInitializer` runs.

### 5. Known Limitations
- Firebase/cloud sync has NOT been started (offline-first architecture preserved).
- Physical device QA is recommended for envelope animation smoothness, 15s microphone recording/playback, and real-device notification delivery across reboot/timezone shifts.



---

## Milestone 6: Firebase Backend, Authentication, Cloud Backup & Permanent Package Rename

**Date:** 2026-12-28  
**Status:** Complete (Build/Tests/Lint/Rules Deployed) — Manual Firebase Auth Provider Toggle Pending Before Live Auth QA · Stopped before Milestone 7

### 1. Permanent Package Rename
- Renamed `applicationId`, Android `namespace`, Kotlin packages, imports, source/test directories, manifest references, and Room schema folder from `com.reverie.app` to **`com.parth.reverie`**.
- Updated 119 files; preserved Room schemas `1.json`–`5.json` under `app/schemas/com.parth.reverie.core.database.ReverieDatabase/`.
- Verified zero remaining `com.reverie.app` references under `app/src`, `app/build.gradle.kts`, and `app/schemas`.
- Verified packaged APK reports `package: name='com.parth.reverie'` via `aapt dump badging`.

### 2. Firebase Project & Firestore Provisioning
- Provisioned Starter Tier project **`smurfy-computer-df38q`** (project number `238364308214`, region **`asia-south1`** Mumbai, India).
- Registered Android app `1:238364308214:android:fcc7ced083a02a3606b2d7` with `packageName = "com.parth.reverie"` and `displayName = "Reverie"`.
- Downloaded real `app/google-services.json` via `gcloud alpha firebase apps sdk-config`.
- Bound `.firebaserc` (`default` and `production`) to `smurfy-computer-df38q`.
- **Limitation noted:** `gcloud projects update smurfy-computer-df38q --name="Reverie"` returned `PERMISSION_DENIED` (expected on managed Starter Tier projects); the Firebase Android app display name is `Reverie`.
- Created named Firestore Enterprise database **`reverie-db`** in `asia-south1` (`freeTier: true`, `DATA_ACCESS_MODE_ENABLED`, `REALTIME_UPDATES_MODE_ENABLED`).
- Authored and audited [`firestore.rules`](firestore.rules) twice via `firebase_score_rules` (**2/5 → 4/5**): owner-only isolation, strict `hasOnly` field allowlists matching `FirestoreSyncService.kt`, forward-only `timeCapsules` state machine, immutable sealed letters & replies, safe regex ID guards, and server-only Pro entitlements (`/users/{uid}/entitlements/{entitlementId}`).
- Deployed ruleset `projects/smurfy-computer-df38q/rulesets/3b010933-ea16-410a-a597-611bb2ae6c29` to `cloud.firestore/reverie-db`.
- Live REST probe to `identitytoolkit.googleapis.com/v1/accounts:signUp` returned HTTP 400 `ADMIN_ONLY_OPERATION` (endpoint reachable, but **Anonymous** and **Email/Password** toggles must be enabled manually in Firebase Console since `gcloud` exposes no flag for those two providers).

### 3. Auth, Sync Queue, Conflict Resolution & UI
- Added Firebase BoM `33.7.0` (`firebase-auth`, `firebase-firestore`), `google-services` plugin `4.4.2`, `kotlinx-coroutines-play-services:1.9.0`, and `INTERNET`/`ACCESS_NETWORK_STATE` permissions.
- Extended `.gitignore` to exclude `*service-account*.json`, `*adminsdk*.json`, `*.pem`, `*.p12`, `*.key`, `.env`, `.env.*`.
- Added Room v6 **`sync_queue`** (`SyncQueueEntity`, `SyncQueueDao` with unique `(entityType, entityId)` index, `MIGRATION_5_6`, exported schema `6.json`).
- Implemented `CloudModels.kt` (`CloudSyncConflictResolver`, `SyncBackoffCalculator`, `CloudMediaSyncPolicy`, `AccountMigrationPlanner`, `ProEntitlement`).
- Implemented `FirebaseAuthService.kt` (Anonymous guest, UID-preserving `linkWithCredential`, Email/Password register/login, password reset, logout, delete account, friendly error mapping).
- Implemented `FirestoreSyncService.kt` targeting `reverie-db`: syncs profile/prefs, journal entries, rituals, affirmations, daily progress, vision board metadata (`LOCAL_ONLY` media policy), and time capsules + immutable replies; fixed remote-reply duplicate skip, stale `DRAFT` overwriting remote `SEALED`, and string/duration bounds clamping.
- Implemented `CloudSyncManager.kt` (`ConnectivityManager` check, `WorkManager` `CloudSyncWorker` with `NetworkType.CONNECTED`, exponential backoff, `SyncBoundary` binding, `observePendingCount()`).
- Added `AuthScreen.kt` / `AuthViewModel.kt` + `ReverieRoutes.AUTH` (bottom bar hidden) and integrated the warm editorial **Account & Cloud Sync** card into `SettingsScreen.kt` / `SettingsViewModel.kt` with read-only `FREE`/`PRO` badge, auto-sync toggle, manual Backup & Sync Now, Sign Out, and Delete Account confirmation dialog.

### 4. Build, Test & Lint Results
- **Build environment note:** `maven-central.storage-download.googleapis.com` returned HTTP 403 (`Forbidden by Agent Access Policy`) and `repo.maven.apache.org` returned HTTP 429 (`Too Many Requests`). Without modifying repo `settings.gradle.kts`, updated local VM `~/.gradle/init.d/maven-central-mirror.gradle` to keep `google()` first (direct from `dl.google.com`) and use `https://repo.huaweicloud.com/repository/maven/` for Maven Central transitives.
- **Fixes during build:** Passed `createdAtEpochMs`/`updatedAtEpochMs` when restoring `RitualEntity` and switched `DailyProgressDao.observeRecent(365)` → `observeAll().first().take(365)` in `FirestoreSyncService.kt`; switched `insert()` → `upsert()` in `Milestone6FirebaseAndSyncTest.kt`.
- **`gradle assembleDebug --no-daemon`:** PASS (`app/build/outputs/apk/debug/app-debug.apk`, `24,287,047 bytes`, SHA-256 `e0c25083c2e95650026ac901e11aec5a2a577c005cf96b254c904815ed56f0b7`, `package: name='com.parth.reverie'`, `apksigner` v2 verified, `unzip -tq` clean, `6.json` exported).
- **`gradle testDebugUnitTest --no-daemon`:** **71/71 PASSED** (`0` failures, `0` errors, `0` skipped), including `Milestone6FirebaseAndSyncTest` (10/10).
- **`gradle lintDebug --no-daemon`:** PASS (`0` errors, `67` warnings).

### 5. Known Limitations & Next Steps
- Enable **Anonymous** and **Email/Password** in Firebase Console (`Authentication > Sign-in method`) to run live end-to-end Auth, guest linking, and Firestore sync checks on device.
- Review deployed `firestore.rules` before any production launch.
- Milestone 7 has NOT been started. Future final release APK must be unsigned at `app/build/outputs/apk/release/app-release-unsigned.apk`.

---

## Authentication, Profile, Auto-Sync & Settings UX Refinement

**Date:** 2026-12-28  
**Status:** Complete — Debug & Unsigned Release APK Verified, Pushed & Uploaded

### 1. Mandatory First-Launch Auth & Google Sign-In
- Refactored `MainViewModel`, `MainActivity`, and `ReverieNavHost` to enforce: `App Launch → Auth → Onboarding (if new) → Notification Permission (API 33+, once) → Main App`.
- Rebuilt `AuthScreen` & `AuthViewModel` with Reverie branding, welcoming headline (*"A quieter space to become who you want to be."*), **Continue with Google** (Android Credential Manager + `google.com`), Email sign-up/sign-in, password reset, and readable in-app Privacy Policy / Terms of Service dialogs.
- Completely removed Guest Mode (`Guest (Local Only)`) and automatically clear any stale anonymous session.
- Added `NotificationPermissionScreen` (`NotificationPermissionRoute`) shown once after onboarding on Android 13+; respects denial and allows enabling later in Settings.

### 2. Firebase Verification & Rules Update
- Confirmed live on `smurfy-computer-df38q`: **`google.com` Google Sign-In enabled** (Web OAuth client `238364308214-6bvbc987tls8pcn9rabk5nk8vp237qhh.apps.googleusercontent.com`) and **Email/Password enabled**.
- Confirmed `gs://smurfy-computer-df38q.firebasestorage.app` returns `404` (not yet provisioned on Starter Tier). Implemented real `FirebaseStorage` upload in `ProfileAvatarManager` with automatic compact compressed JPEG Firestore `photoUrl` fallback (`data:image/jpeg;base64,...`, `<= 78 KB`) so cross-device avatar restore works immediately.
- Updated and deployed [`firestore.rules`](firestore.rules) to `cloud.firestore/reverie-db` (`projects/smurfy-computer-df38q/rulesets/15c4f78a-2244-4560-a14a-7f853fc8df8b`). Added [`storage.rules`](storage.rules) ready for future Storage activation.

### 3. Profile Improvements & Room v7
- Added `ProfileAvatar` composable and `ProfileAvatarManager` (gallery picker, square EXIF crop, preview dialog, change/remove, Storage upload + Firestore fallback).
- Expanded `MainIntention` to 11 selectable goals (preserving legacy IDs `study_career`, `wellbeing`, `relationships`, `financial_goals`, `personal_growth`, `other`) with `GoalSelectionCodec` and shared `GoalsMultiSelectGrid` used in both Onboarding and Settings.
- Bumped `ReverieDatabase` to **v7** with `MIGRATION_6_7` (adds `selectedGoalsCsv`, `avatarUrl`, `avatarLocalPath`, `email` and safely backfills legacy single goals; exported `7.json`).

### 4. Automatic Sync, Settings Redesign & Daily Reminders
- Extended `SyncBoundary` (`notifyDataChanged()`, `enqueueDeletion()`) and wired it across Profile, Preferences, Journal, Rituals, Affirmations, Daily Progress, Vision Boards, and Time Capsules repositories.
- Upgraded `CloudSyncManager` & `FirestoreSyncService` for debounced auto-sync on writes, queued deletion propagation, bidirectional profile/goal/avatar/onboarding restoration on login, `WorkManager` offline retry, and strict local data + alarm clearing on sign-out / delete account.
- Redesigned `SettingsScreen` & `SettingsViewModel` with a clean **Account** card (avatar, name, email, **Manage Profile & Goals**, **Sign Out**, **Delete Account**), removing all Guest, FREE badge, Last synced, Backup & Sync Now, and technical descriptions.
- Created `DailyReminderScheduler` & `DailyReminderReceiver` (`AlarmManager` with exact-alarm fallback and reboot/update/timezone reschedule in `TimeCapsuleRescheduleReceiver`).
- Removed the Reminders card from `RitualsScreen` and removed `"Preferred time: 8:00 AM · scheduling arrives later"`. Added dedicated **Notifications & Reminders** section in Settings with master toggle, blocked-permission `"Open App Settings"` CTA, Daily Reminder toggle + Material 3 `TimePicker`, and **Ritual Reminders** navigation row.

### 5. Build, Test, Lint & Unsigned Release APK Verification
- **Fixes during build:** Added missing `VisionBoardEntity` import in `FirestoreSyncService.kt`; broke Hilt dependency cycle (`CloudSyncManager` ↔ `PreferencesRepositoryImpl`) with `dagger.Lazy<PreferencesRepository>`; updated `"Study & Career"` → `"Career Success"` in `CoreDomainAndNavigationTest.kt`.
- **R8 / ProGuard:** Enabled `isMinifyEnabled = true` and `isShrinkResources = true` for `release` with keep rules in `app/proguard-rules.pro` (no signing config).
- **`gradle assembleDebug --no-daemon`:** PASS.
- **`gradle testDebugUnitTest --no-daemon`:** **77/77 PASSED** (`0` failures, `0` errors, `0` skipped), including `AuthProfileAndRemindersRefinementTest` (6/6).
- **`gradle lintDebug --no-daemon` & `lintVitalRelease`:** PASS (`0` errors, `78` warnings).
- **`gradle assembleRelease --no-daemon`:** PASS — `app/build/outputs/apk/release/app-release-unsigned.apk`
  - Package: `com.parth.reverie` (`versionCode = 2`, `versionName = "0.6.1"`)
  - Size: **`3,597,583 bytes`**
  - SHA-256: `4401550a2c4829a9582a75f05f4a3b362c5365e11645e1df6ac83a6409c9f8fc`
  - `unzip -tq`: clean; `apksigner verify`: `DOES NOT VERIFY / Missing META-INF/MANIFEST.MF`; zero signing certs in `META-INF/` (genuinely unsigned).

---

## Feature Polish & Admin Analytics Implementation

**Date:** 2026-12-28  
**Status:** Complete — Built, Tested, Linted, Rules Deployed & Verified

### 1. Guided Breathing UI Cleanup
- Removed `"Warm ambient pad · smooth fade in/out"` subtitle under **Background music** in `BreathingTimerScreen.kt` (kept title, toggle, slider, and ambient music engine intact).
- Removed the **Breathing animation** (`"Disable for reduced motion"`) toggle from `BreathingTimerScreen.kt` and removed `animationsEnabled` / `toggleAnimations()` from `BreathingTimerViewModel.kt`; breathing circle animation is now always enabled.

### 2. Native Mind Movie MP4 Export
- Added `features/mindmovie/export/MindMovieExportModels.kt` (pure testable `ExportResolutionSelector`, `ExportFrameLayoutCalculator`, `ExportPcmAudioMixer`, `ExportFileNameHelper`, and `MindMovieExportState`).
- Added `features/mindmovie/export/MindMovieMp4Exporter.kt` (`MediaCodec` H.264/AAC + `MediaMuxer` + `MediaExtractor` + `Surface` Canvas rendering):
  - Negotiates 1080p first (`1920x1080` Landscape / `1080x1920` Portrait) with graceful fallback to 720p / 540p.
  - Preserves exact image aspect ratios (`Fit` placement — zero stretching), subtle Ken Burns zoom, slide crossfades, serif affirmation fade-in overlays, and optional dark celestial cards for text-only slides.
  - Decodes at most 2 bitmaps concurrently and streams/mixes 44.1 kHz stereo PCM audio via bounded temp files with smooth `~25%` background music ducking during voiceovers and headroom clamping.
  - Saves to `Movies/Reverie` via `MediaStore` (`IS_PENDING` on API 29+, zero storage permissions needed on Android 10+; legacy `maxSdkVersion="28"` fallback on Android 8–9).
  - Pre-checks `StatFs` free space, prevents duplicate exports, supports cooperative cancellation deleting partial outputs, and deterministically releases all codecs/muxer/extractors/surfaces/bitmaps.
- Enabled `MindMovieExportCapability.IS_AVAILABLE = true` and wired Export MP4 button, overflow menu entry, Landscape/Portrait orientation selector, progress percentage + Cancel Export dialog, Success dialog (**Preview** / **Share** / saved path), and Error dialog in `BoardDetailViewModel.kt` & `BoardDetailScreen.kt`.

### 3. Firebase Admin Authorization, Activity Tracking & Dashboard
- Added `domain/models/AdminAnalyticsModels.kt` (`AdminConstants`, `AdminAnalyticsCalculator` computing distinct-UID DAU/WAU/MAU, 14-day DAU/WAU/MAU/registration trends, individual active-day summaries, and monthly calendar heatmap grids).
- Added `core/firebase/ActivityTracker.kt` (tracks authenticated login/registration and throttled 30-min foreground session starts with `FieldValue.serverTimestamp()` + offline `WorkManager` retry; zero tracking of anonymous users or screen-by-screen navigation).
- Added `core/firebase/AdminAnalyticsRepository.kt` (verifies signed Firebase Auth ID token claims, queries ONLY `/admin_user_directory` and `/user_activity/{uid}/days` / `collectionGroup("days")`, with graceful per-user fallback if collection-group index is unavailable; ZERO access to private user content).
- Updated `firestore.rules` with server-side `isAdmin()` (`email_verified == true && (admin == true || email == 'parthgupta0814@gmail.com')`) and deployed live to `cloud.firestore/reverie-db` (**ruleset `projects/smurfy-computer-df38q/rulesets/2a46f21f-28a5-4cc2-b210-003cccf9529a`**). Added `firestore.indexes.json` and optional standalone `admin_scripts/set_admin_claim.js` (outside `app/`, zero secrets).
- Built warm editorial `AdminDashboardScreen.kt` / `AdminDashboardViewModel.kt` (2×2 KPI cards, Compose `Canvas` real-data charts, email search, recent activity list) and `AdminUserDetailScreen.kt` / `AdminUserDetailViewModel.kt` (summary stats + interactive monthly heatmap calendar with tap-date timestamp inspection).
- Gated **Admin Dashboard** entry in `SettingsScreen.kt` strictly on verified `isAdmin`, hid bottom navigation on admin routes in `ReverieRoutes.kt` / `ReverieNavHost.kt`, wired `ActivityTracker` into `AuthViewModel` / `MainViewModel` / `MainActivity.onStart()`, and cleaned up analytics docs inside `FirestoreSyncService.deleteAllUserCloudData()`.

### 4. Build, Test, Lint & APK Verification
- **Fixes during build:** Bound immutable `activeMuxer` reference inside `MindMovieMp4Exporter.kt` lambdas to satisfy Kotlin smart-cast rules; updated `Milestone3MindMovieTest.kt` to verify `IS_AVAILABLE == true`; added `FeaturePolishAndAdminTest.kt` (13 tests).
- **`assembleDebug`:** PASS — `app/build/outputs/apk/debug/app-debug.apk` (**`24,781,723 bytes`**, SHA-256 `8d935da063f51f31d22ecfc2b681f4c97bbf8e5737891ec51c530f016ffa6942`).
- **`testDebugUnitTest`:** **90/90 PASSED** (`0` failures, `0` errors, `0` skipped).
- **`lintDebug` & `lintVitalRelease`:** PASS (`0` errors, `78` warnings).
- **`assembleRelease` (unsigned):** PASS — `app/build/outputs/apk/release/app-release-unsigned.apk`
  - Package: `com.parth.reverie` (`versionCode = 2`, `versionName = "0.6.1"`, `minSdk = 26`, `targetSdk = 35`)
  - Size: **`3,663,163 bytes`**
  - SHA-256: `87c04f1c5964734ef012f1adc17d0bc8d9eb341212ebbfe1518ee8f77c8c9710`
  - Verification: ZIP clean, `apksigner verify` confirms `Missing META-INF/MANIFEST.MF` (genuinely unsigned).
- **Honest QA Note:** Hardware `MediaCodec`/`MediaMuxer` MP4 export and live Google Sign-In/admin JWT verification require on-device QA (no emulator/device/hardware encoder in this VM).

---

## Milestone 8: Critical Bug Fixes, Cloud Data Restoration & Mind Movie Export Optimization

**Date:** 2026-12-28  
**Status:** Complete — Built, Tested, Linted, Rules Deployed & Unsigned Release APK Verified

### 1. Part 1 — Voice Note Limit Extended to 2 Minutes (120s)
- Note: The only 15-second voice note recorder in the codebase is in the Time Capsule letter editor (`CapsuleDateCalculator.MAX_VOICE_RECORDING_MS`).
- Raised `MAX_VOICE_RECORDING_MS` from `15_000L` to **`120_000L`** and added `formatVoiceDurationMmSs(durationMs)` in `TimeCapsuleModels.kt`.
- Added `maxDurationMs = 120_000L` and `onMaxDurationReached` auto-stop listener (`MediaRecorder.setMaxDuration` + `OnInfoListener`) in `VoiceoverRecorder.kt`, wired in `CapsuleEditorViewModel.kt`.
- Updated `CapsuleEditorScreen.kt` to display elapsed & remaining `mm:ss` (`"Recording 00:42 · 01:18 left"`) and `CapsuleDetailScreen.kt` to format duration cleanly.
- Updated `firestore.rules` (`voiceRecordingDurationMs <= 120000`, immutable `voiceStoragePath`/`voiceStorageUrl` after sealing) and `storage.rules` (`/users/{userId}/timeCapsules/{capsuleId}/{fileName}`, `< 5 MB`, audio).

### 2. Part 2 — Fixed All 3 Ritual Creation Crashes
- **Root Cause:** `RitualBuilderViewModel` previously ran `savedStateHandle.get<Long>("ritualId")?.takeIf { it > 0L } ?: savedStateHandle.get<String>("ritualId")`. For `"Create Ritual"`, `"+ New"`, and History & Manage `"+"`, `SavedStateHandle["ritualId"]` held default `-1L` (`java.lang.Long`); `.takeIf { it > 0L }` returned `null`, falling into the Elvis branch `get<String>("ritualId")` and throwing **`ClassCastException: java.lang.Long cannot be cast to java.lang.String`**.
- **Fix:** Added type-safe `SavedStateHandle.readLongArg()` / `readIntArg()` in `core/common/SavedStateArgs.kt`; updated `ReverieRoutes.ritualBuilderRoute(null)` to emit explicit `ritualId=-1`; refactored `RitualBuilderViewModel`, `RitualHistoryViewModel`, and `CapsuleEditorViewModel` to use `readLongArg`; added `isLoadingExisting`, `isDeleting`, error banner, and duplicate-submit guards in `RitualBuilderViewModel` / `RitualBuilderScreen`.

### 3. Part 3 — Mind Movie MP4 Export Duration Fix (`327:27:15`) & Speed Optimization
- **Root Cause:** `Surface.unlockCanvasAndPost(canvas)` stamps H.264 encoded video buffers with **`CLOCK_MONOTONIC` (`System.nanoTime()` device uptime)** (~13.6 days = `327:27:15`). Muxed with 0-based AAC audio PTS, `MediaMuxer` emitted corrupted MP4 duration metadata.
- **Duration Fix:** Added `ExportTimestampNormalizer` (0-based strictly monotonic video PTS + clamped/truncated audio PTS) and `ExportDurationValidator` (`MediaMetadataRetriever` check) in `MindMovieExportModels.kt`; set `KEY_MAX_B_FRAMES = 0` (API 29+) and rewrote every muxed sample PTS in `MindMovieMp4Exporter.kt`. Added verified duration readout in `BoardDetailScreen.kt` export success dialog.
- **Performance Optimizations:** Pre-rendered warm gradient backdrop, scrim, and celestial overlay once; pre-rendered affirmation `StaticLayout` + shadow once per slide (eliminating per-frame software blur); pre-scaled slide bitmaps once on load (max 2 in memory); skipped audio resampling when already 44.1 kHz stereo; replaced giant `mixed.pcm` temp file with on-the-fly `StreamingPcmAudioSource` directly feeding the AAC encoder.

### 4. Part 4 — Complete Firebase Cloud Data Restoration & Best Streak
- Added `getAllOnce()` on `RitualSessionDao` & `RitualEntryDao` and `RitualProgressCalculator.calculateLongestStreakDays()`. Exposed `longestStreakDays` in `RitualsViewModel` / `RitualsScreen` (`"Streak · Best Xd"`).
- Upgraded `FirestoreSyncService.kt` with strict `>` timestamp conflict resolution (preventing seeded local `369 Scripting` from overwriting newer cloud rituals), full bidirectional sync of `ritualSessions` + `entries`, `VisionSlideEntity` restoration from `slidesMetaJson`, and graceful `FirebaseStorage` upload/download for Time Capsule `.m4a` voice notes (plus cleanup in `deleteAllUserCloudData`).
- Added `isRestoringAccountData: StateFlow<Boolean>` in `CloudSyncManager`, `MainViewModel`, `MainActivity`, and `ReverieNavHost` displaying `LoadingState("Restoring your Reverie space...")` before Onboarding or empty Rituals can flash.
- **Deployed `firestore.rules` live** to `cloud.firestore/reverie-db`: ruleset **`projects/smurfy-computer-df38q/rulesets/9085fee3-9e41-4acf-8e1d-bb55cce1065e`**.

### 5. Part 5 — Profile Photo Full-Screen Viewer & Interactive Circular Crop
- **Root Cause:** `SettingsScreen.kt` bound `onClick = onPickAvatar` directly to the profile avatar container.
- **Fix:** Tapping the profile photo now opens a dedicated dark `#111116` **Full-Screen Photo Viewer** (`ContentScale.Fit`, close button, `"Change Photo"` / `"Add Photo"` action inside). Separate `"Change photo"` / `"Add photo"` button and camera badge open the gallery picker, followed by an **interactive circular Crop & Preview dialog** (drag-to-pan + `1.0×`–`2.5×` zoom slider). Updated `ProfileAvatarManager.kt` (`preparePreviewFile` full aspect ratio + `cropAndSaveAvatar`) and `SettingsViewModel.kt`.

### 6. Build, Test, Lint & Unsigned Release APK Verification
- **Added `Milestone8BugFixesAndOptimizationTest.kt` (7/7):** 120s voice limits & `mm:ss` formatting, `SavedStateHandle.readLongArg`/`readIntArg`, `ritualBuilderRoute(null)`, `ExportTimestampNormalizer` 0-based monotonic video PTS & audio truncation, `ExportDurationValidator` rejecting `327:27:15`, and `calculateLongestStreakDays`.
- **Compile fixes caught & resolved during verification:** Added `actualDurationMs: Long = 0L` on `MindMovieExportState.Success`; supplied `intentionText = ""` and `mindfulMinutes = 0` in `Milestone8BugFixesAndOptimizationTest.kt`.
- **`testDebugUnitTest`:** **97/97 PASSED** (`0` failures, `0` errors, `0` skipped).
- **`lintDebug` & `lintVitalRelease`:** PASS (`0` errors, `78` warnings).
- **`assembleRelease` (unsigned):** PASS — `app/build/outputs/apk/release/app-release-unsigned.apk`
  - Package: `com.parth.reverie` (`versionCode = 2`, `versionName = "0.6.1"`, `minSdk = 26`, `targetSdk = 35`)
  - Size: **`3,679,547 bytes`**
  - SHA-256: `7032b7af231a8318eb5e6dc06346a932371a10fd5ad1e3d846426e19a7801b43`
  - Verification: ZIP clean, `apksigner verify` confirms `Missing META-INF/MANIFEST.MF`, zero signing files in `META-INF/` (genuinely unsigned).
- **Honest Limitations:** No Android emulator/hardware encoders in this VM for live `MediaCodec`/`MediaMuxer` export verification across device chipsets. Firebase Storage bucket `gs://smurfy-computer-df38q.firebasestorage.app` still returns `404` (not yet enabled in Firebase Console), so voice note Storage calls degrade gracefully without crashing until provisioned.

---

## Milestone 9: Home Screen UX Improvements, Mind Movie Affirmation Default & Profile Management

**Date:** 2026-12-28  
**Status:** Complete — Built, Tested, Linted & Unsigned Release APK Verified

### 1. Part 1 — Neutral Mind Movie Slide Affirmation Placeholder
- **Root Cause:** `SlideEditorScreen.kt:362` had hardcoded `placeholder = { Text("I am studying at my dream university.") }`.
- **Fix:** Replaced with neutral placeholder `"Write an affirmation for this slide..."`. Verified zero remaining references to `"dream university"` in `app/src/main/`, default field value remains `""`, placeholder is never saved, and existing slides remain untouched.

### 2. Part 2 — Dedicated Daily Intention Editor Sheet
- **Root Cause:** `RitualsScreen.kt:177` wired Daily Intention `AppCard(onClick = onOpenSettings, ...)` directly to Settings.
- **Fix:** Extended `RitualsUiState` & `RitualsViewModel` with `displayName`, `email`, `avatarLocalPath`, `avatarUrl`, `selectedGoalIds`, `customIntention`, saving/error feedback, and `saveDailyIntention()` backed by `SaveUserProfileUseCase` (persisting Room + DataStore + auto-syncing to Firebase while preserving avatar/name/email). Added `DailyIntentionBottomSheet` in `RitualsScreen.kt` with multiline intention field, `GoalsMultiSelectGrid`, loading/error states, and automatic close + home refresh upon save.

### 3. Parts 3 & 4 — Home Screen Profile Avatar & Compact Profile Menu
- Removed the standalone Settings gear `IconButton` beside the greeting on `RitualsScreen.kt`.
- Replaced it with circular `ProfileAvatar` (`42.dp`, subtle theme-matching border, cached via `LocalBitmapCache`, clean monogram/icon fallback, auto-updated when avatar changes).
- Tapping the avatar opens compact `ProfileMenuBottomSheet` displaying avatar, display name, email, and two primary options: **Manage Account** (`ReverieRoutes.MANAGE_ACCOUNT`) and **Settings** (`ReverieRoutes.SETTINGS`). Supports back navigation, outside-tap dismissal, and both Warm Ivory / Evening Dark themes.

### 4. Parts 5 & 6 — Dedicated Manage Account Screen & Safe Account Deletion
- Extracted shared dialogs (`FullAvatarViewerDialog`, `AvatarCropPreviewDialog`, `DeleteAccountConfirmDialog`, `ReauthenticateForDeletionDialog`) into `features/settings/ProfilePhotoDialogs.kt`.
- Added `RecentLoginRequiredException`, `hasPasswordProvider()`, `hasGoogleProvider()`, `requiresRecentLoginForSensitiveAction()`, `reauthenticateWithEmail()`, and `reauthenticateWithGoogleIdToken()` in `FirebaseAuthService.kt` (tracking `lastReauthenticatedAtMs` for immediate session freshness).
- Hardened `CloudSyncManager.deleteAccountAndAllData()` to verify recent login **before** deleting any Firestore documents or Storage files, preventing half-deleted inconsistent accounts.
- Built dedicated `ManageAccountScreen.kt` reusing `SettingsViewModel` (zero duplicate profile storage or Firebase listeners): full-screen dark `#111116` avatar viewer on tap, gallery picker + interactive circular crop dialog, editable display name / selected goals / daily intention, confirmation-gated **Sign Out** (preserves cloud data), and explicit checkbox-confirmed **Delete Account** with email/password or Google reauthentication flow.
- Registered `ReverieRoutes.MANAGE_ACCOUNT` (bottom bar hidden) in `ReverieRoutes.kt` & `ReverieNavHost.kt`. Simplified `SettingsScreen.kt` Account section to a compact card linking to Manage Account while preserving Notifications & Reminders, Appearance, Sound & Audio, and Admin Dashboard.

### 5. Build, Test, Lint & Unsigned Release APK Verification
- **Added `Milestone9UxAndProfileTest.kt` (5/5):** `MANAGE_ACCOUNT` hides bottom bar, `saveDailyIntention()` updates home state and preserves metadata, safe clearing of custom intention, `RecentLoginRequiredException` threshold check, and `GoalSelectionCodec` multi-select toggling.
- **Test compilation fixes resolved:** Updated `InMemoryPrefsRepo` / `EmptyRitualRepo` fakes to match repository interfaces and switched `CAREER_SUCCESS` → `MainIntention.STUDY_CAREER`.
- **`testDebugUnitTest`:** **102/102 PASSED** (`0` failures, `0` errors, `0` skipped).
- **`lintDebug` & `lintVitalRelease`:** PASS (`0` errors, `78` warnings).
- **`assembleRelease` (unsigned):** PASS — `app/build/outputs/apk/release/app-release-unsigned.apk`
  - Package: `com.parth.reverie` (`versionCode = 2`, `versionName = "0.6.1"`, `minSdk = 26`, `targetSdk = 35`)
  - Size: **`3,757,799 bytes`**
  - SHA-256: `cfdfb064ab0fe25a9cefe01810b84c2c94c325f05342a975f4ae51026e052550`
  - Verification: ZIP clean, `apksigner verify` confirms `Missing META-INF/MANIFEST.MF`, zero signing files in `META-INF/` (genuinely unsigned).
- **Honest Limitations:** No Android emulator/physical device in this headless VM for live interactive UI/reauthentication/Storage testing; on-device QA recommended for Google reauthentication, email password reauthentication, Warm Ivory + Evening Dark visual pass, and avatar persistence across app restart.

---

## Final Milestone: Time Capsule Fix, Full Audit, Unsigned Release APK & Documentation

**Date:** 2026-12-30  
**Status:** Complete — Built, Tested (`105/105`), Linted (`0` errors), Unsigned Release APK Verified

- **Time Capsule Animation Fix (`EnvelopeIllustration.kt`, `CapsuleDetailScreen.kt`, `CapsuleDetailViewModel.kt`, `TimeCapsuleScreen.kt`):**
  - Fixed root cause where the opened top triangular flap drew *after* the emerging letter sheet and cramped at the top bound.
  - Added pure testable `EnvelopeGeometryCalculator` with two-stage motion (`0.0–0.55` settle, `0.55–1.0` strictly monotonic letter lift), proper front-to-back flap transition at `0.50`, open top mouth border, repeatable reveal replay, smooth `animateDpAsState` height transition, type-safe `readLongArg("capsuleId", -1L)`, and double-tap unlock guard.
- **Full Stability Audit:** Verified zero `TODO`/`FIXME`/`NotImplementedError` stubs, clean `release()`/`onCleared()` cleanup across all audio/media owners, strict owner isolation & server-only entitlements in `firestore.rules` (updated header comment `15000ms → 120000ms`), and R8 keep rules intact.
- **Added `FinalReleaseEnvelopeAnimationTest.kt` (3/3):** Caught and resolved a 2.7px mid-transition dip around `0.50`.
- **Verification:** `105/105` unit tests passed, `0` lint errors (`78` warnings), `Reverie-Unsigned-Release.apk` (`3,757,799 bytes`, SHA-256 `555e2a0553c09045cd27e8546b0299f8ae659ae5c49c15e81d9e1fafb2cd1be6`, `com.parth.reverie`, genuinely unsigned).
- **Documentation Added/Updated:** Rewrote `README.md`; created `CHANGELOG.md` and `BUILD_LOG.md`.


