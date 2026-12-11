# Talha Khata

**Phase 5: final QA and APK automation.** This ZIP continues the existing project; keep using the same GitHub repository.

A free, offline accounting app for a small business in Pakistan. All amounts are in PKR.
Kotlin, Jetpack Compose, Room, MVVM, Navigation Compose. No accounts, no API keys, no internet permission.

## Features (Phase 4 complete; Phase 5 QA workflow)
- Sales, market bills and expenses: add, edit, delete, details, search and date filters
- Paid / part paid / udhaar; editing keeps the cash book in step
- Bill photos
- **Smart bill scanner (Phase 4):** in-app CameraX camera or gallery, on-device ML Kit text recognition
  (offline, no cloud, no API key), an editable review screen, and saving only after you tick
  "I checked the values". See "Bill scanner" below.
- Duplicate protection: the same supplier, invoice number and date is refused; similar entries ask first
- All-transactions history; cash book for owner money and opening balance
- Dashboard: sales, purchases, expenses, cash received, cash paid, net cash movement
- Daily, weekly, monthly and custom reports; CSV export
- Backup and restore including bill photos (ZIP, not password protected)
- Light / dark theme, categories, business settings

## Get the APK (GitHub Actions)
1. Upload/commit these project files into your **existing** GitHub repository (do not create a second repository).
2. Push to any branch, or open a pull request. GitHub Actions starts automatically. You can also run it from **Actions > Talha Khata - QA and Debug APK > Run workflow**.
3. Wait for the workflow to finish. A green tick means the unit tests and debug APK build passed on GitHub's runner.
4. Open that run and download **TalhaKhata-debug-apk** under *Artifacts* (you must be signed in).
5. Unzip it, open `app-debug.apk` on the phone and allow "Install unknown apps" if asked. Test it on your phone before using it for real business records.

Needs Android 8.0 or newer.

## Upload from an Android phone (Termux)
Download the project ZIP to the phone's Download folder, create the repository on GitHub, then:

```sh
pkg install -y git unzip
termux-setup-storage
git config --global user.name "talhaluxury"
git config --global user.email "YOUR_GITHUB_EMAIL"
cd ~
git clone https://github.com/YOUR-GITHUB-USERNAME/YOUR-EXISTING-REPOSITORY.git
unzip -o /sdcard/Download/TalhaKhata-phase4.zip
cd TalhaKhata
git add -A
git commit -m "Phase 4: CameraX smart bill scanner with offline OCR"
git branch -M main
git push -u origin main
```

If Git asks for a password, paste a GitHub personal access token (classic) with the `repo`
and `workflow` scopes. Without `workflow`, GitHub rejects the Actions file.
Replace the URL placeholders with your actual GitHub username and the name of your existing repository. Do not delete any existing source folders.

## Android Studio
Open the folder, let Gradle sync, and press Run. Command line (JDK 17, Android SDK 35):

```sh
./gradlew testDebugUnitTest assembleDebug
```

## Bill scanner
Bills > **Scan bill** opens the camera (or pick a photo from the gallery). The photo is read on the phone and
shown on a review screen. **Nothing is saved until you check the values, tick the confirmation and press
Confirm and save bill.**

- Reads: shop name, invoice number, date, total, subtotal, discount, tax and item lines where it can.
- The total is only filled in when it sits next to a clear label (GRAND TOTAL, NET PAYABLE, TOTAL AMOUNT, plain
  TOTAL). The biggest number on the bill is never assumed to be the total. If the total is uncertain it is left
  empty, with a few tappable suggestions, and you type it in. A detected total is highlighted, with a note when it
  agrees with subtotal - discount + tax.
- Duplicates: the same shop + invoice number + date is refused; the same photo is refused; the same shop + amount
  + date asks first. Names are compared ignoring case and punctuation, invoice numbers ignoring leading zeros.
- The photo is stored in the app's private storage and opens from the bill's details screen.
  Items, subtotal and tax are saved in the bill's notes (so they are searchable) and the bill shows "Scanned bill".
- Offline: the ML Kit model is bundled in the APK, so no download is needed.
- Languages: the on-device Latin model reads English and Roman-Urdu print. **ML Kit has no Urdu-script model**,
  so Urdu-script bills are mostly not recognised; the parser understands Urdu labels and digits if text appears,
  but expect to type those bills in at the review screen.
- Camera permission is requested only when the scanner opens; gallery and manual entry work without it.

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

## Phase 5 quality checks
- GitHub Actions validates the Gradle wrapper, uses JDK 17 and Android SDK, runs `testDebugUnitTest`, and builds `assembleDebug`.
- Test reports, the debug APK, and Room schema output are uploaded as separate workflow artifacts.
- The workflow runs on pushes to branches, pull requests, and manual dispatch.
- The source ZIP was statically reviewed, but a local Gradle build could not be completed in the offline review environment because the Gradle 8.14.3 distribution was not cached and `services.gradle.org` was unreachable. The GitHub Actions run is therefore the required authoritative build check.

## Database versions
1: first release. 2: `market_bills.imagePath` and the Delivery category (`MIGRATION_1_2`).
3: `market_bills.scanFingerprint`, the hash of a scanned photo (`MIGRATION_2_3`). Backups now have format version 3.

## Not built yet
PDF export, transfers between accounts, customer and supplier ledgers, stock and profit,
app lock, Urdu strings, Urdu-script OCR (not offered by ML Kit).
