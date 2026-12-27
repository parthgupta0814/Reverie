# Reverie — Project Context

> **Status:** Milestone 3 Complete (Vision Boards & Cinematic Mind Movie System)  
> **Package Name:** `com.reverie.app`  
> **Architecture:** Native Android · Kotlin · Jetpack Compose · Material 3 · Offline-First / Guest-First · Hilt DI

---

## 1. Product Overview

**Reverie** is a calm, editorial, guest-first native Android application focused on manifestation, mindfulness, visualization, journaling, and personal growth. It is built to work offline without requiring authentication.

The application is structured around four primary sections:

1. **Rituals** — Daily intention dashboard, live Room-backed completion ring & streak, 369 Scripting, Custom Ritual Builder, dark obsidian Focus Mode, swipeable Affirmation Cards, 4-4-6 Breathing Timer, AudioTrack Frequency Sound Studio, and AlarmManager Reminders. **(Complete — Milestone 2)**
2. **Mind Movie** — Multiple vision boards (asymmetric editorial gallery), Android Photo Picker import with EXIF orientation & thumbnails, LRU memory-safe image caching, drag-and-drop slide reordering, Slide Editor with `MediaRecorder` voiceovers & `4/6/8/12/15s` duration chips, optional local background music with smooth `~25%` voiceover ducking, and immersive fullscreen playback. **(Complete — Milestone 3)**
3. **Journal** — Reflective writing across four spaces. *(Milestone 1 placeholder)*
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
- **Room Database:** `2.6.1` (KSP, `exportSchema = true`, Kotlin codegen enabled, **v3** with `MIGRATION_1_2`, `MIGRATION_2_3`)
- **DataStore Preferences:** `1.1.1`
- **Coroutines:** `1.9.0`
- **Hilt DI:** `2.52` + `hilt-navigation-compose:1.2.0`
- **Media & Audio:**
  - Android Photo Picker (`PickVisualMedia`, `PickMultipleVisualMedia`) + SAF `OpenDocument("audio/*")`
  - Native `BitmapFactory` downsampling (`RGB_565`, `ExifInterface`) + `LruCache` (`LocalBitmapCache`)
  - Native `MediaRecorder` (AAC `.m4a`, `64 kbps`, `44.1 kHz`) + `MediaPlayer` audio mixer (`DuckingCurveCalculator`)
  - Native `AudioTrack` (`PCM_16BIT`, stereo, `44.1 kHz`) for Rituals frequency tones
- **Notifications:** `AlarmManager.setAndAllowWhileIdle` + `BroadcastReceiver` + `NotificationCompat` + Android 13+ `POST_NOTIFICATIONS`
- **Permissions:** `POST_NOTIFICATIONS`, `RECORD_AUDIO` (requested at runtime only when used)
- **Testing:** JUnit `4.13.2`, Robolectric `4.14.1`, `kotlinx-coroutines-test:1.9.0`, Turbine `1.2.0`, `androidx.room:room-testing:2.6.1`, `androidx.test:core:1.6.1`

---

## 3. Package & Module Structure

All application code lives under `app/src/main/java/com/reverie/app/`:

```text
com.reverie.app/
├── ReverieApplication.kt
├── MainActivity.kt
├── MainViewModel.kt
├── di/AppModules.kt
├── core/
│   ├── audio/
│   │   ├── AudioSampleGenerator.kt    # Stereo PCM 16-bit oscillator + ramp envelope
│   │   ├── FrequencyAudioEngine.kt    # AudioTrack playback (432/528/6Hz binaural)
│   │   ├── MindMovieAudioMixer.kt     # Looping music + single-stream VO + ~25% ducking
│   │   └── VoiceoverRecorder.kt       # MediaRecorder AAC .m4a wrapper
│   ├── common/                        # AppResult, DateUtils, TimeProvider
│   ├── database/
│   │   ├── ReverieDatabase.kt         # Room v3 (12 entities, schemas 1/2/3.json)
│   │   ├── DatabaseMigrations.kt      # Explicit MIGRATION_1_2 and MIGRATION_2_3
│   │   ├── entity/                    # UserProfile, Ritual*, Vision*, Content entities
│   │   └── dao/                       # Atomic transactions & media ref-count queries
│   ├── datastore/PreferencesDataSource.kt
│   ├── designsystem/                  # Theme, Palette, Typography, Illustrations, 10 components
│   ├── media/
│   │   ├── LocalMediaManager.kt       # Photo/audio importer, EXIF, 1600px/480px JPEGs
│   │   └── LocalImage.kt              # LruCache + LocalVisionImage composable
│   ├── navigation/                    # 4 tabs + 7 Rituals + 3 Mind Movie sub-routes
│   ├── notifications/                 # AlarmManager reminders & receiver
│   └── storage/LocalStorageManager.kt # vision_media/, thumbs/, audio_recordings/, background_music/
├── data/
│   ├── remote/SyncBoundary.kt         # No-op cloud seam (zero Firebase)
│   └── repositories/
│       ├── RepositoryImpls.kt
│       ├── RitualRepositoriesImpl.kt
│       └── VisionBoardRepositoryImpl.kt # Full CRUD, duplicate, reorder, ref-counted cleanup
├── domain/
│   ├── models/                        # Models, RitualModels, VisionModels
│   ├── repositories/Repositories.kt
│   └── usecases/                      # UseCases, RitualUseCases
└── features/
    ├── onboarding/                    # Milestone 1
    ├── rituals/                       # Milestone 2 (Dashboard, focus, builder, history, affirmations, breathing, audio, reminders)
    ├── mindmovie/                     # Milestone 3
    │   ├── MindMovieScreen.kt         # Collage-matched asymmetric gallery + CREATE BOARD
    │   ├── MindMovieViewModel.kt
    │   ├── board/                     # BoardDetailScreen (multi-photo picker, drag-reorder, music)
    │   ├── editor/                    # SlideEditorScreen (collage-matched, mic, 4/6/8/12/15s, filmstrip)
    │   └── player/                    # Fullscreen Ken Burns player + MindMovieTimeline + ExportCapability
    ├── journal/                       # Milestone 1 placeholder
    ├── timecapsule/                   # Milestone 1 placeholder
    └── settings/                      # Milestone 1 preferences
```

---

## 4. Room Database Schema (Version 3)

Exported schemas: [`1.json`](app/schemas/com.reverie.app.core.database.ReverieDatabase/1.json) (26 KB), [`2.json`](app/schemas/com.reverie.app.core.database.ReverieDatabase/2.json) (30 KB), [`3.json`](app/schemas/com.reverie.app.core.database.ReverieDatabase/3.json) (32 KB).

`MIGRATION_2_3` adds:
- `vision_boards`: `backgroundMusicPath`, `backgroundMusicTitle`, `backgroundMusicEnabled`, `backgroundMusicVolume`, `repeatEnabled`
- `vision_slides`: `thumbnailPath`, `durationSeconds` (default `8`), `voiceoverRecordingId`, `updatedAtEpochMs`

Reference-counted cleanup in `VisionBoardRepositoryImpl` ensures image, thumbnail, voiceover, and background music files are deleted from app-private storage **only when zero rows across all boards/slides/recordings still reference them** (protecting duplicated boards).

---

## 5. MP4 Export Limitation (Honest Boundary)

`MindMovieExportCapability.IS_AVAILABLE` is intentionally `false`. Synchronized MP4 export (`MediaCodec` + `MediaMuxer` H.264/AAC with Canvas affirmation overlays, variable slide durations, and ducked audio mixing) requires OEM hardware encoder verification across real devices not available in this headless build environment. No fake export button is exposed; the overflow menu shows a clear explanation dialog instead.

---

## 6. Build & Test Status

- **Debug Build (`assembleDebug`):** PASS (`app/build/outputs/apk/debug/app-debug.apk`, `18,927,334 bytes`, SHA-256 `44a74f450721cf72bcbcad00b588292070d7ea5043c0c5b86cd6d5997d631c79`, `apksigner` verified, 0 Kotlin warnings).
- **Unit & Robolectric Persistence Tests (`testDebugUnitTest`):** **35/35 PASSED** (0 failures, 0 errors, 0 skipped):
  - `CoreDomainAndNavigationTest` (7/7)
  - `OnboardingAndRitualsViewModelTest` (3/3)
  - `PersistenceVerificationTest` (2/2)
  - `Milestone2RitualsTest` (9/9)
  - `Milestone2PersistenceTest` (5/5)
  - `Milestone3MindMovieTest` (6/6)
  - `Milestone3PersistenceTest` (3/3)
- **Android Lint (`lintDebug`):** PASS (0 errors).

---

## 7. Pending Features (Future Milestones)

- **Milestone 4 (Journal):** Four-category writing editor, mood tags, voice notes, monthly pattern visualization.
- **Milestone 5 (Time Capsule):** Sealed letter composer, unlock date scheduler, wax-seal reveal animation, reply threads.
- **Future Enhancements:** Real MP4 export verified on physical devices, `BOOT_COMPLETED` alarm reschedule receiver, optional custom fonts in `res/font/`, Compose UI instrumentation tests on emulator/device.
