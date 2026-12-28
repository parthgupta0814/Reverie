# Reverie — Project Context

> **Status:** Milestone 6 (Firebase Backend, Authentication, Cloud Backup & Permanent Package Rename) Complete — Stopped before Milestone 7  
> **Permanent Package Name / Application ID:** `com.parth.reverie`  
> **Architecture:** Native Android · Kotlin · Jetpack Compose · Material 3 · Offline-First / Guest-First · Room Primary + Firebase Firestore Cloud Backup · Hilt DI

---

## 1. Product Overview

**Reverie** is a calm, editorial, guest-first native Android application focused on manifestation, mindfulness, visualization, journaling, and personal growth. Room remains the primary local source of truth; Firebase Authentication and Cloud Firestore provide optional cloud backup and cross-device synchronization.

All core sections are implemented:

1. **Rituals** — Daily intention dashboard, live Room-backed completion ring & streak, 369 Scripting, Custom Ritual Builder, dark obsidian Focus Mode, swipeable Affirmation Cards, **Guided 5-4-5 Breathing Timer** (Inhale 5s · Hold 4s · Exhale 5s, 14s cycle) with original seamless ambient soundscape + calm TTS voice cues + independent music/voice controls, AudioTrack Frequency Sound Studio, and AlarmManager Reminders.
2. **Mind Movie** — Multiple vision boards, Android Photo Picker import with EXIF orientation & thumbnails, LRU memory-safe image caching, drag-and-drop slide reordering, Slide Editor with `MediaRecorder` voiceovers & `4/6/8/12/15s` duration chips, optional local background music with smooth `~25%` voiceover ducking, and **immersive fullscreen playback starting directly in Landscape (16:9) by default with instant in-player toggle to Portrait (9:16)**. Media remains `LOCAL_ONLY` on device; Firestore syncs board metadata only.
3. **Journal** — Synchronicity & Reflection Journal across **Angel Numbers**, **Coincidences**, **Meaningful Moments**, and **Daily Reflections** with quick-select angel numbers, prompts, removable multi-select emotion tags, auto-saved drafts, indexed SQL search/filter/sort, leap-year-aware monthly Calendar view, and factual real-DB Monthly Insights.
4. **Time Capsule** — Future Self Time Capsule with signature kraft-champagne envelope & wax seal illustration, preset (`7d`, `30d`, `90d`, `1y`) & custom opening dates, 3-part letter editor with auto-saved drafts, optional 15-second private voice recording, strict `DRAFT → SEALED → READY_TO_OPEN → OPENED` immutability state machine, epoch-anchored live countdown, `AlarmManager` + `WorkManager` notifications + reboot/timezone rescheduling, animated flap-unfold reveal, and permanent separate `capsule_replies`.
5. **Account, Auth & Cloud Backup (Milestone 6)** — Guest-first Firebase Anonymous Auth, Email/Password registration & sign-in, UID-preserving guest-to-account credential linking (`linkWithCredential`), password reset, logout, account deletion (cloud backup + auth user), offline-first Room `sync_queue` (v6), `WorkManager` auto-sync (`NetworkType.CONNECTED`), exponential retry backoff, deterministic `(updatedAtEpochMs, version)` conflict resolution, strict owner-isolated Firestore Security Rules, and read-only server-only Pro entitlement structure.

---

## 2. Firebase Configuration & Security

- **GCP / Firebase Project ID:** `smurfy-computer-df38q` (Project Number: `238364308214`, Starter Tier)
- **Android App Registration:** `1:238364308214:android:fcc7ced083a02a3606b2d7` (`packageName = com.parth.reverie`, `displayName = Reverie`)
- **Config File:** [`app/google-services.json`](app/google-services.json) (public client configuration only — never service-account keys)
- **Project Display Name Note:** Managed Starter Tier rejected `gcloud projects update --name="Reverie"` with `PERMISSION_DENIED`; the Firebase Android app display name is `Reverie`. Rename the GCP project display name in Console later if upgraded.
- **Firestore Database:** Named Enterprise database **`reverie-db`** in region **`asia-south1`** (Mumbai, India) — configured in `FirebaseModule` via `REVERIE_FIRESTORE_DATABASE_ID = "reverie-db"`.
- **Deployed Security Rules:** [`firestore.rules`](firestore.rules) deployed to `cloud.firestore/reverie-db` (ruleset `projects/smurfy-computer-df38q/rulesets/3b010933-ea16-410a-a597-611bb2ae6c29`, audited **4/5** with `hasOnly` allowlists, owner isolation by `request.auth.uid == userId`, forward-only `timeCapsules` state machine, immutable sealed letters & replies, safe regex ID guards, and **server-only** `/users/{uid}/entitlements/{entitlementId}`).
- **Auth Provider Manual Step Required:** Live probe to `identitytoolkit.googleapis.com` returned HTTP 400 `ADMIN_ONLY_OPERATION`. Enable **Anonymous** and **Email/Password** in Firebase Console (`Authentication > Sign-in method`) before live end-to-end Auth testing.

### Firestore Structure (under `/users/{uid}`)
- `profile/main` (user profile, theme, reminder, audio & sync prefs metadata)
- `journalEntries/{entryId}`
- `rituals/{ritualId}`
- `affirmations/{affirmationId}`
- `dailyProgress/{dateIso}`
- `visionBoards/{boardId}` (metadata only; `mediaSyncStatus = "LOCAL_ONLY"`)
- `timeCapsules/{capsuleId}` + subcollection `replies/{replyId}` (immutable once created)
- `entitlements/{entitlementId}` (read-only by owner; **write denied** to clients — server/Admin SDK only)

---

## 3. Technology Stack & Versions

Defined in [`gradle/libs.versions.toml`](gradle/libs.versions.toml):

- **Gradle Wrapper:** `8.8` · **AGP:** `8.6.1` · **Kotlin:** `2.0.21` · **KSP:** `2.0.21-1.0.27` · **Google Services Plugin:** `4.4.2`
- **Firebase BoM:** `33.7.0` (`firebase-auth`, `firebase-firestore`) · `kotlinx-coroutines-play-services:1.9.0`
- **SDK Targets:** `minSdk = 26`, `compileSdk = 35`, `targetSdk = 35`, Java/Kotlin target `17`
- **Jetpack Compose BOM:** `2024.12.01` · **Navigation Compose:** `2.8.5` · **Lifecycle:** `2.8.7`
- **Room Database:** `2.6.1` (KSP, `exportSchema = true`, **v6** with `MIGRATION_1_2` through `MIGRATION_5_6`, schemas `1.json`–`6.json` under `app/schemas/com.parth.reverie.core.database.ReverieDatabase/`)
- **DataStore Preferences:** `1.1.1` · **WorkManager:** `2.10.0` · **Coroutines:** `1.9.0` · **Hilt DI:** `2.52`
- **Testing:** JUnit `4.13.2`, Robolectric `4.14.1`, `kotlinx-coroutines-test:1.9.0`, Turbine `1.2.0`, `room-testing:2.6.1`, `androidx.test:core:1.6.1`

---

## 4. Notable Components Added / Updated in Milestone 6

- **Permanent Package Rename:** `com.reverie.app` → `com.parth.reverie` across `app/build.gradle.kts`, `AndroidManifest.xml`, Kotlin sources, tests, and Room schema directory (0 stale refs).
- `domain/models/CloudModels.kt` — `SyncStatus`, `SyncOperation`, `SyncConflictResolution`, `AuthAccountState`, `ProEntitlement`, `CloudSyncSummary`, `SyncQueueRecord`, `CloudSyncConflictResolver`, `SyncBackoffCalculator`, `CloudMediaSyncPolicy`, `AccountMigrationPlanner`.
- `core/database/entity/SyncQueueEntity.kt`, `dao/SyncQueueDao.kt`, `DatabaseMigrations.kt` (`MIGRATION_5_6`), `ReverieDatabase.kt` (v6).
- `core/firebase/FirebaseAuthService.kt`, `FirestoreSyncService.kt` (targets `reverie-db`), `CloudSyncManager.kt` (`WorkManager` `CloudSyncWorker` + `SyncBoundary`).
- `di/AppModules.kt` — `FirebaseModule`, `provideSyncQueueDao`, `CloudSyncManager` binding.
- `features/auth/AuthViewModel.kt`, `AuthScreen.kt` & `core/navigation/ReverieRoutes.kt` / `ReverieNavHost.kt` (`AUTH` route, bottom bar hidden).
- `features/settings/SettingsViewModel.kt`, `SettingsScreen.kt` — warm editorial **Account & Cloud Sync** card (status, email/UID, read-only `FREE`/`PRO` badge, last synced, pending count, error/status messages, auto-sync toggle, Backup & Sync Now, Sign In / Upgrade / Sign Out, Delete Account dialog).
- `app/src/test/java/com/parth/reverie/Milestone6FirebaseAndSyncTest.kt` (10 tests).

---

## 5. Build & Test Status (Milestone 6)

- **Debug Build (`assembleDebug`):** PASS (`app/build/outputs/apk/debug/app-debug.apk`, `24,287,047 bytes`, SHA-256 `e0c25083c2e95650026ac901e11aec5a2a577c005cf96b254c904815ed56f0b7`, `package: name='com.parth.reverie'`, `apksigner` v2 & ZIP verified).
- **Unit & Robolectric Persistence Tests (`testDebugUnitTest`):** **71/71 PASSED** (`0` failures, `0` errors, `0` skipped):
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
  - `Milestone6FirebaseAndSyncTest` (10/10)
  - `OnboardingAndRitualsViewModelTest` (3/3)
  - `PersistenceVerificationTest` (2/2)
- **Android Lint (`lintDebug`):** PASS (`0` errors, `67` warnings).

---

## 6. Future Final Release APK Policy (Permanent)

- For **intermediate milestones** (like M6), continue delivering debug APKs (`app/build/outputs/apk/debug/app-debug.apk`) for testing.
- When **all planned milestones are complete** for final release, generate an **unsigned** release APK at `app/build/outputs/apk/release/app-release-unsigned.apk` (never sign with a debug key or custom keystore; the user signs personally with their own private keystore).

---

## 7. Pending Items & Limitations

- **Enable Firebase Auth Providers:** Anonymous & Email/Password sign-in toggles must be turned ON manually in Firebase Console before live Auth / guest-linking / Firestore round-trip testing succeeds (currently HTTP 400 `ADMIN_ONLY_OPERATION`).
- **GCP Project Display Name:** Still `smurfy-computer-df38q` due to Starter Tier `PERMISSION_DENIED` on `projects.update`; Firebase Android app display name is `Reverie`.
- **Ritual Session History Sync:** Firestore rules already allow `ritualHistory`; client sync currently syncs profile, journal entries, rituals, affirmations, daily progress, vision board metadata, and time capsules + replies.
- **MP4 Export:** `MindMovieExportCapability.IS_AVAILABLE = false` pending real-device encoder verification.
- **Security Rules Review:** Deployed rules were generated and audited for prototyping (`4/5`); review thoroughly before any public production launch.
- **On-Device QA Recommended:** After enabling Auth providers, verify live guest anonymous sign-in, guest-to-email UID-preserving linking, offline edit → reconnect auto-sync, delete account flow, and prior hardware features (Mind Movie rotation, Breathing audio, 15s capsule voice note, alarm delivery).
