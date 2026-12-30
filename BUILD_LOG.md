# Build Log — Reverie Final Release

All entries below record actual verified builds executed in this environment. No metrics or results have been fabricated.

---

## Final Stabilization Release Build (`0.6.1`, code `2`)

| Field | Value |
| --- | --- |
| **Build Date (UTC)** | `2026-12-30T03:00:27Z` |
| **Build Variant** | `release` (R8 minification & resource shrinking enabled) |
| **Package Name / Application ID** | `com.parth.reverie` |
| **Version** | `versionName = "0.6.1"`, `versionCode = 2` |
| **SDK Levels** | `minSdk = 26`, `targetSdk = 35`, `compileSdk = 35` |
| **Build Tooling** | Gradle `8.8`, JDK `21`, Android Build Tools `35.0.0` |
| **Build Command** | `./gradlew testDebugUnitTest lintDebug assembleRelease --no-daemon` |
| **Build Result** | `BUILD SUCCESSFUL in 5m 51s` (`101 actionable tasks: 29 executed, 72 up-to-date`) |
| **Release Output** | `app/build/outputs/apk/release/app-release-unsigned.apk` |
| **Distribution Filename** | `Reverie-Unsigned-Release.apk` |
| **APK File Size** | `3,757,799 bytes` (~`3.58 MiB`) |
| **SHA-256** | `555e2a0553c09045cd27e8546b0299f8ae659ae5c49c15e81d9e1fafb2cd1be6` |
| **ZIP Integrity (`unzip -tq`)** | `No errors detected in compressed data of Reverie-Unsigned-Release.apk.` |
| **Signing Status** | **UNSIGNED** (`apksigner verify`: `DOES NOT VERIFY / ERROR: Missing META-INF/MANIFEST.MF`; zero `.RSA`, `.DSA`, `.EC`, `.SF`, `.MF` entries in `META-INF/`) |

---

## Unit Test Results (`testDebugUnitTest`)

**TOTAL: `105` tests · `0` failures · `0` errors · `0` skipped**

| Test Suite | Tests | Failures | Errors | Skipped |
| --- | ---: | ---: | ---: | ---: |
| `AuthProfileAndRemindersRefinementTest` | 6 | 0 | 0 | 0 |
| `CoreDomainAndNavigationTest` | 7 | 0 | 0 | 0 |
| `FeatureImprovementsTest` | 7 | 0 | 0 | 0 |
| `FeaturePolishAndAdminTest` | 13 | 0 | 0 | 0 |
| `FinalReleaseEnvelopeAnimationTest` | 3 | 0 | 0 | 0 |
| `Milestone2PersistenceTest` | 5 | 0 | 0 | 0 |
| `Milestone2RitualsTest` | 9 | 0 | 0 | 0 |
| `Milestone3MindMovieTest` | 6 | 0 | 0 | 0 |
| `Milestone3PersistenceTest` | 3 | 0 | 0 | 0 |
| `Milestone4JournalTest` | 8 | 0 | 0 | 0 |
| `Milestone4PersistenceTest` | 2 | 0 | 0 | 0 |
| `Milestone5PersistenceTest` | 4 | 0 | 0 | 0 |
| `Milestone5TimeCapsuleTest` | 5 | 0 | 0 | 0 |
| `Milestone6FirebaseAndSyncTest` | 10 | 0 | 0 | 0 |
| `Milestone8BugFixesAndOptimizationTest` | 7 | 0 | 0 | 0 |
| `Milestone9UxAndProfileTest` | 5 | 0 | 0 | 0 |
| `OnboardingAndRitualsViewModelTest` | 3 | 0 | 0 | 0 |
| `PersistenceVerificationTest` | 2 | 0 | 0 | 0 |

---

## Android Lint (`lintDebug` & `lintVitalRelease`)

- **Errors:** `0`
- **Warnings:** `78` (non-blocking dependency/version/unused-resource hints; no fatal or error-level findings)
- **HTML Report (local build dir, gitignored):** `app/build/reports/lint-results-debug.html`

---

## Issues Caught & Fixed During Stabilization Build

1. **Initial run (`2026-12-29T17:03:21Z`):** `FinalReleaseEnvelopeAnimationTest > letterEmergesMonotonicallyFromTuckedToRevealed` failed because `sheetTop` dipped slightly (`78.3 → 81.0`) around `openProgress = 0.50` while the envelope body shifted downward concurrently with letter emergence.
2. **Resolution:** Updated `EnvelopeGeometryCalculator.compute()` in `EnvelopeIllustration.kt` to settle the envelope downward over `0.0–0.55`, then lift the letter strictly monotonically over `0.55–1.0`. Re-ran full build, tests, lint, and unsigned release APK — all `105/105` tests passed.

---

## Prior Milestone Release Build History

| Milestone | Date (UTC) | Commit | Tests | Lint Errors | Unsigned Release Size |
| --- | --- | --- | --- | ---: | ---: |
| Milestone 9 | `2026-12-28` | `e02aaf5` | `102/102` | `0` | `3,757,799 bytes` |
| Milestone 8 | `2026-12-28` | `4e775cd` | `97/97` | `0` | `3,679,547 bytes` |
| Feature Polish & Admin | `2026-12-28` | `afd8aee` | `90/90` | `0` | `3,663,163 bytes` |
| Auth / Profile / Auto-Sync | `2026-12-28` | `0cf0112` | `77/77` | `0` | `3,597,583 bytes` |

---

## Environment Notes

- No private keys, keystores, passwords, or service-account tokens are stored in this repository or build log.
- Headless Linux VM does not include an Android emulator or hardware H.264/AAC encoders; on-device smoke QA is recommended for MP4 export across device chipsets, live Google Sign-In/reauthentication, and notification delivery after signing.
