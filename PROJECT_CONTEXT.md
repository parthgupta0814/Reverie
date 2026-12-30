# Reverie — Project Context

> **Status:** Final Stabilization Release Complete — Time Capsule Fix, Full Audit & Unsigned Release APK Verified (`Reverie-Unsigned-Release.apk`)  
> **Permanent Package Name / Application ID:** `com.parth.reverie` (`versionCode = 2`, `versionName = "0.6.1"`)  
> **Architecture:** Native Android · Kotlin · Jetpack Compose · Material 3 · Auth-First / Auto-Synced · Room v7 + Firebase Auth, Firestore (`reverie-db`), Storage (optional) · Hilt DI

---

## 1. Launch Flow & Core Features

**Mandatory Launch Flow:**  
`App Launch → Authentication (Google or Email/Password; no Guest Mode) → Initial Cloud Restore Screen → Onboarding (if new user) → Notification Permission (Android 13+, once) → Main Application`

1. **Authentication (`features/auth/`)** — Mandatory first screen with Reverie crescent emblem, welcoming headline (*"A quieter space to become who you want to be."*), **Continue with Google** (Android Credential Manager + `google.com` provider), Email/Password sign-up/sign-in, Forgot Password reset, and readable in-app Privacy Policy & Terms of Service dialogs. No Guest Mode; stale anonymous sessions are automatically cleared; signing out returns immediately to Auth with cleared back-stack.
2. **Onboarding (`features/onboarding/`)** — Optional circular profile picture picker (with preview/change/remove), display name, **multiple goal selection** across 11 goals + custom intention, and a one-time post-onboarding **Notification Permission** screen (`NotificationPermissionRoute`, Android 13+) that respects user choice.
3. **Rituals Home (`features/rituals/`)** — Top-right **circular Profile Avatar** (cached via `LocalBitmapCache`, subtle theme-matching border, default monogram fallback; standalone settings gear removed) opening a compact **Profile Menu Bottom Sheet** (`Manage Account` + `Settings`). **Daily Intention** card opens a dedicated **Daily Intention Editor Bottom Sheet** (editable intention + multi-select goals, saving via `SaveUserProfileUseCase` with automatic Firebase sync & immediate home refresh). Includes live completion ring, **current & historical best streak**, 369 Scripting, Custom Ritual Builder (type-safe `SavedStateHandle` args via `SavedStateArgs.kt`), dark obsidian Focus Mode, swipeable Affirmation Cards, **Guided 5-4-5 Breathing Timer**, and `AudioTrack` Frequency Sound Studio.
4. **Mind Movie (`features/mindmovie/`)** — Multiple vision boards, Android Photo Picker import with EXIF/thumbnails, drag-and-drop slide reordering, Slide Editor with **neutral placeholder** (`"Write an affirmation for this slide..."`, empty default field, placeholder never saved), `MediaRecorder` voiceovers (`4/6/8/12/15s`), optional local background music with `~25%` ducking, fullscreen playback starting directly in **Landscape (16:9)** with instant toggle to **Portrait (9:16)**, and **Optimized Native MP4 Export** (`MediaCodec` + `MediaMuxer` + `MediaStore` → `Movies/Reverie`, up to 1080p, 0-based monotonic `ExportTimestampNormalizer`, `ExportDurationValidator`, streaming PCM audio mixer).
5. **Journal (`features/journal/`)** — Angel Numbers, Coincidences, Meaningful Moments, and Daily Reflections with multi-select emotion tags, auto-saved drafts, SQL search/filter/sort, leap-year-aware Calendar, and factual Monthly Insights.
6. **Time Capsule (`features/timecapsule/`)** — Wax-sealed envelope art with **fixed physically layered opening reveal** (`EnvelopeGeometryCalculator`: flap transitions behind emerging letter right at `0.50`, smooth two-stage settle + strictly monotonic letter lift, repeatable reveal replay, zero clipping across screen sizes), preset (`7d`, `30d`, `90d`, `1y`) & custom dates, 3-part letter editor, optional **2-minute (`120s`) voice note** with elapsed/remaining `mm:ss` timer, auto-stop, preview, and Firebase Storage sync, immutable `DRAFT → SEALED → READY_TO_OPEN → OPENED` state machine, live epoch-anchored countdown, `AlarmManager` + `WorkManager` notifications + reboot/timezone rescheduling, and permanent separate replies.
7. **Manage Account (`features/settings/ManageAccountScreen.kt`) & Settings (`features/settings/SettingsScreen.kt`)** — Dedicated `MANAGE_ACCOUNT` screen (bottom bar hidden) with circular avatar (tap opens **full-screen dark `#111116` Photo Viewer**, separate `"Change photo"` / `"Add photo"` / `"Remove"` + interactive circular **Crop & Preview** dialog), display name, email, multi-select goals, daily intention, **Sign Out** (confirmation dialog; clears local/in-memory state while preserving Firestore & Storage data), and **Delete Account** (explicit checkbox confirmation + recent-login check **before** deleting any cloud data + email/password or Google reauthentication dialog to prevent half-deleted accounts). **Settings** stays minimal with a compact Account summary card linking to Manage Account, plus Notifications & Reminders, Appearance, Sound & Audio, and Admin Dashboard.
8. **Admin Dashboard & Activity Analytics (`features/admin/`)** — Visible in Settings **only** to verified administrator (`parthgupta0814@gmail.com` with `email_verified == true` or custom claim `admin == true`). Displays **Total Users**, distinct-UID **DAU / WAU / MAU**, real Firestore-backed Compose `Canvas` trends (DAU, WAU, MAU, New Users), **Search Users by Email**, and individual **Activity History Calendar / Heatmap**. Zero access to private user content.

---

## 2. Automatic Cloud Synchronization & Firebase Setup

- **GCP / Firebase Project ID:** `smurfy-computer-df38q` (Project Number: `238364308214`, Starter Tier, `asia-south1`)
- **Android App:** `1:238364308214:android:fcc7ced083a02a3606b2d7` (`packageName = com.parth.reverie`, `displayName = Reverie`)
- **Auth Providers (live verified):** `google.com` (Web OAuth client `238364308214-6bvbc987tls8pcn9rabk5nk8vp237qhh.apps.googleusercontent.com`), Email/Password enabled.
- **Firestore Database:** Named Enterprise database **`reverie-db`** (`asia-south1`)
- **Security Rules:** [`firestore.rules`](firestore.rules) deployed to `cloud.firestore/reverie-db` (ruleset **`projects/smurfy-computer-df38q/rulesets/9085fee3-9e41-4acf-8e1d-bb55cce1065e`**, strict owner isolation on `/users/{uid}/...`, including `/ritualSessions/{sessionId}/entries/{entryId}`, `voiceRecordingDurationMs <= 120000`, immutable `voiceStoragePath`/`voiceStorageUrl` after sealing, and server-side `isAdmin()` guarding `/admin_user_directory/{uid}`, `/user_activity/{uid}/days/{dateIso}`, and `collectionGroup("days")`). [`firestore.indexes.json`](firestore.indexes.json) documents index configuration. [`storage.rules`](storage.rules) includes owner-isolated `/users/{userId}/timeCapsules/{capsuleId}/{fileName}` (`< 5 MB`, audio) alongside profile avatars.
- **Optional Admin Claim Script:** [`admin_scripts/set_admin_claim.js`](admin_scripts/set_admin_claim.js) (outside `app/`, zero secrets/keys bundled) for attaching `{ admin: true }` custom claims via Firebase Admin SDK if desired.
- **Activity Tracking (`ActivityTracker.kt`):** Throttled (30 min) foreground session starts + login/registration written with `FieldValue.serverTimestamp()` and offline `WorkManager` retry. Removed on account deletion.
- **Profile Avatar & Voice Note Storage Strategy:** Attempts real `FirebaseStorage` upload (`users/{uid}/profile/avatar.jpg` and `users/{uid}/timeCapsules/{capsuleId}/...`), with automatic compact compressed JPEG data URI (`<= 78 KB`) fallback for avatars when the Storage bucket (`gs://smurfy-computer-df38q.firebasestorage.app`) is not yet provisioned. Time Capsule voice note Storage calls degrade gracefully via `runCatching` without crashing or losing local audio.
- **Complete Automatic Sync & Restoration:** Zero manual backup buttons. Restores profile, avatar, goals, preferences, rituals, **ritual sessions + entries history**, daily progress, **current & best streaks**, journal entries, **VisionBoards + VisionSlide metadata**, and Time Capsules (+ replies & voice notes when Storage is enabled) using strict `>` timestamp conflict resolution. Shows a smooth restoring state (`isRestoringAccountData`) before Onboarding or empty Rituals can flash. Sign-out clears local user-scoped data + alarms without touching cloud data.

---

## 3. Database & Dependencies

- **Room:** `2.6.1`, **v7** (`MIGRATION_1_2` through `MIGRATION_6_7`; schemas `1.json`–`7.json` under `app/schemas/com.parth.reverie.core.database.ReverieDatabase/`).
- **AndroidManifest:** Added `<uses-permission android:name="android.permission.WRITE_EXTERNAL_STORAGE" android:maxSdkVersion="28" />` solely for legacy Android 8–9 MP4 export (API 29+ uses `MediaStore` with zero storage permissions).
- **Release R8 / ProGuard:** `isMinifyEnabled = true`, `isShrinkResources = true` with keep rules in [`app/proguard-rules.pro`](app/proguard-rules.pro); intentionally **unsigned** (`app-release-unsigned.apk` / `Reverie-Unsigned-Release.apk`).

---

## 4. Build, Test & Release Artifact Status

- **`testDebugUnitTest`:** **105/105 PASSED** (`0` failures, `0` errors, `0` skipped), including `FinalReleaseEnvelopeAnimationTest` (3/3), `Milestone9UxAndProfileTest` (5/5), `Milestone8BugFixesAndOptimizationTest` (7/7), `FeaturePolishAndAdminTest` (13/13), `AuthProfileAndRemindersRefinementTest` (6/6), and `Milestone6FirebaseAndSyncTest` (10/10).
- **`lintDebug` & `lintVitalRelease`:** PASS (`0` errors, `78` warnings).
- **Unsigned Release APK (`assembleRelease`):**
  - Path: `app/build/outputs/apk/release/app-release-unsigned.apk` (copied to `Reverie-Unsigned-Release.apk`)
  - Package: `com.parth.reverie` (`versionCode = 2`, `versionName = "0.6.1"`, `minSdk = 26`, `targetSdk = 35`)
  - Size: **`3,757,799 bytes`**
  - SHA-256: `555e2a0553c09045cd27e8546b0299f8ae659ae5c49c15e81d9e1fafb2cd1be6`
  - Verification: ZIP clean, `apksigner verify` reports `DOES NOT VERIFY / Missing META-INF/MANIFEST.MF`, zero signing certificates in `META-INF/` (genuinely unsigned for external signing).

---

## 5. On-Device QA & Deployment Notes for Owner

- **MP4 Export Device QA:** Because this headless Linux VM has no emulator or hardware H.264/AAC encoders, run an on-device export smoke test on a physical Android phone (both Landscape 16:9 and Portrait 9:16, with and without background audio + voiceover, plus Cancel Export) to verify playback duration, speed, and audio sync across device encoder chipsets.
- **Release Keystore SHA Fingerprints:** Add your personal release keystore's **SHA-1 and SHA-256** fingerprints to `com.parth.reverie` in Firebase Console so Google Sign-In works on the signed release APK.
- **Firebase Storage Bucket:** `gs://smurfy-computer-df38q.firebasestorage.app` is not provisioned yet (`404`); avatar sync uses Firestore compact JPEG fallback automatically, and Time Capsule voice note Storage sync activates automatically once Storage is enabled and `storage.rules` is deployed.
- **GCP Project Display Name:** Remains `smurfy-computer-df38q` under Starter Tier (`PERMISSION_DENIED` on CLI rename); Firebase Android app display name is `Reverie`.
