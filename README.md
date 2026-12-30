# Reverie

Reverie is a calm, editorial, native Android application for manifestation, mindfulness, visualization, journaling, and personal growth. Built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Room**, **DataStore**, **Hilt**, and **Firebase**, Reverie provides a quiet, distraction-free space to build daily rituals, create cinematic Mind Movies, record meaningful reflections, and seal letters to your future self — with automatic cross-device cloud sync and strict per-user data isolation.

- **Package Name / Application ID:** `com.parth.reverie`
- **Version:** `0.6.1` (`versionCode = 2`)
- **Minimum SDK:** API 26 (Android 8.0) · **Target / Compile SDK:** API 35 (Android 15)
- **Themes:** Warm Ivory (default), Evening Dark, and Follow System
- **Launch Flow:** `Authentication (Google or Email/Password) → Initial Cloud Restore → Onboarding (new users) → Notification Permission (Android 13+, once) → Main Application`

---

## Project Overview

Many wellness and habit apps feel cluttered, gamified, or fragmented across multiple disconnected tools. Reverie brings daily scripting rituals, guided breathing, frequency audio, visual Mind Movies, synchronicity journaling, and future-self Time Capsules into one warm, minimalist mobile experience designed around editorial typography, gentle motion, and reliable offline-first persistence backed by automatic Firebase synchronization.

---

## Features

All features listed below are implemented in this repository:

- **Authentication & Account Management**
  - Mandatory first-launch authentication with **Continue with Google** (Android Credential Manager) and **Email/Password** sign-up, sign-in, and password reset (no Guest Mode).
  - Dedicated **Manage Account** screen with full-screen profile photo viewer, interactive circular photo crop/zoom/pan, editable display name, multi-select goals, and daily intention.
  - Confirmation-gated **Sign Out** that clears local in-memory/session data while preserving all Firestore and Storage cloud data.
  - Explicit checkbox-confirmed **Delete Account** with recent-login session verification **before** deleting cloud documents/files, plus inline Email/Password or Google reauthentication dialogs to prevent partial/inconsistent account states.
- **Automatic Cloud Synchronization & Data Isolation**
  - Automatic debounced Firestore sync on create, edit, and delete across profile, goals, preferences, rituals, ritual history sessions/entries, daily progress, affirmations, journal entries, Vision Board metadata, and Time Capsules/replies.
  - Smooth initial cloud restore screen before onboarding or empty dashboard states appear.
  - Offline retry queue via `WorkManager` (`NetworkType.CONNECTED`) and strict timestamp conflict resolution.
  - Complete per-user isolation under `/users/{uid}/...` with zero cross-user read/write access.
- **Personalized Profile & Multiple Goals**
  - Circular profile avatar synced via Firebase Storage with compact compressed JPEG Firestore fallback when Storage is not yet provisioned.
  - Multi-select goal chips across 11 goals (including Personal Growth, Confidence, Career Success, Financial Abundance, Better Relationships, Health & Wellbeing, Mindfulness, Inner Peace, Creativity, Spiritual Growth, and Other) plus custom daily intention.
  - Home screen displays the user's circular profile avatar next to the greeting, opening a compact profile menu sheet with **Manage Account** and **Settings**.
- **Daily Rituals & Manifestation Practices**
  - Dedicated **Daily Intention** editor bottom sheet directly from the home card (updates goals and intention without navigating to Settings).
  - Live Room-backed circular progress ring, **current streak**, and **historical best streak**.
  - Built-in **369 Scripting** (Morning 3, Afternoon 6, Night 9) plus a **Custom Ritual Builder** supporting configurable methods such as `55×5`, `33×3`, `5×1`, or any custom session/repetition schedule, reminder times, days, and start/end dates.
  - Dark obsidian (`#111116`) distraction-free **Focus Mode** with draft auto-save, lined stationery input, progress ring, pause/resume, optional haptics, and inline tone toggle.
  - Swipeable **Affirmation Cards** with flip animation, favorites filter, daily featured card, and custom CRUD.
- **Guided Breathing & Frequency Audio**
  - **5-4-5 Guided Breathing Timer** (`5s` Inhale · `4s` Hold · `5s` Exhale; `5 / 10 / 15 min` durations) with monotonic background-safe timing, continuous breathing circle animation, soft ambient background soundscape with audio ducking, and gentle Android `TextToSpeech` spoken cues with independent music/voice toggles and volume sliders.
  - **Frequency Sound Studio** using native Android `AudioTrack` (`432 Hz`, `528 Hz`, and `6 Hz` binaural beat tones) with volume, session timer, fade envelopes, and audio focus handling. *(Presented neutrally for relaxation/focus without unverified medical claims.)*
- **Mind Movie & Native MP4 Export**
  - Multiple vision boards with Android Photo Picker import, EXIF handling, app-private storage, LRU bitmap caching, and drag-and-drop slide reordering.
  - **Slide Editor** with neutral affirmation placeholder (`"Write an affirmation for this slide..."`), `4 / 6 / 8 / 12 / 15s` duration chips, optional local background music with `~25%` ducking, and `MediaRecorder` voiceovers.
  - Fullscreen cinematic player starting in **Landscape (16:9)** by default with instant in-player toggle to **Portrait (9:16)**, Ken Burns zoom, crossfades, and fade-in affirmation overlays.
  - **Native MP4 Export** (`MediaCodec` H.264/AAC + `MediaMuxer` + `MediaStore` → `Movies/Reverie`) supporting up to 1080p (with 720p/540p fallback), aspect-ratio-safe image rendering, deterministic 0-based monotonic presentation timestamps (`ExportTimestampNormalizer`), `MediaMetadataRetriever` duration validation (`ExportDurationValidator`), pre-rendered static layers/affirmations, streaming PCM audio mixing, progress stages, cancellation, preview, and sharing.
- **Synchronicity & Reflection Journal**
  - Four categories: **Angel Numbers**, **Coincidences**, **Meaningful Moments**, and **Daily Reflections**.
  - Multi-select removable emotion tags, auto-saved drafts, SQL search/category/emotion/date filtering and sorting, leap-year-aware monthly Calendar view, and factual database-derived Monthly Insights.
- **Future Self Time Capsule**
  - Wax-sealed kraft-champagne envelope illustration with smooth animated flap reveal and monotonic emerging letter layering (flap folds strictly behind the revealed letter across screen sizes).
  - Preset (`7 days`, `30 days`, `90 days`, `1 year`) and custom opening dates with validation preventing past dates.
  - Three-part letter editor with auto-saved drafts and optional **2-minute (`120s`) private voice recording** with elapsed/remaining `mm:ss` timer, auto-stop, playback preview, and graceful Firebase Storage sync.
  - Immutable forward-only state machine (`DRAFT → SEALED → READY_TO_OPEN → OPENED`), live epoch-anchored countdown, `AlarmManager` + `WorkManager` notifications (with reboot/app-update/timezone rescheduling), and permanent separate replies to your past self.
- **Notifications, Reminders & Themes**
  - Dedicated **Notifications & Reminders** section in Settings: master toggle, Android 13+ permission status with App Settings shortcut, Daily Reminder toggle + Material 3 `TimePicker`, and per-ritual reminder scheduling.
  - Warm Ivory (default), Evening Dark, and Follow System themes.
- **Admin Dashboard & Activity Analytics**
  - Completely hidden for regular users; visible only to the verified designated administrator (`email_verified == true` and custom claim `admin == true` or verified admin email).
  - Displays Total Users, distinct-UID DAU / WAU / MAU, Compose `Canvas` activity trends (DAU, WAU, MAU, New Users), email search, and individual activity calendar heatmaps — with **zero** access to private user content.

---

## Technology Stack

| Layer | Technologies |
| --- | --- |
| Language & UI | Kotlin, Jetpack Compose, Material 3, Navigation Compose |
| Architecture & DI | MVVM + Repository + Use Cases, Hilt (Dagger), Kotlin Coroutines & Flow |
| Local Persistence | Room Database (`v7`, schemas `1.json`–`7.json`, KSP), DataStore Preferences |
| Cloud & Auth | Firebase Authentication (`google.com` + Email/Password), Cloud Firestore (Enterprise named DB `reverie-db`), Firebase Storage, Android Credential Manager |
| Background Work | `WorkManager`, `AlarmManager`, `BroadcastReceiver` (reboot/timezone/update reschedule) |
| Media & Audio | `MediaCodec`, `MediaMuxer`, `MediaExtractor`, `MediaMetadataRetriever`, `MediaStore`, `MediaRecorder`, `MediaPlayer`, `AudioTrack`, `TextToSpeech` |
| Testing | JUnit 4, Kotlinx Coroutines Test, Robolectric, Turbine, Room Testing |
| Build Tooling | Gradle `8.8` Kotlin DSL, Android Gradle Plugin, KSP, R8 / ProGuard (release) |

---

## Project Architecture

```text
app/src/main/java/com/parth/reverie/
├── core/
│   ├── audio/          # AudioTrack frequency engine, breathing ambient engine, TTS guide, mixer, recorder
│   ├── common/         # Date/time helpers, TimeProvider, type-safe SavedStateHandle readers
│   ├── database/       # ReverieDatabase (v7), entities, DAOs, migrations 1->7
│   ├── datastore/      # DataStore Preferences source
│   ├── designsystem/   # Theme (Warm Ivory / Evening Dark), typography, celestial illustrations, components
│   ├── firebase/       # Auth service, Credential Manager, Firestore sync, avatar manager, activity tracker, admin repo
│   ├── media/          # Photo import, EXIF rotation, thumbnails, LruCache bitmap loader
│   ├── navigation/     # ReverieRoutes and nested ReverieNavHost
│   ├── notifications/  # Daily, ritual, and Time Capsule schedulers & receivers
│   └── storage/        # App-private media & audio file management
├── data/
│   ├── local/          # Local data mappers
│   ├── remote/         # SyncBoundary interface
│   └── repositories/   # Repository implementations
├── di/                 # Hilt modules
├── domain/
│   ├── models/         # Pure Kotlin domain models & calculators
│   ├── repositories/   # Repository contracts
│   └── usecases/       # Business logic & validation use cases
└── features/
    ├── admin/          # Admin Dashboard & per-user activity calendar
    ├── auth/           # Mandatory first-launch sign-in / registration / reset
    ├── journal/        # Dashboard, editor, search, calendar, insights
    ├── mindmovie/      # Gallery, board detail, slide editor, player, native MP4 exporter
    ├── onboarding/     # Multi-goal setup, optional avatar, notification prompt
    ├── rituals/        # Home dashboard, avatar menu, intention sheet, focus mode, builder, history, affirmations, breathing, audio, reminders
    ├── settings/       # Preferences screen, dedicated ManageAccountScreen, shared photo/reauth dialogs
    └── timecapsule/    # Dashboard, 3-part editor, detail/reveal screen, wax-seal envelope animation
```

Additional repository files:
- `firestore.rules` — Owner-isolated Firestore Security Rules (deployed to `reverie-db`).
- `firestore.indexes.json` — Firestore index definitions.
- `storage.rules` — Owner-isolated Firebase Storage rules for avatars and Time Capsule voice notes.
- `admin_scripts/set_admin_claim.js` — Standalone optional Admin SDK script (outside `app/`) for assigning `{ admin: true }` custom claims.
- `app/schemas/` — Exported Room schemas `1.json` through `7.json`.

---

## Firebase Configuration

To connect your own Firebase project when cloning Reverie:

1. Create a Firebase project in the [Firebase Console](https://console.firebase.google.com/).
2. Register an Android app using package name **`com.parth.reverie`**.
3. Add your debug and release keystore **SHA-1** and **SHA-256** fingerprints in **Project Settings → General** (required for Google Sign-In via Credential Manager).
4. Download the generated `google-services.json` and place it at `app/google-services.json`.
5. Under **Authentication → Sign-in method**, enable **Google** and **Email/Password**.
6. Create a Cloud Firestore database (if using a named database other than `(default)`, update the database name in the app's Firebase Hilt module) and deploy `firestore.rules` and `firestore.indexes.json`.
7. Optionally enable **Firebase Storage** and deploy `storage.rules` to store profile avatars and 2-minute Time Capsule voice notes directly in Cloud Storage. *(When Storage is unprovisioned, avatars fall back automatically to compact compressed JPEG data URIs in Firestore, and Time Capsule voice recordings degrade gracefully to local playback without crashing.)*
8. For Admin Dashboard access, set a server-side custom claim `{ admin: true }` using `admin_scripts/set_admin_claim.js` with your local service-account credentials (never commit any service-account JSON key).

> **Existing project reference:** Firebase Android app `com.parth.reverie` (`displayName = Reverie`) is configured on `smurfy-computer-df38q` with named Enterprise Firestore database `reverie-db` (`asia-south1`).

---

## Installation and Setup

1. **Prerequisites:**
   - Android Studio Ladybug (or newer)
   - JDK 17+
   - Android SDK Platform 35 & Build Tools `35.0.0`
2. **Clone the repository:**
   ```bash
   git clone https://github.com/parthgupta0814/Reverie.git
   cd Reverie
   ```
3. **Open in Android Studio** and allow Gradle sync to download dependencies.
4. Ensure `app/google-services.json` matches your Firebase project (see **Firebase Configuration** above).
5. Ensure `local.properties` points to your local Android SDK (`sdk.dir=...`). Never commit `local.properties`.

---

## Build Instructions

Run verification checks and build a debug APK:

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

Build the optimized **unsigned release APK** (R8 shrinking and resource shrinking enabled; intentionally unsigned for external signing):

```bash
./gradlew assembleRelease
```

Outputs:
- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- Unsigned Release APK: `app/build/outputs/apk/release/app-release-unsigned.apk`

---

## Package Information

- **Application ID / Package Name:** `com.parth.reverie`
- **Namespace:** `com.parth.reverie`
- **Version Name:** `0.6.1`
- **Version Code:** `2`
- **Min SDK:** `26` (Android 8.0)
- **Target / Compile SDK:** `35` (Android 15)

---

## Security and Privacy

- **Strict Data Isolation:** All user documents live under `/users/{uid}/...` with `request.auth.uid == uid` enforced by `firestore.rules`. Admin analytics endpoints (`/admin_user_directory`, `/user_activity`) never expose private journal entries, rituals, Mind Movies, or Time Capsule letters.
- **Server-Protected Entitlements:** `/users/{uid}/entitlements/{entitlementId}` denies all client writes.
- **Safe Account Deletion:** Deleting an account checks session freshness **before** deleting any cloud data and prompts reauthentication (password or Google) when required, preventing partial/inconsistent account deletion.
- **Credential Hygiene:** `.gitignore` excludes `*.jks`, `*.keystore`, `*.apk`, `*.aab`, `local.properties`, `build/`, `*service-account*.json`, `*adminsdk*.json`, `*.pem`, `*.p12`, `*.key`, and `.env*` files. Never commit private signing keys, passwords, or Admin SDK service-account keys.
- **Client Config Note:** `app/google-services.json` contains standard Firebase Android client identifiers (not Admin/service-account secrets). Replace it with your own project's file when building a separate deployment.

---

## Release Information

Final release APKs are produced **unsigned** (`app-release-unsigned.apk` / `Reverie-Unsigned-Release.apk`) so the repository owner can sign the binary externally using a private release keystore.

To sign the unsigned APK locally:

1. Sign using `apksigner` (from Android Build Tools) or a trusted Android APK signer tool with your own private keystore:
   ```bash
   apksigner sign --ks /path/to/your-release.jks --out Reverie-Signed-Release.apk Reverie-Unsigned-Release.apk
   ```
2. Verify the signature:
   ```bash
   apksigner verify --verbose Reverie-Signed-Release.apk
   ```
3. Register that release keystore's **SHA-1 and SHA-256** fingerprints in Firebase Console so Google Sign-In works on installed release builds.

---

## Known Limitations

- **On-Device Hardware Verification:** Automated builds and unit/Robolectric tests run in a headless Linux environment without a physical Android device or hardware H.264/AAC encoders. On-device smoke testing is recommended for Mind Movie MP4 export across device chipsets, Google/email reauthentication during account deletion, live OS notification delivery, and audio focus transitions.
- **Firebase Storage Provisioning:** The configured Firebase Storage bucket (`gs://smurfy-computer-df38q.firebasestorage.app`) is not yet enabled in Firebase Console (`404`). Profile avatars automatically use compact JPEG Firestore fallback, and Time Capsule voice note Storage sync activates automatically once the bucket is enabled and `storage.rules` is deployed.
- **Mind Movie Media Sync:** Vision Board metadata and affirmations sync to Firestore; large slide image binaries and voiceovers remain in app-private local storage.

---

## Documentation

- [`CHANGELOG.md`](CHANGELOG.md) — Release and milestone changelog.
- [`BUILD_LOG.md`](BUILD_LOG.md) — Verified build, test, lint, and unsigned release APK logs.
- [`PROJECT_CONTEXT.md`](PROJECT_CONTEXT.md) — Architecture, Firebase, and database summary.
- [`DEVELOPMENT_LOG.md`](DEVELOPMENT_LOG.md) — Detailed chronological engineering log.

---

## License

No open-source license file is included in this repository. All rights are reserved by the repository owner (`parthgupta0814`) unless a license is explicitly added.
