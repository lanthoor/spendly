# Copilot Instructions - Spendly

## Project
**Android expense tracker** (Kotlin + Jetpack Compose). The user's data stays on the phone.
- Package: `dev.lanthoor.spendly`
- Version and SDK levels: see `app/build.gradle.kts`
- Fuller notes: see `CLAUDE.md`

## Tech Stack
- **UI:** Compose + Material 3 Adaptive Navigation
- **DB:** Room
- **DI:** Hilt
- **Async:** WorkManager + Hilt Work
- **Charts:** Custom Canvas
- **Icons:** Phosphor Icons

## Architecture
**MVVM + Clean Architecture**
- `data/`: Room entities, DAOs, repos (implementations)
- `domain/`: Models, repo interfaces
- `ui/`: ViewModels, Compose screens/components
- `di/`: Hilt modules
- `utils/`: Helpers (Currency, File, Image, SMS parsing)

## Key Constraints
- **No cloud or bank integration.** The only call the app makes to its own server is the Play Integrity check in release builds
- **Currency:** INR only, stored as Long (paise) for precision
- **Amounts:** Always Long (paise), never floating-point
- **All I/O:** Use `Dispatchers.IO`

## Database
- Version: `SpendlyDatabase.VERSION`
- NO destructive migrations - always preserve data
- Proper indexes on foreign keys

## Development
- **Build:** `./gradlew build test lint connectedAndroidTest`
- never commit changes
- always touch minimal files, no need to update README, CHANGELOG, etc. on each interaction. explicit instructions will be given if needed.

## Commit and PR Title Conventions
- Use Conventional Commit format for commit messages.
- Use Conventional Commit format for pull request titles as well.
- For architecture migration phases, prefer: `chore(architecture): phase <n> <scope>`.

## Code Patterns
- Flow-based reactive queries
- State hoisted to ViewModels
- Full screens to add and edit transactions
- Theme-aware colors with `adjustForTheme()`
- Generic reusable components

## Never Implement
❌ Bank integration, cloud sync, bill splitting, multi-currency, iOS version
