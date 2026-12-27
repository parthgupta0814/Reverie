# Reverie — Project Context

> **Status:** Milestone 5 (Future Self Time Capsule) Complete — All 4 Core Sections Implemented  
> **Package Name:** `com.reverie.app`  
> **Architecture:** Native Android · Kotlin · Jetpack Compose · Material 3 · Offline-First / Guest-First · Hilt DI

---

## 1. Product Overview

**Reverie** is a calm, editorial, guest-first native Android application focused on manifestation, mindfulness, visualization, journaling, and personal growth. It is built to work offline without requiring authentication or Firebase.

All four primary sections are now complete:

1. **Rituals** — Daily intention dashboard, live Room-backed completion ring & streak, 369 Scripting, Custom Ritual Builder, dark obsidian Focus Mode, swipeable Affirmation Cards, **Guided 5-4-5 Breathing Timer** (Inhale 5s · Hold 4s · Exhale 5s, 14s cycle) with original seamless ambient soundscape + calm TTS voice cues + independent music/voice controls, AudioTrack Frequency Sound Studio, and AlarmManager Reminders.
2. **Mind Movie** — Multiple vision boards (asymmetric editorial gallery), Android Photo Picker import with EXIF orientation & thumbnails, LRU memory-safe image caching, drag-and-drop slide reordering, Slide Editor with `MediaRecorder` voiceovers & `4/6/8/12/15s` duration chips, optional local background music with smooth `~25%` voiceover ducking, and **immersive fullscreen playback starting directly in Landscape (16:9) by default with instant in-player toggle to Portrait (9:16), no pre-playback dialog, aspect-safe presentation, and preserved playback state**.
3. **Journal** — **Synchronicity & Reflection Journal** across **Angel Numbers**, **Coincidences**, **Meaningful Moments**, and **Daily Reflections**: quick-select Angel Numbers (`1111`, `222`, `333`, `444`, `555`, `777`, `888` + custom) with optional cultural-belief reflection notes & disclaimer, Daily Reflection prompts, multi-select removable emotion tags, auto-saved local drafts, date & time pickers, indexed Room SQL search/filter/sort, leap-year-aware monthly Calendar view, and factual real-DB Monthly Insights.
4. **Time Capsule** — **Future Self Time Capsule System** matching the editorial reference screen: signature kraft-champagne envelope illustration with embossed terracotta wax seal & botanical sprigs, soft peach cloud backdrop, italic serif `"A note to my future self"`, preset (`7d`, `30d`, `90d`, `1y`) & custom opening dates with future-only validation, 3-part multiline letter editor with auto-saved drafts, optional 15-second private voice recording (record/stop/preview/replace/delete), strict `DRAFT → SEALED → READY_TO_OPEN → OPENED` state machine enforcing immutability once sealed, epoch-anchored live countdown (`days / hours / minutes`), `AlarmManager` + `WorkManager` notifications (`"Your past self left you a letter."`) respecting exact-alarm restrictions + reboot/update/timezone reschedule receiver + duplicate guard, animated flap-unfold reveal, and permanent `"Reply to Your Past Self"` replies stored separately in `capsule_replies`.

---

## 2. Technology Stack & Versions

Defined in [`gradle/libs.versions.toml`](gradle/libs.versions.toml):

- **Gradle Wrapper:** `8.8` · **AGP:** `8.6.1` · **Kotlin:** `2.0.21` · **KSP:** `2.0.21-1.0.27`
- **SDK Targets:** `minSdk = 26`, `compileSdk = 35`, `targetSdk = 35`, Java/Kotlin target `17`
- **Jetpack Compose BOM:** `2024.12.01` · **Navigation Compose:** `2.8.5` · **Lifecycle:** `2.8.7`
- **Room Database:** `2.6.1` (KSP, `exportSchema = true`, Kotlin codegen enabled, **v5** with `MIGRATION_1_2`, `MIGRATION_2_3`, `MIGRATION_3_4`, `MIGRATION_4_5`)
- **DataStore Preferences:** `1.1.1` · **WorkManager:** `2.10.0` · **Coroutines:** `1.9.0` · **Hilt DI:** `2.52`
- **Media, Audio & Voice:** Android Photo Picker, SAF Audio, `BitmapFactory`/`LruCache`, `MediaRecorder` (`.m4a` AAC, 64 kbps, 44.1 kHz — reused for up to 15s capsule voice notes), `MediaPlayer`, `AudioTrack` (`AmbientSoundscapeGenerator`, `AudioSampleGenerator`), Android `TextToSpeech` (`BreathingVoiceGuide`)
- **Notifications & Background:** `AlarmManager` (checks `canScheduleExactAlarms()` on API 31+ with safe `setAndAllowWhileIdle` fallback), `WorkManager` periodic 6h maintenance (`TimeCapsuleMaintenanceWorker`), `BOOT_COMPLETED` / `MY_PACKAGE_REPLACED` / `TIMEZONE_CHANGED` / `TIME_SET` reschedule receiver (`TimeCapsuleRescheduleReceiver`)
- **Testing:** JUnit `4.13.2`, Robolectric `4.14.1`, `kotlinx-coroutines-test:1.9.0`, Turbine `1.2.0`, `room-testing:2.6.1`, `androidx.test:core:1.6.1`

---

## 3. Notable Components Added in Milestone 5

- `domain/models/TimeCapsuleModels.kt` — `CapsuleStatus` state machine, `CapsuleDurationPreset`, `CapsuleCountdown`, `CapsuleReply`, `CapsuleDateCalculator` (epoch-anchored timezone-safe math & seal validation)
- `core/database/DatabaseMigrations.kt` (`MIGRATION_4_5`) & `app/schemas/.../5.json` — Additive Room v5 migration preserving legacy capsules
- `core/notifications/TimeCapsuleNotifications.kt` — `AlarmManagerTimeCapsuleScheduler`, `TimeCapsuleNotificationReceiver`, `TimeCapsuleRescheduleReceiver`, `TimeCapsuleMaintenanceWorker`
- `features/timecapsule/components/EnvelopeIllustration.kt` — Signature kraft-champagne envelope, organic wax seal with compass star, botanical twigs, sealing settle & flap-unfold reveal animation
- `features/timecapsule/` — Dashboard (`TimeCapsuleScreen.kt`, `TimeCapsuleViewModel.kt`), 3-part editor with 15s voice note (`editor/`), sealed/unlock/immutable reader + replies (`detail/`)
- `app/src/test/java/com/reverie/app/Milestone5TimeCapsuleTest.kt` (5 tests) & `Milestone5PersistenceTest.kt` (4 Robolectric Room + migration tests)

---

## 4. Build & Test Status

- **Debug Build (`assembleDebug`):** PASS (`app/build/outputs/apk/debug/app-debug.apk`, `19,883,546 bytes`, SHA-256 `78ba7b1cbcd5ec4b25c5e087955e382eb3d3bc435a25cd216d185344b6afb12b`, `apksigner` v2 & ZIP verified, 0 Kotlin warnings).
- **Unit & Robolectric Persistence Tests (`testDebugUnitTest`):** **61/61 PASSED** (`0` failures, `0` errors, `0` skipped):
  - `CoreDomainAndNavigationTest` (7/7)
  - `FeatureImprovementsTest` (7/7)
  - `Milestone2PersistenceTest` (5/5)
  - `Milestone2RitualsTest` (9/9)
  - `Milestone3MindMovieTest` (6/6)
  - `Milestone3PersistenceTest` (3/3)
  - `Milestone4JournalTest` (8/8)
  - `Milestone4PersistenceTest` (2/2)
  - `Milestone5PersistenceTest` (4/4)
  - `Milestone5TimeCapsuleTest` (5/5)
  - `OnboardingAndRitualsViewModelTest` (3/3)
  - `PersistenceVerificationTest` (2/2)
- **Android Lint (`lintDebug`):** PASS (`0` errors, `61` warnings).

---

## 5. Pending Features & Limitations

- **Firebase / Cloud Sync:** Intentionally NOT started (guest-first offline architecture preserved per instructions).
- **MP4 Export:** `MindMovieExportCapability.IS_AVAILABLE = false` (honestly disabled pending real-device `MediaCodec`/`MediaMuxer` verification).
- **On-Device QA Recommended:** Verify envelope sealing/opening animations, 15s microphone recording & playback, Android 12+/13+ exact-alarm & notification delivery after reboot/timezone change, plus prior Mind Movie rotation, Breathing audio, and Journal DatePicker/TimePicker ergonomics on a physical Android device.
