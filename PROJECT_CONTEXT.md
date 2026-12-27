# Reverie — Project Context

> **Status:** Milestone 3 + Mind Movie Default Landscape & 5-4-5 Guided Breathing Refinements Complete  
> **Package Name:** `com.reverie.app`  
> **Architecture:** Native Android · Kotlin · Jetpack Compose · Material 3 · Offline-First / Guest-First · Hilt DI

---

## 1. Product Overview

**Reverie** is a calm, editorial, guest-first native Android application focused on manifestation, mindfulness, visualization, journaling, and personal growth. It is built to work offline without requiring authentication.

The application is structured around four primary sections:

1. **Rituals** — Daily intention dashboard, live Room-backed completion ring & streak, 369 Scripting, Custom Ritual Builder, dark obsidian Focus Mode, swipeable Affirmation Cards, **Guided 5-4-5 Breathing Timer (Inhale 5s · Hold 4s · Exhale 5s, 14s cycle) with original seamless ambient soundscape + calm TTS voice cues + independent music/voice controls**, AudioTrack Frequency Sound Studio, and AlarmManager Reminders.
2. **Mind Movie** — Multiple vision boards (asymmetric editorial gallery), Android Photo Picker import with EXIF orientation & thumbnails, LRU memory-safe image caching, drag-and-drop slide reordering, Slide Editor with `MediaRecorder` voiceovers & `4/6/8/12/15s` duration chips, optional local background music with smooth `~25%` voiceover ducking, and **immersive fullscreen playback starting directly in Landscape (16:9) by default with instant in-player toggle to Portrait (9:16), no pre-playback dialog, aspect-safe presentation, and preserved playback state**.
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
- **DataStore Preferences:** `1.1.1` (includes breathing music/voice toggles & independent volumes)
- **Coroutines:** `1.9.0`
- **Hilt DI:** `2.52` + `hilt-navigation-compose:1.2.0`
- **Media, Audio & Voice:**
  - Android Photo Picker (`PickVisualMedia`, `PickMultipleVisualMedia`) + SAF `OpenDocument("audio/*")`
  - Native `BitmapFactory` downsampling (`RGB_565`, `ExifInterface`) + `LruCache` (`LocalBitmapCache`)
  - Native `MediaRecorder` (AAC `.m4a`, `64 kbps`, `44.1 kHz`) + `MediaPlayer` audio mixer (`DuckingCurveCalculator`)
  - Native `AudioTrack` (`PCM_16BIT`, stereo, `44.1 kHz`):
    - `AmbientSoundscapeGenerator` + `BreathingAudioEngine` (original detuned harmonic pad + slow LFO swell + soft breeze, 2.5s cosine fade-in/out, ducking during speech, AudioFocus handling)
    - `AudioSampleGenerator` + `FrequencyAudioEngine` (432 Hz, 528 Hz, 6 Hz binaural beat)
  - Native Android `TextToSpeech` (`BreathingVoiceGuide`) with `UtteranceProgressListener`, `QUEUE_FLUSH` anti-overlap, independent volume, and graceful fallback
- **Orientation Handling:** `MainActivity` declares `android:configChanges="orientation|screenSize|screenLayout|smallestScreenSize"`. `MindMoviePlayerRoute` applies `PORTRAIT` or `SENSOR_LANDSCAPE` exclusively during playback, restores the original orientation on exit, and backs elapsed position + orientation with `SavedStateHandle`.
- **Notifications:** `AlarmManager.setAndAllowWhileIdle` + `BroadcastReceiver` + `NotificationCompat` + Android 13+ `POST_NOTIFICATIONS`
- **Testing:** JUnit `4.13.2`, Robolectric `4.14.1`, `kotlinx-coroutines-test:1.9.0`, Turbine `1.2.0`, `androidx.room:room-testing:2.6.1`, `androidx.test:core:1.6.1`

---

## 3. Notable Components Added in Feature Improvements

- `core/audio/AmbientSoundscapeGenerator.kt` — Pure seamless stereo PCM synthesizer for original meditative ambient pad
- `core/audio/BreathingAudioEngine.kt` — `AudioTrack` streaming engine with 2.5s cosine fades, voice/focus ducking, and call interruption handling
- `core/audio/BreathingVoiceGuide.kt` — Native Android `TextToSpeech` wrapper (`"Inhale..."`, `"Hold..."`, `"Exhale slowly..."`)
- `features/mindmovie/player/MindMoviePlayerViewModel.kt` — Defaults to Landscape (16:9), removes pre-playback picker flow, preserves live playback/audio/timer across instant Portrait ↔ Landscape toggles via `SavedStateHandle`
- `features/rituals/breathing/BreathingCycleCalculator.kt` — **5-4-5** cycle (`INHALE_SEC = 5`, `HOLD_SEC = 4`, `EXHALE_SEC = 5`, 14s total) with `spokenInstruction`, `cycleIndex`, and `BreathingPhaseTransitionTracker` (single-fire cues + silent resume sync)
- `app/src/test/java/com/reverie/app/FeatureImprovementsTest.kt` — 7 automated unit/Robolectric tests covering Landscape default & routing, `MindMoviePlayerViewModel` orientation toggle state preservation, 5-4-5 transition tracker, ambient PCM generation, mix/ducking math, focus loss, and DataStore persistence

---

## 4. Build & Test Status

- **Debug Build (`assembleDebug`):** PASS (`app/build/outputs/apk/debug/app-debug.apk`, `19,085,252 bytes`, SHA-256 `86825f4ab079fcb7bdf1058a880ea92f2d47c6fe6171712aecdc8ae53da076bc`, `apksigner` v2 & ZIP verified, 0 Kotlin warnings).
- **Unit & Robolectric Persistence Tests (`testDebugUnitTest`):** **42/42 PASSED** (0 failures, 0 errors, 0 skipped):
  - `CoreDomainAndNavigationTest` (7/7)
  - `FeatureImprovementsTest` (7/7)
  - `Milestone2PersistenceTest` (5/5)
  - `Milestone2RitualsTest` (9/9)
  - `Milestone3MindMovieTest` (6/6)
  - `Milestone3PersistenceTest` (3/3)
  - `OnboardingAndRitualsViewModelTest` (3/3)
  - `PersistenceVerificationTest` (2/2)
- **Android Lint (`lintDebug`):** PASS (0 errors, 57 warnings).

---

## 5. Pending Features & Limitations

- **MP4 Export:** `MindMovieExportCapability.IS_AVAILABLE = false` (honestly disabled pending real-device `MediaCodec`/`MediaMuxer` verification).
- **Journal (Milestone 4)** & **Time Capsule (Milestone 5)** remain at Milestone 1 placeholders.
- **On-Device QA Recommended:** Physical Android device testing for actual screen rotation feel, TTS voice tone/volume balance against the synthesized ambient pad, and incoming phone call AudioFocus pause/resume behavior.
