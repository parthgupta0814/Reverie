# Reverie — Project Context

> **Status:** Feature Polish & Admin Analytics Complete (Debug + Unsigned Release APKs Built & Verified)  
> **Permanent Package Name / Application ID:** `com.parth.reverie` (`versionCode = 2`, `versionName = "0.6.1"`)  
> **Architecture:** Native Android · Kotlin · Jetpack Compose · Material 3 · Auth-First / Auto-Synced · Room v7 + Firebase Auth, Firestore (`reverie-db`), Storage (optional) · Hilt DI

---

## 1. Launch Flow & Core Features

**Mandatory Launch Flow:**  
`App Launch → Authentication (Google or Email/Password; no Guest Mode) → Onboarding (if new user) → Notification Permission (Android 13+, once) → Main Application`

1. **Authentication (`features/auth/`)** — Mandatory first screen with Reverie crescent emblem, welcoming headline (*"A quieter space to become who you want to be."*), **Continue with Google** (Android Credential Manager + `google.com` provider), Email/Password sign-up/sign-in, Forgot Password reset, and readable in-app Privacy Policy & Terms of Service dialogs. No Guest Mode; stale anonymous sessions are automatically cleared; signing out returns immediately to Auth with cleared back-stack.
2. **Onboarding (`features/onboarding/`)** — Optional circular profile picture picker (with preview/change/remove), display name, **multiple goal selection** across 11 goals + custom intention, and a one-time post-onboarding **Notification Permission** screen (`NotificationPermissionRoute`, Android 13+) that respects user choice.
3. **Rituals (`features/rituals/`)** — Clean daily dashboard (Reminders relocated to Settings), live Room-backed completion ring & streak, 369 Scripting, Custom Ritual Builder, dark obsidian Focus Mode, swipeable Affirmation Cards, **Guided 5-4-5 Breathing Timer** (ambient soundscape + calm TTS cues, `"Warm ambient pad · smooth fade in/out"` subtitle removed, breathing animation always enabled), and `AudioTrack` Frequency Sound Studio.
4. **Mind Movie (`features/mindmovie/`)** — Multiple vision boards, Android Photo Picker import with EXIF/thumbnails, drag-and-drop slide reordering, Slide Editor with `MediaRecorder` voiceovers (`4/6/8/12/15s`), optional local background music with `~25%` ducking, fullscreen playback starting directly in **Landscape (16:9)** with instant in-player toggle to **Portrait (9:16)**, and **Native MP4 Export** (`MediaCodec` + `MediaMuxer` + `MediaStore` → `Movies/Reverie`, up to 1080p with 720p/540p fallback, Ken Burns zoom, crossfades, affirmation overlays, ducked audio, progress/cancel/preview/share).
5. **Journal (`features/journal/`)** — Angel Numbers, Coincidences, Meaningful Moments, and Daily Reflections with multi-select emotion tags, auto-saved drafts, SQL search/filter/sort, leap-year-aware Calendar, and factual Monthly Insights.
6. **Time Capsule (`features/timecapsule/`)** — Wax-sealed envelope art, preset (`7d`, `30d`, `90d`, `1y`) & custom dates, 3-part letter editor, optional 15s voice note, immutable `DRAFT → SEALED → READY_TO_OPEN → OPENED` state machine, live epoch-anchored countdown, `AlarmManager` + `WorkManager` notifications + reboot/timezone rescheduling, animated reveal, and permanent separate replies.
7. **Profile, Automatic Sync & Settings (`features/settings/`)** — Clean **Account** card (circular avatar with preview/change/remove, display name, email, expandable **Manage Profile & Goals** with multi-select chips, Sign Out with confirmation, Delete Account with permanent cloud + auth + analytics deletion). Dedicated **Notifications & Reminders** section (master toggle, permission status + **Open App Settings**, **Daily Reminder** toggle + Material 3 `TimePicker` backed by real `AlarmManager` scheduling + reboot/timezone reschedule, and **Ritual Reminders** link). Appearance & Ambient Audio controls preserved.
8. **Admin Dashboard & Activity Analytics (`features/admin/`)** — Visible in Settings **only** to verified administrator (`parthgupta0814@gmail.com` with `email_verified == true` or custom claim `admin == true`). Displays **Total Users**, distinct-UID **DAU / WAU / MAU**, real Firestore-backed Compose `Canvas` trends (DAU, WAU, MAU, New Users), **Search Users by Email**, and individual **Activity History Calendar / Heatmap**. Zero access to private user content.

---

## 2. Automatic Cloud Synchronization & Firebase Setup

- **GCP / Firebase Project ID:** `smurfy-computer-df38q` (Project Number: `238364308214`, Starter Tier, `asia-south1`)
- **Android App:** `1:238364308214:android:fcc7ced083a02a3606b2d7` (`packageName = com.parth.reverie`, `displayName = Reverie`)
- **Auth Providers (live verified):** `google.com` (Web OAuth client `238364308214-6bvbc987tls8pcn9rabk5nk8vp237qhh.apps.googleusercontent.com`), Email/Password enabled.
- **Firestore Database:** Named Enterprise database **`reverie-db`** (`asia-south1`)
- **Security Rules:** [`firestore.rules`](firestore.rules) deployed to `cloud.firestore/reverie-db` (ruleset **`projects/smurfy-computer-df38q/rulesets/2a46f21f-28a5-4cc2-b210-003cccf9529a`**, strict owner isolation on `/users/{uid}/...`, server-side `isAdmin()` guarding `/admin_user_directory/{uid}`, `/user_activity/{uid}/days/{dateIso}`, and `collectionGroup("days")`). [`firestore.indexes.json`](firestore.indexes.json) documents index configuration. [`storage.rules`](storage.rules) prepared for Firebase Storage.
- **Optional Admin Claim Script:** [`admin_scripts/set_admin_claim.js`](admin_scripts/set_admin_claim.js) (outside `app/`, zero secrets/keys bundled) for attaching `{ admin: true }` custom claims via Firebase Admin SDK if desired.
- **Activity Tracking (`ActivityTracker.kt`):** Throttled (30 min) foreground session starts + login/registration written with `FieldValue.serverTimestamp()` and offline `WorkManager` retry. Removed on account deletion.
- **Profile Avatar Strategy:** Attempts real `FirebaseStorage` upload (`users/{uid}/profile/avatar.jpg`), with automatic compact compressed JPEG data URI (`data:image/jpeg;base64,...`, `<= 78 KB`) fallback in Firestore `photoUrl` when the Storage bucket (`gs://smurfy-computer-df38q.firebasestorage.app`) is not yet provisioned.
- **Automatic Sync:** Zero manual backup buttons. Repositories trigger debounced automatic sync via `SyncBoundary` (`CloudSyncManager`) on create/edit/delete, propagate deletions via `sync_queue`, retry offline via `WorkManager` (`NetworkType.CONNECTED`), restore remote profile/data on sign-in, and clear local user-scoped data + alarms on sign-out.

---

## 3. Database & Dependencies

- **Room:** `2.6.1`, **v7** (`MIGRATION_1_2` through `MIGRATION_6_7`; schemas `1.json`–`7.json` under `app/schemas/com.parth.reverie.core.database.ReverieDatabase/`).
- **AndroidManifest:** Added `<uses-permission android:name="android.permission.WRITE_EXTERNAL_STORAGE" android:maxSdkVersion="28" />` solely for legacy Android 8–9 MP4 export (API 29+ uses `MediaStore` with zero storage permissions).
- **Release R8 / ProGuard:** `isMinifyEnabled = true`, `isShrinkResources = true` with keep rules in [`app/proguard-rules.pro`](app/proguard-rules.pro); intentionally **unsigned** (`app-release-unsigned.apk`).

---

## 4. Build, Test & Release Artifact Status

- **`assembleDebug`:** PASS — `app/build/outputs/apk/debug/app-debug.apk` (**`24,781,723 bytes`**, SHA-256 `8d935da063f51f31d22ecfc2b681f4c97bbf8e5737891ec51c530f016ffa6942`)
- **`testDebugUnitTest`:** **90/90 PASSED** (`0` failures, `0` errors, `0` skipped), including `FeaturePolishAndAdminTest` (13/13), `AuthProfileAndRemindersRefinementTest` (6/6), and `Milestone6FirebaseAndSyncTest` (10/10).
- **`lintDebug` & `lintVitalRelease`:** PASS (`0` errors, `78` warnings).
- **Unsigned Release APK (`assembleRelease`):**
  - Path: `app/build/outputs/apk/release/app-release-unsigned.apk`
  - Package: `com.parth.reverie` (`versionCode = 2`, `versionName = "0.6.1"`, `minSdk = 26`, `targetSdk = 35`)
  - Size: **`3,663,163 bytes`**
  - SHA-256: `87c04f1c5964734ef012f1adc17d0bc8d9eb341212ebbfe1518ee8f77c8c9710`
  - Verification: ZIP clean, `apksigner verify` reports `DOES NOT VERIFY / Missing META-INF/MANIFEST.MF`, zero signing certificates in `META-INF/` (genuinely unsigned for external signing).

---

## 5. On-Device QA & Deployment Notes for Owner

- **MP4 Export Device QA:** Because this headless Linux VM has no emulator or hardware H.264/AAC encoders, run an on-device export smoke test on a physical Android phone (both Landscape 16:9 and Portrait 9:16, with music + voiceover, plus Cancel Export) to verify playback in Gallery/VLC/WhatsApp and audio sync across device encoder chipsets.
- **Release Keystore SHA Fingerprints:** Add your personal release keystore's **SHA-1 and SHA-256** fingerprints to `com.parth.reverie` in Firebase Console so Google Sign-In works on the signed release APK.
- **Firebase Storage Bucket:** `gs://smurfy-computer-df38q.firebasestorage.app` is not provisioned yet (`404`); avatar sync uses Firestore compact JPEG fallback automatically until Storage is enabled.
- **GCP Project Display Name:** Remains `smurfy-computer-df38q` under Starter Tier (`PERMISSION_DENIED` on CLI rename); Firebase Android app display name is `Reverie`.
