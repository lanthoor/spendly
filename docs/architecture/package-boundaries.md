# Package Boundaries

This document defines the package boundaries that CI enforces.

## Scope

- Package root: `dev.lanthoor.spendly`
- Source scope for checks: `app/src/main/java`
- Enforcement entrypoint: `./gradlew checkArchitectureBoundaries`

## Package map

The code is organised by package inside `:app`.

- `core/*`: shared value types, formatting and the clock
- `feature/*/api`: what one feature offers to the app shell or to another feature
- `ui/screens/*`: feature implementation
- `ui/navigation`: app-level wiring

Contribution guidance:

- Add new reusable feature entrypoints under `feature/<feature>/api`.
- Keep cross-feature consumption through API packages, not internal implementation packages.
- Put new shared types in `core/model` and shared UI helpers in `core/ui`.

## Rules

### Rule 1: Domain must not import UI

- **Forbidden:** `domain -> ui` imports.
- **Why:** Domain contracts and logic must stay independent of presentation concerns.

Example:

- Forbidden: `dev.lanthoor.spendly.domain.*` importing `dev.lanthoor.spendly.ui.*`
- Allowed: `dev.lanthoor.spendly.ui.*` importing `dev.lanthoor.spendly.domain.*`

### Rule 1b: Domain must not import Android or outer layers

- **Forbidden:** `android.*`, `androidx.*`, `data`, `di`, `receivers`, `utils` and `workers` imports in `domain`.
- **Why:** Domain logic stays plain Kotlin that runs and tests without a phone.

### Rule 2: Feature internals must not be imported cross-feature

- **Forbidden:** imports from `ui.screens.<featureB>.*` inside `ui.screens.<featureA>.*` when `featureA != featureB`.
- **Allowed exception:** imports from `ui.screens.<featureB>.api.*` or `feature.<featureB>.api.*` are allowed as explicit public contracts.
- **Why:** Feature boundaries should be explicit and prevent hidden coupling.

Example:

- Forbidden: `ui.screens.transactions.*` importing `ui.screens.dashboard.RecentTransaction`
- Allowed: `ui.screens.dashboard.*` importing from `feature.transactions.api`
- Allowed: `ui.navigation.*` importing feature screens for app-level routing

### Rule 3: No new data/enum type declarations under `utils`

- **Forbidden:** introducing new `data class` or `enum class` declarations under `utils` without explicit ownership migration.
- **Why:** `utils` should not continue to accumulate ownership-heavy domain/business types.

Example:

- Forbidden: adding `enum class` in `dev.lanthoor.spendly.utils.*` for business state
- Allowed: pure helper functions in `dev.lanthoor.spendly.utils.*`

### Rule 4: Do not import migrated ownership types from `utils`

- **Forbidden:** importing migrated ownership types/extensions from `utils` paths.
- **Why:** ownership has moved to explicit `core/model` and `core/ui` packages.

The migrated types are in `core/model` (`finance`, `preferences`) and `core/ui` (`format`).

Example:

- Forbidden: `import dev.lanthoor.spendly.utils.YearType`
- Allowed: `import dev.lanthoor.spendly.core.model.preferences.YearType`

## Baseline Policy

Current legacy violations are tracked in `config/architecture/boundary-baseline.txt`.

- Regenerate baseline: `./gradlew generateArchitectureBoundaryBaseline`
- Verify no new violations: `./gradlew checkArchitectureBoundaries`

CI fails only on **new** violations compared to baseline.

## CI Integration

- Workflow: `.github/workflows/android.yml`
- Required check name: `Test & Lint` (step `Check architecture boundaries`)

## Ownership Notes

- Boundary rules are introduced in warning-to-enforcement style through baseline control.
- Remove a baseline entry when the code behind it is fixed.
