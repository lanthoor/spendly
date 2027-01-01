# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

**Spendly** is an Android expense tracker built with Kotlin and Jetpack Compose, for personal finance in India. Expenses, income, receipts and budgets stay on the phone: there is no cloud sync and no bank integration. The app is not entirely offline, though. Release builds check the app and device with Play Integrity through a backend (see [Network use](#network-use)).

**Package:** `dev.lanthoor.spendly`

**Version:** `versionName` and `versionCode` in `app/build.gradle.kts`

## Build & Test Commands

```bash
# Build the project
./gradlew build

# Run unit tests
./gradlew test

# Run instrumented tests (requires device/emulator)
./gradlew connectedAndroidTest

# Run lint checks
./gradlew lint

# Install debug build on device
./gradlew installDebug

# Generate release AAB
./gradlew bundleRelease

# Generate test coverage report (unit tests only)
./gradlew jacocoTestReport

# Dependabot cannot do this, so do it on each of its Gradle pull requests (see below).
# After changing a plugin or library version, write the download checksums again (both lines).
# If CI then reports a file that is missing, run them again with GRADLE_USER_HOME set to an empty folder.
./gradlew --write-verification-metadata sha256 -x validateSigningRelease checkArchitectureBoundaries testDebugUnitTest lint assembleDebug assembleDebugAndroidTest jacocoTestReport assembleRelease bundleRelease
./gradlew --write-verification-metadata sha256 -I gradle/other-systems.gradle :app:resolveOtherSystems
```

**Dependabot pull requests that change a Gradle plugin or library** fail their checks until the checksums are written. Claude does this when asked: check the pull request's branch out in its own worktree, run the two `--write-verification-metadata` lines above, look through what changed in `gradle/verification-metadata.xml` (only the bumped libraries and what they pull in should be new), commit and push to that branch. After such a push Dependabot no longer rebases the branch by itself.

**Note:** Instrumented tests run with orchestrator disabled on CI. Test animations are disabled for consistency.

## Architecture

The project follows **MVVM + Clean Architecture** with clear separation of concerns:

```
app/src/main/java/dev/lanthoor/spendly/
├── core/          # Shared value types, formatting and the clock
├── data/          # Room database, DataStore, backup format, repository implementations
├── domain/        # Domain models, repository interfaces, use cases, SMS parsing
├── feature/       # Entry points that one feature offers to another
├── ui/            # Screens, shared components, navigation, theme, app-level ViewModels
├── di/            # Hilt modules
├── receivers/     # Incoming bank SMS
├── utils/         # Android helpers: receipts, files, images, notifications
└── workers/       # Background work
```

Package rules are in `docs/architecture/package-boundaries.md` and checked by `./gradlew checkArchitectureBoundaries`.

### Key Architectural Patterns

1. **Repository Pattern**: Repositories abstract data sources, exposing Flow-based reactive streams
2. **StateFlow/Flow**: All data flows are reactive using Kotlin Flow
3. **Hilt DI**: All dependencies injected via Hilt (ViewModels, Repositories, DAOs)
4. **Entity-Model Separation**: Room entities in `data/local/entities`, domain models in `domain/model`
5. **ViewModel State Management**: ViewModels expose UI state via StateFlow

## Database

Room, in `data/local/SpendlyDatabase.kt`. The current version is `SpendlyDatabase.VERSION`, the entities are listed in its `@Database` annotation and the exported schemas are in `app/schemas/`. The database is not encrypted; it sits in the app's private storage.

### Currency Handling

**CRITICAL:** All monetary amounts are stored as `Long` in **paise** (₹1.00 = 100 paise) to avoid floating-point precision issues.

```kotlin
// Correct
val amountInPaise: Long = 10050L  // ₹100.50

// Never do this
val amountInRupees: Double = 100.50  // ❌ WRONG
```

`core/money/CurrencyUtils.kt` converts between paise and text, and `core/ui/format/MoneyFormat.kt` formats amounts for the screen.

### Migrations

Every migration is in `SpendlyDatabase.kt`, and none of them is destructive.

When adding one:
1. Increment `SpendlyDatabase.VERSION`
2. Create `MIGRATION_X_Y` object in `SpendlyDatabase.kt`
3. Add it to `SpendlyDatabase.MIGRATIONS`
4. Cover it in `DatabaseUpgradeTest`

## Performance

- `app/src/release/generated/baselineProfiles/` is the baseline profile that ships. Make it again after large UI or startup changes with `./gradlew :app:generateReleaseBaselineProfile`, on a throwaway emulator that is offline. It needs the release signing variables. On Windows, a deep checkout path can stop the file being copied from the device.
- `./gradlew :baselineprofile:connectedBenchmarkReleaseAndroidTest` times cold starts. On an emulator add `-Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.suppressErrors=EMULATOR`.
- Debug builds log StrictMode violations and run LeakCanary. Release builds have neither.

## Key Technical Constraints

1. **Data stays on the phone**: No cloud sync, no bank API, and nothing about the user's money goes over the network
2. **Currency**: INR only (₹), stored as Long (paise)
3. **SDK levels**: `minSdk`, `targetSdk` and `compileSdk` are in `app/build.gradle.kts`
4. **I/O Operations**: Always use `Dispatchers.IO` for database/file operations
5. **No Destructive Migrations**: Database migrations must preserve all user data

### Network use

- **Play Integrity** (release builds only; debug builds skip it): the app gets a token from Google and sends it to the Spendly backend (`data/remote/BackendIntegrityApi.kt`). The backend address and Google Cloud project number come from environment variables or `local.properties` at build time. If the check can't reach Google, the app opens anyway.
- **AI enrichment** (optional) runs on the device with ML Kit; Android may download the model.

A release build made without the project number shows "Spendly can't run here" while online. To try one, start it offline.

## Feature Domains

### SMS Auto-Detection

- Off until the user turns on "Read bank SMS"
- `domain/sms/SmsParser.kt` picks a parser from `domain/sms/parsers/`, one for each bank or payment source, and scores the reading from 0.0 to 1.0
- Readings scored 0.7 or higher become transactions, for the user to check

### Analytics

Charts are drawn on Canvas, with no chart library (`ui/screens/analytics/components/`), and are described for TalkBack.

### Recurring Transactions

- `RecurringTransactionProcessor.kt` creates the transactions that are due, after the app starts and from a daily `RecurringTransactionWorker`
- Frequencies: Daily, Weekly, Monthly

### Budget Notifications

- `BudgetNotificationWorker` runs every 6 hours via WorkManager
- Alerts at 75% and 100% thresholds
- Notifications via `NotificationManagerCompat`

### App Lock

- Biometric authentication (fingerprint/face unlock)
- Configurable timeout: Immediately, 1min, 5min, 15min
- Lifecycle-aware via `AppLockViewModel`

### Receipt Management

- Supported formats: JPG, PNG, WebP, PDF
- Images compressed to max 1920px, 5MB per file (`utils/ImageCompressor.kt`)
- `utils/ReceiptStore.kt` adds and deletes receipts; the files are in app-private storage
- Deleting an expense deletes its receipts

### Import/Export

- Complete JSON backup/restore functionality
- An export can have a password (`BackupCipher`): AES-CTR with HMAC, keys from PBKDF2, never saved or logged
- Exports all data: transactions, receipts (Base64), budgets, categories, accounts
- 500MB file size limit
- Validation and progress tracking during import

## UI Components & Patterns

### Navigation

- Four main destinations (Dashboard, Transactions, Analytics, Settings) in a floating bar, with a button to add a transaction
- Routes are in `ui/navigation/Screen.kt`, the graph in `SpendlyNavHost.kt`

### Common UI Patterns

1. Adding and editing a transaction are full screens (`ui/screens/editor/`); accounts, budgets and recurring transactions have editors of their own
2. **State Hoisting**: ViewModels expose `StateFlow<UiState>`, UI collects as state
3. **Theme-Aware Colors**: Use `adjustForTheme()` for semantic colors
4. **Resource Strings**: All user-facing text in `res/values/strings.xml`

### Theme System

- Light, Dark or System, and a choice of colour schemes, kept in DataStore
- No dynamic colour
- Defined in `ui/theme/`

## Testing

- Unit and screen tests are in `app/src/test/`. Screen tests run with Robolectric and compare against pictures in `app/src/test/screenshots`. Run: `./gradlew testDebugUnitTest`
- Instrumented tests are in `app/src/androidTest/`, for what needs a real device, such as the database, camera and TalkBack. Run: `./gradlew connectedAndroidTest`
- Code that both use is in `app/src/sharedTest/`
- `test-input.py` fills an emulator with made-up data (see `TEST_DATA_README.md`)

## Dependency Injection (Hilt)

Modules are in `di/`. ViewModels are injected with `@HiltViewModel` and `@Inject constructor()`, workers with `@HiltWorker`.

## Background Work

In `workers/`: recurring transactions (daily), budget alerts (every 6 hours), adding a transaction from an incoming SMS, scanning older SMS, and keeping a backup or restore going when the app is left.

## Commit Conventions

This project uses **Conventional Commits**:
- `feat:` - New features
- `fix:` - Bug fixes
- `docs:` - Documentation
- `refactor:` - Code restructuring
- `test:` - Test additions/changes
- `chore:` - Maintenance (version bumps, dependency updates)

Pull request titles should also follow Conventional Commit format.
For architecture migration work, use `chore(architecture): phase <n> <scope>`.

## Release Process

1. Run the database and migration tests on an emulator, on the commit you are about to release: `./scripts/database-tests.sh` (in Git Bash on Windows). Release only if it says they passed. GitHub Actions has no emulator and does not run them, so this also comes before starting the Prepare Release workflow.
   - Use the laptop's emulator while the laptop is available, and a Limrun emulator when it is offline. The `lim` CLI reads its key from `LIM_API_KEY`; never commit the key.
   - On Limrun, build first, so that the emulator's time goes on the tests: `./gradlew assembleDebug assembleDebugAndroidTest`. Then:
     1. `lim android create --no-connect --region us-east1 --hard-timeout 45m --inactivity-timeout 10m --json`. Its output holds a token: take the instance ID from it without printing or logging it.
     2. `lim android connect --id ID --no-create`, in the background, until the device shows in `adb devices`.
     3. `./scripts/database-tests.sh`. If it says the device does not look like an emulator, set `ANDROID_SERIAL` to the name `adb devices` shows.
     4. `lim android delete ID`, always, whether the tests passed or not.
   - The run uninstalls the app from the emulator, with its data.
2. Update `versionName` and `versionCode` in `app/build.gradle.kts`. The name is `YYYY.M.N`: year, month and which release of that month this is, with no leading zeros (`2027.1.1`). `versionCode` goes up by one each release.
3. Commit: `chore: bump version to YYYY.M.N`
4. Tag: `git tag vYYYY.M.N && git push origin vYYYY.M.N`
5. GitHub Actions builds the tag and uploads it to Play internal testing and a GitHub release, once the run is approved

## Known Limitations

- **No iOS version**
- **No cloud sync or multi-device support**
- **No bank account integration**
- **No bill splitting**
- **No multi-currency support**
- **INR only**

## Development Notes

- MainActivity uses `FragmentActivity` (required for BiometricPrompt)
- App initialization flow: `SplashScreen` → initialization checks → `MainActivity` with optional lock screen overlay
- DataStore holds the preferences
