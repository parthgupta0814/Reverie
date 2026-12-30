# Changelog

All notable changes to **Reverie** (`com.parth.reverie`) are documented in this file by milestone.

---

## Final Release — `0.6.1` (code `2`) · Stabilization & Release Documentation

**Date:** 2026-12-30

### Fixed
- **Time Capsule letter opening animation layering & clipping (`EnvelopeIllustration.kt`):**
  - Fixed root cause where the flipped-up top triangular flap was drawn *after* the emerging letter sheet, hiding the letter behind the envelope cover once `openProgress > 0.5`.
  - Fixed outer top border cutting horizontally across the open envelope mouth when the letter emerges.
  - Added pure testable `EnvelopeGeometryCalculator` with a two-stage animation: smooth envelope settle (`0.0–0.55`) followed by strictly monotonic upward letter emergence (`0.55–1.0`), ensuring zero dipping, jumping, flickering, or top/bottom clipping across screen sizes (`300×184` through `720×420`).
  - Made `CapsuleDetailScreen` replay the smooth envelope reveal reliably every time an opened capsule is reopened, with `animateDpAsState` eliminating the abrupt container height snap.
- **Time Capsule detail stability (`CapsuleDetailViewModel.kt`):**
  - Switched `capsuleId` parsing to type-safe `SavedStateHandle.readLongArg("capsuleId", -1L)`.
  - Added double-tap guard (`if (isUnlockAnimating.value) return`) and aligned unlock transition delay (`880ms`) with the `820ms` envelope reveal animation.
- **Firestore rules documentation (`firestore.rules`):**
  - Updated stale header comment from `voice <= 15000ms` to `voice <= 120000ms` to match the live rule body.

### Added
- Regression test suite `FinalReleaseEnvelopeAnimationTest.kt` (3 tests verifying front-to-back flap transition at `0.50`, zero clipping across 4 screen sizes, progress clamping, and strictly monotonic letter emergence).
- Comprehensive `README.md`, `CHANGELOG.md`, and `BUILD_LOG.md`.

### Verified
- `testDebugUnitTest`: **105/105 passed** (`0` failures, `0` errors, `0` skipped).
- `lintDebug` & `lintVitalRelease`: **0 errors**, `78` warnings.
- Unsigned release APK: `Reverie-Unsigned-Release.apk` (`3,757,799 bytes`, SHA-256 `555e2a0553c09045cd27e8546b0299f8ae659ae5c49c15e81d9e1fafb2cd1be6`).

---

## Milestone 9 — Home Screen UX, Neutral Mind Movie Default & Manage Account

**Date:** 2026-12-28 · Commit `e02aaf5`

### Fixed
- Removed hardcoded `"I am studying at my dream university."` placeholder from `SlideEditorScreen.kt` and replaced it with neutral `"Write an affirmation for this slide..."` (default field stays empty; placeholder is never saved).
- Fixed Daily Intention card on `RitualsScreen.kt` opening Settings instead of a dedicated editor.

### Added
- Dedicated `DailyIntentionBottomSheet` on the Rituals home screen allowing users to edit their daily intention and multi-select goals with immediate refresh and automatic Firebase sync (preserving avatar, name, and email).
- Replaced home screen Settings gear icon with the user's cached circular `ProfileAvatar`, opening a compact `ProfileMenuBottomSheet` with **Manage Account** and **Settings**.
- Dedicated `ManageAccountScreen` (`ReverieRoutes.MANAGE_ACCOUNT`, bottom bar hidden) reusing `SettingsViewModel`, with shared `ProfilePhotoDialogs.kt` (full-screen `#111116` viewer, interactive circular crop/pan/zoom, explicit checkbox-confirmed deletion, and Email/Google reauthentication dialog).
- Hardened `CloudSyncManager.deleteAccountAndAllData()` and `FirebaseAuthService.kt` with `RecentLoginRequiredException` and pre-deletion session freshness checks so cloud data is never deleted before confirming identity.
- Added `Milestone9UxAndProfileTest.kt` (5 tests).

---

## Milestone 8 — Critical Bug Fixes, Cloud Restoration & MP4 Export Optimization

**Date:** 2026-12-28 · Commit `4e775cd`

### Fixed
- Fixed all 3 Ritual creation crashes (`Create Ritual`, `+ New`, and `History & Manage +`) caused by `ClassCastException: Long cannot be cast to String` in `RitualBuilderViewModel`; added `SavedStateArgs.kt` (`readLongArg`, `readIntArg`) and explicit `ritualId=-1` route arg.
- Fixed corrupted `327:27:15` Mind Movie MP4 duration caused by `CLOCK_MONOTONIC` timestamps from `Surface.unlockCanvasAndPost()` by introducing `ExportTimestampNormalizer` (0-based monotonic video PTS + clamped audio PTS), `KEY_MAX_B_FRAMES = 0`, and `ExportDurationValidator` (`MediaMetadataRetriever`).
- Fixed profile photo tap opening the gallery directly instead of a dedicated full-screen viewer; added interactive circular Crop & Preview dialog (`ProfileAvatarManager.cropAndSaveAvatar`).
- Fixed incomplete Firebase cloud restoration gaps: synced `ritualSessions` + `entries`, restored `VisionSlideEntity` metadata from `slidesMetaJson`, switched conflict checks to strict `>`, and added `isRestoringAccountData` loading gate before Onboarding/empty Rituals flash.

### Changed & Added
- Extended Time Capsule voice note recording limit from `15s` to **`120s` (2 minutes)** with elapsed/remaining `mm:ss` timer, auto-stop, and updated `firestore.rules` (deployed ruleset `9085fee3-9e41-4acf-8e1d-bb55cce1065e`) + `storage.rules`.
- Optimized MP4 export speed by pre-rendering static layers and affirmation `StaticLayout` once per slide, skipping unnecessary audio resampling, and replacing the giant `mixed.pcm` temp file with streaming PCM mixing directly into the AAC encoder.
- Added historical **best streak** calculation (`calculateLongestStreakDays`).
- Added `Milestone8BugFixesAndOptimizationTest.kt` (7 tests).

---

## Feature Polish & Admin Analytics

**Date:** 2026-12-28 · Commit `afd8aee`

- Removed `"Warm ambient pad · smooth fade in/out"` subtitle and animation toggle from Breathing Timer UI (animation always enabled).
- Implemented native `MediaCodec`/`MediaMuxer`/`MediaStore` MP4 export to `Movies/Reverie` (1080p with 720p/540p fallback, Ken Burns zoom, crossfades, affirmation overlays, ducked audio, progress/cancel/preview/share).
- Added server-authorized Firebase Admin Dashboard (`features/admin/`), `ActivityTracker`, `AdminAnalyticsRepository`, `firestore.indexes.json`, and standalone `admin_scripts/set_admin_claim.js`.
- Added `FeaturePolishAndAdminTest.kt` (13 tests).

---

## Auth-First Launch, Multi-Goal Profile, Auto-Sync & Settings Redesign

**Date:** 2026-12-28 · Commit `0cf0112`

- Enforced mandatory first-launch Authentication (Google Sign-In via Credential Manager + Email/Password; Guest Mode removed).
- Added one-time post-onboarding Notification Permission screen (`NotificationPermissionRoute`, Android 13+).
- Added `ProfileAvatarManager`, 11 selectable goals (`GoalSelectionCodec` + `GoalsMultiSelectGrid`), and Room **v7** (`MIGRATION_6_7`).
- Wired automatic debounced sync + `WorkManager` offline retry; redesigned Settings Account card; relocated Reminders into Settings with real `AlarmManager` daily scheduling + `TimePicker`.
- Enabled R8 minification & resource shrinking for release builds (`app/proguard-rules.pro`).

---

## Milestone 6 — Firebase Backend & Permanent Package Rename

**Date:** 2026-12-28 · Commit `1d2f7e1`

- Renamed permanent package/applicationId from `com.reverie.app` to **`com.parth.reverie`**.
- Connected Firebase project `smurfy-computer-df38q`, named Firestore database `reverie-db`, strict owner-isolated `firestore.rules`, and `SyncQueueEntity` (Room **v6**).

---

## Milestones 1–5 — Core Native Android App

- **Milestone 5:** Future Self Time Capsule (wax-sealed envelope art, preset/custom dates, 3-part letter editor, private voice note, `DRAFT → SEALED → READY_TO_OPEN → OPENED` state machine, countdown, `AlarmManager` + `WorkManager` alerts, reboot/timezone reschedule, permanent replies; Room **v5**).
- **Milestone 4:** Synchronicity & Reflection Journal (Angel Numbers, Coincidences, Meaningful Moments, Daily Reflections, removable emotion tags, auto-saved drafts, SQL search/filter/sort, Calendar, Monthly Insights; Room **v4**).
- **Milestone 3:** Vision Boards & Mind Movie (multi-board CRUD, Photo Picker import, drag-and-drop reorder, Slide Editor, `MediaRecorder` voiceover, `~25%` audio ducking, fullscreen Landscape/Portrait player with default Landscape and **5-4-5** breathing refinement; Room **v3**).
- **Milestone 2:** Rituals & Daily Practice (dashboard, progress ring, streaks, 369 Scripting, Custom Ritual Builder, dark Focus Mode, Affirmation Cards, Guided Breathing Timer, `AudioTrack` Frequency Studio, Reminders; Room **v2**).
- **Milestone 1:** Architecture, Warm Ivory / Evening Dark design system, onboarding, 4-tab navigation, and Room **v1**.
