# Reverie

A calm, editorial, offline-first native Android application for manifestation, mindfulness, visualization, journaling, and personal growth — built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Room**, **DataStore**, **Hilt**, and **Firebase** (Auth + Cloud Firestore backup).

- **Permanent Application ID / Package Name:** `com.parth.reverie` (`versionCode = 2`, `versionName = "0.6.1"`)
- **Minimum SDK:** API 26 (Android 8.0) · **Target / Compile SDK:** API 35 (Android 15)
- **Launch Flow:** `Authentication (Google or Email/Password) → Onboarding (multi-goal & avatar) → Notification Permission → Main App`

## Core Features

1. **Authentication & Seamless Sync** — Mandatory Google Sign-In (Android Credential Manager) and Email/Password authentication with automatic cross-device sync, zero Guest Mode, deletion propagation, and strict per-user data isolation.
2. **Rituals** — Daily intention dashboard, live progress ring & streak, 369 Scripting, Custom Ritual Builder (`55×5`, `33×3`, `5×1`, custom), dark obsidian Focus Mode, swipeable Affirmation Cards, Guided **5-4-5 Breathing Timer** (ambient soundscape + calm TTS voice guide), and `AudioTrack` Frequency Studio (`432 Hz`, `528 Hz`, `6 Hz` binaural).
3. **Mind Movie** — Multiple vision boards, Android Photo Picker import with EXIF/thumbnails, drag-and-drop slide reordering, Slide Editor with `MediaRecorder` voiceovers (`4/6/8/12/15s`), optional local background music with `~25%` ducking, fullscreen immersive playback starting in **Landscape (16:9)** by default with instant in-player toggle to **Portrait (9:16)**, and native **MP4 Export** (`MediaCodec`/`MediaMuxer` → `Movies/Reverie`).
4. **Journal** — Synchronicity & Reflection Journal across **Angel Numbers**, **Coincidences**, **Meaningful Moments**, and **Daily Reflections** with removable emotion tags, auto-saved drafts, SQL search/filter/sort, leap-year-aware monthly Calendar view, and factual real-DB Monthly Insights.
5. **Time Capsule** — Future Self Time Capsule with wax-sealed envelope art, preset (`7d`, `30d`, `90d`, `1y`) & custom dates, 3-part letter editor with auto-saved drafts, optional 15s private voice recording, immutable `DRAFT → SEALED → READY_TO_OPEN → OPENED` state machine, live epoch-anchored countdown, `AlarmManager` + `WorkManager` notifications + reboot/timezone rescheduling, animated reveal, and permanent separate replies.
6. **Profile, Notifications & Settings** — Circular profile picture (gallery picker, preview, change/remove), **multiple goals** selection, Sign Out, Delete Account, dedicated **Notifications & Reminders** (master toggle, permission settings shortcut, real daily `AlarmManager` reminder with `TimePicker`, and per-ritual schedules), Appearance, and Ambient Audio.
7. **Admin Analytics Dashboard** — Hidden for regular users; visible strictly to the verified designated administrator (`parthgupta0814@gmail.com` or custom claim `admin == true`). Displays Total Users, distinct-UID DAU/WAU/MAU, activity trends, email search, and individual activity calendar heatmaps without accessing private user content.

## Firebase Setup

- **Firebase / GCP Project ID:** `smurfy-computer-df38q` (Project Number: `238364308214`, region `asia-south1`)
- **Android App:** `com.parth.reverie` (`displayName = Reverie`, `mobilesdk_app_id = 1:238364308214:android:fcc7ced083a02a3606b2d7`)
- **Config File:** `app/google-services.json` (public client config; service-account keys and secrets are excluded via `.gitignore`)
- **Auth Providers:** Google Sign-In (`google.com`) and Email/Password enabled. *(When signing the release APK with your personal keystore, add that keystore's SHA-1 and SHA-256 fingerprints to Firebase Console for Google Sign-In.)*
- **Firestore Named Database:** `reverie-db` (Enterprise Edition, `asia-south1`)
- **Security Rules & Indexes:** [`firestore.rules`](firestore.rules) (deployed to `reverie-db`), [`firestore.indexes.json`](firestore.indexes.json), and [`storage.rules`](storage.rules) (ready for Firebase Storage bucket activation).
- **Optional Custom Claim Script:** [`admin_scripts/set_admin_claim.js`](admin_scripts/set_admin_claim.js) (standalone Admin SDK helper outside `app/`; never commit service-account JSON keys).

> **Note:** `smurfy-computer-df38q` is a managed Starter Tier project whose GCP project display name cannot be renamed via CLI (`PERMISSION_DENIED`); the Firebase Android app display name is `Reverie`.

## Firestore Data Layout

All private user data is strictly isolated under `/users/{uid}` (zero admin read access):

- `journalEntries/{entryId}`
- `rituals/{ritualId}`
- `ritualHistory/{docId}`
- `affirmations/{affirmationId}`
- `dailyProgress/{dateIso}`
- `visionBoards/{boardId}` (metadata only; `mediaSyncStatus = "LOCAL_ONLY"`)
- `timeCapsules/{capsuleId}` and subcollection `replies/{replyId}` (immutable)
- `entitlements/{entitlementId}` (read-only for owner; client writes denied)

Privacy-safe admin analytics metadata lives separately (no private content):

- `/admin_user_directory/{uid}` (owner write/get, verified admin get/list)
- `/user_activity/{uid}/days/{dateIso}` (server-timestamped daily presence, owner/admin read, admin `collectionGroup("days")` list)

## Building & Testing

```bash
./gradlew assembleDebug testDebugUnitTest lintDebug
```

For milestone testing, debug APKs are built to `app/build/outputs/apk/debug/app-debug.apk`.  
For the eventual **final release** (when all milestones are complete), the release artifact must be generated unsigned at `app/build/outputs/apk/release/app-release-unsigned.apk` so it can be signed with the owner's private keystore.

See [`PROJECT_CONTEXT.md`](PROJECT_CONTEXT.md) and [`DEVELOPMENT_LOG.md`](DEVELOPMENT_LOG.md) for full architecture, schema migrations (`v1`–`v6`), and milestone history.
