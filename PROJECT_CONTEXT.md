# Reverie — Project Context

> **Status:** Auth, Profile, Auto-Sync, Notifications & Settings UX Refinement Complete (Unsigned Release APK Built & Verified)  
> **Permanent Package Name / Application ID:** `com.parth.reverie` (`versionCode = 2`, `versionName = "0.6.1"`)  
> **Architecture:** Native Android · Kotlin · Jetpack Compose · Material 3 · Auth-First / Auto-Synced · Room v7 + Firebase Auth, Firestore (`reverie-db`), Storage (optional) · Hilt DI

---

## 1. Launch Flow & Core Features

**Mandatory Launch Flow:**  
`App Launch → Authentication (Google or Email/Password; no Guest Mode) → Onboarding (if new user) → Notification Permission (Android 13+, once) → Main Application`

1. **Authentication (`features/auth/`)** — Mandatory first screen with Reverie crescent emblem, welcoming headline (*"A quieter space to become who you want to be."*), **Continue with Google** (Android Credential Manager + `google.com` provider), Email/Password sign-up/sign-in, Forgot Password reset, and readable in-app Privacy Policy & Terms of Service dialogs. No Guest Mode; stale anonymous sessions are automatically cleared; signing out returns immediately to Auth with cleared back-stack.
2. **Onboarding (`features/onboarding/`)** — Optional circular profile picture picker (with preview/change/remove), display name, **multiple goal selection** across 11 goals + custom intention, and a one-time post-onboarding **Notification Permission** screen (`NotificationPermissionRoute`, Android 13+) that respects user choice.
3. **Rituals (`features/rituals/`)** — Clean daily dashboard (Reminders relocated to Settings), live Room-backed completion ring & streak, 369 Scripting, Custom Ritual Builder, dark obsidian Focus Mode, swipeable Affirmation Cards, **Guided 5-4-5 Breathing Timer** (ambient soundscape + calm TTS cues), and `AudioTrack` Frequency Sound Studio.
4. **Mind Movie (`features/mindmovie/`)** — Multiple vision boards, Android Photo Picker import with EXIF/thumbnails, drag-and-drop slide reordering, Slide Editor with `MediaRecorder` voiceovers (`4/6/8/12/15s`), optional local background music with `~25%` ducking, and fullscreen playback starting directly in **Landscape (16:9)** with instant in-player toggle to **Portrait (9:16)**.
5. **Journal (`features/journal/`)** — Angel Numbers, Coincidences, Meaningful Moments, and Daily Reflections with multi-select emotion tags, auto-saved drafts, SQL search/filter/sort, leap-year-aware Calendar, and factual Monthly Insights.
6. **Time Capsule (`features/timecapsule/`)** — Wax-sealed envelope art, preset (`7d`, `30d`, `90d`, `1y`) & custom dates, 3-part letter editor, optional 15s voice note, immutable `DRAFT → SEALED → READY_TO_OPEN → OPENED` state machine, live epoch-anchored countdown, `AlarmManager` + `WorkManager` notifications + reboot/timezone rescheduling, animated reveal, and permanent separate replies.
7. **Profile, Automatic Sync & Settings (`features/settings/`)** — Clean **Account** card (circular avatar with preview/change/remove, display name, email, expandable **Manage Profile & Goals** with multi-select chips, Sign Out with confirmation, Delete Account with permanent cloud + auth deletion). Dedicated **Notifications & Reminders** section (master toggle, permission status + **Open App Settings**, **Daily Reminder** toggle + Material 3 `TimePicker` backed by real `AlarmManager` scheduling + reboot/timezone reschedule, and **Ritual Reminders** link). Appearance & Ambient Audio controls preserved.

---

## 2. Automatic Cloud Synchronization & Firebase Setup

- **GCP / Firebase Project ID:** `smurfy-computer-df38q` (Project Number: `238364308214`, Starter Tier, `asia-south1`)
- **Android App:** `1:238364308214:android:fcc7ced083a02a3606b2d7` (`packageName = com.parth.reverie`, `displayName = Reverie`)
- **Auth Providers (live verified):** `google.com` (Web OAuth client `238364308214-6bvbc987tls8pcn9rabk5nk8vp237qhh.apps.googleusercontent.com`), Email/Password enabled.
- **Firestore Database:** Named Enterprise database **`reverie-db`** (`asia-south1`)
- **Security Rules:** [`firestore.rules`](firestore.rules) deployed to `cloud.firestore/reverie-db` (ruleset `projects/smurfy-computer-df38q/rulesets/15c4f78a-2244-4560-a14a-7f853fc8df8b`, strict owner isolation, `hasOnly` allowlists including `selectedGoalsCsv`, `photoUrl`, `notificationsEnabled`, `reminderHour`, `reminderMinute`, `audioVolume`). [`storage.rules`](storage.rules) prepared for Firebase Storage.
- **Profile Avatar Strategy:** Compresses circular photos cleanly, attempts real `FirebaseStorage` upload (`users/{uid}/profile/avatar.jpg`), and falls back seamlessly to a compact compressed JPEG data URI (`data:image/jpeg;base64,...`, `<= 78 KB`) in Firestore `photoUrl` when the Firebase Storage bucket (`gs://smurfy-computer-df38q.firebasestorage.app`) is not yet provisioned — guaranteeing cross-device restoration immediately.
- **Automatic Sync:** Zero manual backup buttons. Repositories trigger debounced automatic sync via `SyncBoundary` (`CloudSyncManager`) on create/edit/delete, propagate deletions via `sync_queue`, retry offline via `WorkManager` (`NetworkType.CONNECTED`), restore remote profile/data on sign-in, and clear local user-scoped data + alarms on sign-out for strict account isolation.

---

## 3. Database & Dependencies

- **Room:** `2.6.1`, **v7** (`MIGRATION_1_2` through `MIGRATION_6_7`; schemas `1.json`–`7.json` under `app/schemas/com.parth.reverie.core.database.ReverieDatabase/`). `MIGRATION_6_7` adds `selectedGoalsCsv`, `avatarUrl`, `avatarLocalPath`, and `email` on `user_profiles`, backfilling legacy single `primaryIntention` values safely.
- **Added Dependencies:** `firebase-storage`, `androidx.credentials:1.3.0`, `androidx.credentials-play-services-auth:1.3.0`, `googleid:1.1.1`.
- **Release R8 / ProGuard:** `isMinifyEnabled = true`, `isShrinkResources = true` with keep rules in [`app/proguard-rules.pro`](app/proguard-rules.pro); intentionally **unsigned** (`app-release-unsigned.apk`).

---

## 4. Build, Test & Release Artifact Status

- **`assembleDebug`:** PASS
- **`testDebugUnitTest`:** **77/77 PASSED** (`0` failures, `0` errors, `0` skipped), including `AuthProfileAndRemindersRefinementTest` (6/6) and `Milestone6FirebaseAndSyncTest` (10/10).
- **`lintDebug` & `lintVitalRelease`:** PASS (`0` errors, `78` warnings).
- **Unsigned Release APK (`assembleRelease`):**
  - Path: `app/build/outputs/apk/release/app-release-unsigned.apk`
  - Package: `com.parth.reverie` (`versionCode = 2`, `versionName = "0.6.1"`)
  - Size: **`3,597,583 bytes`**
  - SHA-256: `4401550a2c4829a9582a75f05f4a3b362c5365e11645e1df6ac83a6409c9f8fc`
  - Verification: ZIP clean, `apksigner verify` reports `DOES NOT VERIFY / Missing META-INF/MANIFEST.MF`, zero signing certificates in `META-INF/` (genuinely unsigned for external signing).

---

## 5. Signing & Deployment Notes for Owner

- **Release Keystore SHA Fingerprints:** When you sign `app-release-unsigned.apk` with your personal private keystore, add that keystore's **SHA-1 and SHA-256** fingerprints to your Android app (`com.parth.reverie`) in Firebase Console so Google Sign-In works seamlessly on the signed release APK.
- **Firebase Storage Bucket:** `gs://smurfy-computer-df38q.firebasestorage.app` is not provisioned yet (`404`); avatar sync works right now via compact compressed JPEG stored in Firestore `photoUrl`, and will automatically use Firebase Storage HTTPS URLs once you enable Storage and deploy [`storage.rules`](storage.rules).
- **GCP Project Display Name:** Remains `smurfy-computer-df38q` under Starter Tier (`PERMISSION_DENIED` on CLI rename); Firebase Android app display name is `Reverie`.
- **Security Rules Review:** Review [`firestore.rules`](firestore.rules) thoroughly before broad production launch.
