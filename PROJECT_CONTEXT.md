# Reverie — Project Context

> **Status:** Milestone 4 (Synchronicity & Reflection Journal) Complete  
> **Package Name:** `com.reverie.app`  
> **Architecture:** Native Android · Kotlin · Jetpack Compose · Material 3 · Offline-First / Guest-First · Hilt DI

---

## 1. Product Overview

**Reverie** is a calm, editorial, guest-first native Android application focused on manifestation, mindfulness, visualization, journaling, and personal growth. It is built to work offline without requiring authentication.

The application is structured around four primary sections:

1. **Rituals** — Daily intention dashboard, live Room-backed completion ring & streak, 369 Scripting, Custom Ritual Builder, dark obsidian Focus Mode, swipeable Affirmation Cards, **Guided 5-4-5 Breathing Timer (Inhale 5s · Hold 4s · Exhale 5s, 14s cycle) with original seamless ambient soundscape + calm TTS voice cues + independent music/voice controls**, AudioTrack Frequency Sound Studio, and AlarmManager Reminders.
2. **Mind Movie** — Multiple vision boards (asymmetric editorial gallery), Android Photo Picker import with EXIF orientation & thumbnails, LRU memory-safe image caching, drag-and-drop slide reordering, Slide Editor with `MediaRecorder` voiceovers & `4/6/8/12/15s` duration chips, optional local background music with smooth `~25%` voiceover ducking, and **immersive fullscreen playback starting directly in Landscape (16:9) by default with instant in-player toggle to Portrait (9:16), no pre-playback dialog, aspect-safe presentation, and preserved playback state**.
3. **Journal** — **Complete Synchronicity & Reflection Journal** across four spaces (**Angel Numbers**, **Coincidences**, **Meaningful Moments**, **Daily Reflections**): quick-select Angel Numbers (`1111`, `222`, `333`, `444`, `555`, `777`, `888` + custom) with optional cultural-belief reflection notes & disclaimer, Daily Reflection prompts (`"What went well today?"`, `"What is my main focus tomorrow?"`), multi-select removable emotion tags (`Grateful`, `Calm`, `Excited`, `Hopeful`, `Peaceful`, `Reflective`), debounced auto-saved local drafts with resume support, date & time pickers, indexed Room SQL search/filter/sort, leap-year-aware monthly Calendar view, and factual real-DB Monthly Insights.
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
- **Room Database:** `2.6.1` (KSP, `exportSchema = true`, Kotlin codegen enabled, **v4** with `MIGRATION_1_2`, `MIGRATION_2_3`, `MIGRATION_3_4`)
- **DataStore Preferences:** `1.1.1` (includes breathing music/voice toggles & independent volumes)
- **Coroutines:** `1.9.0`
- **Hilt DI:** `2.52` + `hilt-navigation-compose:1.2.0`
- **Media, Audio & Voice:**
  - Android Photo Picker (`PickVisualMedia`, `PickMultipleVisualMedia`) + SAF `OpenDocument("audio/*")`
  - Native `BitmapFactory` downsampling (`RGB_565`, `ExifInterface`) + `LruCache` (`LocalBitmapCache`)
  - Native `MediaRecorder` (AAC `.m4a`, `64 kbps`, `44.1 kHz`) + `MediaPlayer` audio mixer (`DuckingCurveCalculator`)
  - Native `AudioTrack` (`PCM_16BIT`, stereo, `44.1 kHz`): `AmbientSoundscapeGenerator`/`BreathingAudioEngine` & `AudioSampleGenerator`/`FrequencyAudioEngine`
  - Native Android `TextToSpeech` (`BreathingVoiceGuide`) with `UtteranceProgressListener`, `QUEUE_FLUSH` anti-overlap, independent volume, and graceful fallback
- **Orientation Handling:** `MainActivity` declares `android:configChanges="orientation|screenSize|screenLayout|smallestScreenSize"`. `MindMoviePlayerRoute` applies `SENSOR_LANDSCAPE` by default exclusively during playback, restores the original orientation on exit, and backs elapsed position + orientation with `SavedStateHandle`.
- **Notifications:** `AlarmManager.setAndAllowWhileIdle` + `BroadcastReceiver` + `NotificationCompat` + Android 13+ `POST_NOTIFICATIONS`
- **Testing:** JUnit `4.13.2`, Robolectric `4.14.1`, `kotlinx-coroutines-test:1.9.0`, Turbine `1.2.0`, `androidx.room:room-testing:2.6.1`, `androidx.test:core:1.6.1`

---

## 3. Notable Components Added in Milestone 4

- `domain/models/JournalModels.kt` — `JournalEmotion`, `JournalSortOrder`, `AngelNumberCatalog` (quick-select + optional cultural belief notes & disclaimer), `JournalTagCodec`, `JournalFilter`, `JournalCalendarCalculator` (leap-year/month-boundary safe), and `JournalAnalyticsCalculator` (real published entries only)
- `core/database/DatabaseMigrations.kt` (`MIGRATION_3_4`) & `app/schemas/.../4.json` — Additive Room v4 migration preserving legacy rows and backfilling date/time/emotion tags
- `core/database/dao/ContentDaos.kt` (`JournalEntryDao`) — Indexed SQL queries for published entries, drafts, date ranges, and multi-filter search/sort
- `features/journal/` — Dashboard (`JournalScreen.kt`, `JournalViewModel.kt`), shared editorial components (`components/JournalComponents.kt`), distraction-free editor with auto-saved drafts (`editor/`), indexed search/filter/sort (`search/`), monthly calendar (`calendar/`), and factual monthly insights (`insights/`)
- `app/src/test/java/com/reverie/app/Milestone4JournalTest.kt` (8 tests) & `Milestone4PersistenceTest.kt` (2 Robolectric Room + migration tests)

---

## 4. Build & Test Status

- **Debug Build (`assembleDebug`):** PASS (`app/build/outputs/apk/debug/app-debug.apk`, `19,266,166 bytes`, SHA-256 `91850370a0a31b7ca95a7b5e7cfc8738a332ec5a41acd5f3f082455acd1cd72b`, `apksigner` v2 & ZIP verified, 0 Kotlin warnings).
- **Unit & Robolectric Persistence Tests (`testDebugUnitTest`):** **52/52 PASSED** (0 failures, 0 errors, 0 skipped):
  - `CoreDomainAndNavigationTest` (7/7)
  - `FeatureImprovementsTest` (7/7)
  - `Milestone2PersistenceTest` (5/5)
  - `Milestone2RitualsTest` (9/9)
  - `Milestone3MindMovieTest` (6/6)
  - `Milestone3PersistenceTest` (3/3)
  - `Milestone4JournalTest` (8/8)
  - `Milestone4PersistenceTest` (2/2)
  - `OnboardingAndRitualsViewModelTest` (3/3)
  - `PersistenceVerificationTest` (2/2)
- **Android Lint (`lintDebug`):** PASS (`0` errors, `57` warnings).

---

## 5. Pending Features & Limitations

- **Time Capsule (Milestone 5)** remains at its Milestone 1 placeholder (not started per milestone instructions).
- **MP4 Export:** `MindMovieExportCapability.IS_AVAILABLE = false` (honestly disabled pending real-device `MediaCodec`/`MediaMuxer` verification).
- **On-Device QA Recommended:** Physical Android device testing for DatePicker/TimePicker UX, keyboard scroll behavior in the Journal editor, Mind Movie rotation smoothness, TTS voice balance, and incoming-call `AudioFocus` handling.
