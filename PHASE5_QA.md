# Talha Khata — Phase 5 QA handoff

## What was reviewed

- Existing Android project structure and Gradle configuration.
- Android manifest and app permissions.
- Room database version and registered migrations.
- Existing unit-test source files.
- Existing GitHub Actions workflow and APK output path.
- README installation, backup, and repository instructions.

## Phase 5 changes

- Replaced the workflow with a single QA/build pipeline that runs on pushes to branches, pull requests, and manual dispatch.
- Added Gradle wrapper validation, JDK 17 setup, Android SDK setup, and Gradle caching.
- Runs `:app:testDebugUnitTest` before `:app:assembleDebug`.
- Uploads the debug APK, unit-test reports, and Room schema output as separate artifacts.
- Added concurrency cancellation to avoid wasting Actions minutes on superseded runs.
- Updated README so the project is continued in the same repository and removed an obsolete destructive `rm -rf` instruction.

## Existing test coverage found

The project already contains unit tests for money parsing/formatting, entry validation, accounting rules, reports, bill text parsing, and scanner support/duplicate checks. Phase 5 keeps those tests and makes them part of the automated GitHub workflow.

## Verification limitation

A local Gradle build was attempted with `./gradlew testDebugUnitTest assembleDebug --stacktrace`, but the environment could not reach `services.gradle.org` to download the configured Gradle 8.14.3 distribution. Therefore, this handoff does **not** claim that compilation or tests passed. The first GitHub Actions run must be green before treating the APK as build-verified.

## Important owner checks before real business use

1. Run the GitHub Actions workflow and inspect the test report if anything fails.
2. Download and install the APK on the actual Android phone; test adding/editing/deleting sales, market bills, expenses, scanning, backup, and restore.
3. Keep the GitHub repository private. The project intentionally includes a debug signing key so successive debug builds can update the app; do not distribute this debug-signed build as a public release.
4. Back up data regularly and keep a copy outside the phone. The current backup ZIP is not password-protected.
5. The repository currently has no committed Room schema snapshot directory. The workflow uploads generated schemas when available; download and commit the generated schema JSON files before future database migrations.
