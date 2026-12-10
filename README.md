# Talha Khata

A free, offline accounting app for a small business in Pakistan. All amounts are in PKR.
Kotlin, Jetpack Compose, Room, MVVM, Navigation Compose. No accounts, no API keys, no internet permission.

## Phase 1 features
- Daily sales, market bills and business expenses, each in its own table
- Paid, part paid or udhaar, with later payments
- Cash book (Cash, Bank, JazzCash/Easypaisa), opening balance, owner money
- Dashboard with today's totals, balances and outstanding amounts
- Categories and business settings

Entries can be added and deleted. Editing comes in a later phase.

## Get the APK (GitHub Actions)
1. Push this project to the `main` branch of your GitHub repository.
2. Open the repository on GitHub, then **Actions > Build debug APK** and wait for the green tick.
3. Open that run and download **TalhaKhata-debug-apk** under *Artifacts* (you must be signed in).
4. Unzip it, open `app-debug.apk` on the phone and allow "Install unknown apps" if asked.

Needs Android 8.0 or newer.

## Upload from an Android phone (Termux)
Download the project ZIP to the phone's Download folder, create the repository on GitHub, then:

```sh
pkg install -y git unzip
termux-setup-storage
git config --global user.name "talhaluxury"
git config --global user.email "YOUR_GITHUB_EMAIL"
cd ~
git clone https://github.com/talhaluxury/TalhaKhata.git
unzip -o /sdcard/Download/TalhaKhata-phase1.zip
cd TalhaKhata
git add -A
git commit -m "Phase 1: project foundation"
git branch -M main
git push -u origin main
```

If Git asks for a password, paste a GitHub personal access token (classic) with the `repo`
and `workflow` scopes. Without `workflow`, GitHub rejects the Actions file.
If your repository has another name, change the URL and copy the files into that folder.

## Android Studio
Open the folder, let Gradle sync, and press Run. Command line (JDK 17, Android SDK 35):

```sh
./gradlew testDebugUnitTest assembleDebug
```

## Signing and your data
- `app/debug.keystore` is committed on purpose, so a new CI build installs over the old one.
  **Uninstalling the app erases its data**, so update by installing over it.
- Keep the repository **private**: anyone with this key could sign an APK that installs as an update.
  Create a separate release key (never committed) before giving the app to others.
- There is no in-app backup yet. Do not rely on it as your only books until backup is built.
  Android's own backup may copy app data if the phone has it switched on.

## Architecture
```
app/src/main/java/com/talhaluxury/talhakhata/
  core/               money and date formatting
  domain/model/       plain Kotlin models and enums
  domain/validation/  business rules
  data/local/         Room database, entities, DAOs, seed categories
  data/repository/    the only layer the ViewModels talk to
  di/AppContainer.kt  builds repositories
  ui/theme/           colours and spacing
  ui/navigation/      routes, bottom bar, NavHost
  ui/components/      reusable composables
  ui/<feature>/       Screen + ViewModel
```
Flow: `Screen -> ViewModel -> Repository -> DAO -> Room`, with data returning as `Flow`.

## Rules for the next developer
1. Money is `Long` paisa. Never use `Float` or `Double`.
2. Sales, market bills and expenses stay in separate tables.
3. A transaction is not a cash movement. Money in or out is only in `cash_movements`.
4. Never show "sales minus purchases" as profit. Profit needs stock and cost-of-goods data.
5. Any entity change needs a higher database version **and** a `Migration`. Never use destructive migration.
   Each CI build uploads `room-schemas`; commit them to `app/schemas/` so migrations can be tested.
6. Categories are archived, not deleted.

## Not built yet
Editing entries, search and date filters, reports, backup/restore and export, transfers between
accounts, customer and supplier ledgers, stock and profit, app lock, Urdu strings
(UI text is currently written inside the composables).
