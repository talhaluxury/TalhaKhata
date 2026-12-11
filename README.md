# Talha Khata

A free, offline accounting app for a small business in Pakistan. All amounts are in PKR.
Kotlin, Jetpack Compose, Room, MVVM, Navigation Compose. No accounts, no API keys, no internet permission.

## Features (Phase 3, version 0.3.0)
- Sales, market bills and expenses: add, edit, delete, details, search and date filters
- Paid / part paid / udhaar; editing keeps the cash book in step
- Bill photos, and scanning of printed English bills (always check the values)
- Duplicate protection: the same supplier, invoice number and date is refused; similar entries ask first
- All-transactions history; cash book for owner money and opening balance
- Dashboard: sales, purchases, expenses, cash received, cash paid, net cash movement
- Daily, weekly, monthly and custom reports; CSV export
- Backup and restore including bill photos (ZIP, not password protected)
- Light / dark theme, categories, business settings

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
unzip -o /sdcard/Download/TalhaKhata-phase3.zip
cd TalhaKhata
rm -rf app/src/main/java/com/talhaluxury/talhakhata/ui/more
git add -A
git commit -m "Phase 3: editing, history, reports, CSV, bill photos"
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
- Back up regularly from **Settings > Back up data** and keep a copy off the phone.

## Architecture
```
app/src/main/java/com/talhaluxury/talhakhata/
  core/               money and date formatting
  domain/model/       plain Kotlin models and enums
  domain/validation/  business rules
  data/local/         Room database, entities, DAOs, seed categories
  data/repository/    reads and writes for ViewModels
  data/backup, scan, images, export, prefs   backup, bill OCR, photos, CSV file, theme
  domain/report, rules, scan  totals, CSV, duplicate and payment rules, bill parsing (tested)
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

## Database versions
1: first release. 2: `market_bills.imagePath` and the Delivery category (`MIGRATION_1_2`).

## Not built yet
PDF export, transfers between accounts, customer and supplier ledgers, stock and profit,
app lock, Urdu strings.
