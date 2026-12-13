# 0.6.4

- **Backup folder is now kept up to date.** When you leave the app (Home button, another app) and any
  record changed since the last backup, a fresh backup replaces today's file in the folder you chose.
  Android may stop an app a few seconds after it goes to the background, so this is very likely, but not
  guaranteed, to finish. Keep using Share backup for an off-phone copy.
- **Amounts in English words** under every amount box and under the suppliers banner, in the Pakistani
  way: "One Lakh Eighty-Five Thousand Three Hundred".

# 0.6.3 - safer backups

- **Settings > Backup and restore** now has: **Share backup** (WhatsApp, Drive, email), and
  **Automatic daily backup**: choose a folder once and a backup is saved there each day the app is
  opened (the newest 14 are kept). The folder is on the phone's storage, so it survives uninstalling
  the app, unless the folder or the phone is wiped. Keep a shared copy outside the phone as well.
- A red reminder on both dashboards when no backup was saved for 7 days (or ever, after the first day).
- No database change.

# 0.6.2 - new look (step 1)

- Green gradient header on every screen, rounder cards, light status-bar icons.
- Khata dashboard: green "Total outstanding (suppliers)" banner, coloured cards with icons, and a
  "Quick actions" grid of icon tiles. No data, database or logic was changed.
- Still to restyle: supplier ledger table, bill and sale forms, reports, the Home tab.

# 0.6.1 - profit typed by the owner

- The app no longer works out profit by itself on the Khata dashboard. In **Add sale**, every item has a
  **Your profit per suit** box. The dashboard card **Your profit** = (suits sold x the profit you typed)
  minus expenses for the chosen period.
- Database version 5: one new column, `khata_sale_items.profitPaisa` (default 0), added by `MIGRATION_4_5`.
  Existing sales keep working and show 0 profit until you edit them and type a profit.
- Fixed a test that did not compile (`KhataExportTest`), which made the unit-test step fail.
- Not changed: the exported reports (PDF / Excel / CSV) still contain the old automatic profit statement.

# Talha Khata

**Version 0.6.0 adds the Khata tab:** suppliers, purchase bills with item rows, supplier payments, daily sales,
customer credit, stock with weighted average cost, a cash book, reports and PDF / Excel / CSV downloads.
Read [docs/KHATA_GUIDE.md](docs/KHATA_GUIDE.md) first. It also lists what is not done and what was not tested.


A free, offline accounting app for a small business in Pakistan. All amounts are in PKR.
Kotlin, Jetpack Compose, Room, MVVM, Navigation Compose. No accounts, no API keys, no paid services,
no internet permission.

**Version 0.5.0 (final hardening release).** Nothing was rebuilt: this release audits the four earlier
phases, fixes crash risks, and adds data-safety features. The database version is still 3, so updating
over an installed 0.4.0 keeps all existing data.

## Features
- Sales, market bills and expenses: add, edit, delete, details, search and date filters
- Paid / part paid / udhaar; editing keeps the cash book in step
- Bill photos, opened from the bill's details screen
- Smart bill scanner: in-app CameraX camera or gallery, on-device ML Kit text recognition (offline),
  an editable review screen, and saving only after you tick "I checked the values"
- Duplicate protection: the same supplier, invoice number and date is refused; the same scanned photo
  is refused; similar entries ask first
- All-transactions history; cash book for owner money and opening balance
- Dashboard, daily / weekly / monthly / custom reports
- CSV export: the report on screen, **or every record in one file** (Reports > Export all transactions)
- Backup and restore of all records and bill photos (one ZIP file)
- Light / dark theme, categories, business settings

## What changed in 0.5.0
- **Crash protection.** Saving, deleting and paying no longer crash the app or leave the Save button
  stuck if something unexpected happens; the person sees a message and nothing is changed.
- **Safer restore.** The backup file is now checked completely before anything is touched: allowed
  values, amount and date ranges, categories, and that every payment belongs to the right record. A
  damaged or hand-edited file is refused with a reason instead of leaving the app with records it
  cannot read. Oversized files are refused.
- **Undo last restore.** Before a restore replaces your data, the current data is saved inside the app
  (the last three are kept). Settings > Undo last restore puts it back.
  This safety copy lives in the app's private storage, so it is erased if the app is uninstalled.
  A backup file saved outside the phone is still the safest copy.
- **Export all transactions** to one CSV (sales, market bills, expenses, owner money; payments are not
  listed twice).
- **GitHub Actions** is now `.github/workflows/android.yml` (JDK 17, Android SDK, unit tests, debug
  APK, artifact upload). The old `build-apk.yml` was replaced by it.
- New unit tests for the backup validator and the all-transactions CSV.

## Get the APK (GitHub Actions)
1. Push this project to the `main` branch of your GitHub repository.
2. Open the repository on GitHub, then **Actions > Android CI** and wait for the run to finish.
3. Open that run and download **TalhaKhata-debug-apk** under *Artifacts* (you must be signed in).
4. Unzip it, open `app-debug.apk` on the phone and allow "Install unknown apps" if asked.
5. **Install over the old version. Do not uninstall first**, because uninstalling erases the app's data.

Needs Android 8.0 or newer.

If the run is red, open it and read the failing step. A red "Run the unit tests" step still produces an
APK (the build step runs anyway), but the run is marked failed on purpose: open the
**unit-test-report** artifact to see which test failed.

## Upload from an Android phone (Termux)
Download the project ZIP to the phone's Download folder, then:

```sh
pkg install -y git unzip
termux-setup-storage
git config --global user.name "talhaluxury"
git config --global user.email "YOUR_GITHUB_EMAIL"
cd ~
git clone https://github.com/talhaluxury/TalhaKhata.git
cd TalhaKhata
unzip -o /sdcard/Download/YOUR-ZIP-NAME.zip
# If the zip creates a TalhaKhata folder inside, copy its contents up one level first.
rm -f .github/workflows/build-apk.yml
git add -A
git commit -m "Phase 5: hardening, safer restore, CSV export, CI workflow"
git branch -M main
git push -u origin main
```

If Git asks for a password, paste a GitHub personal access token (classic) with the `repo` and
`workflow` scopes. Without `workflow`, GitHub rejects the Actions file.

## Android Studio
Open the folder, let Gradle sync, and press Run. Command line (JDK 17, Android SDK 35):

```sh
./gradlew testDebugUnitTest assembleDebug
```

## Manual test checklist (run this on a phone before relying on a new APK)
The unit tests cover the rules (totals, duplicates, validation, CSV, backup checks, bill parsing).
The screens, camera and database are **not** covered by automatic tests, so check these by hand:

Accounting
1. Add a sale (paid in full), a market bill (udhaar) and an expense. Each appears in its own list.
2. Open the bill > Add payment (part). Outstanding goes down; Dashboard "Bills to pay" matches.
3. Edit the sale amount; its payment follows. Edit a bill that has two payments: payments are kept.
4. Delete an entry: it disappears from lists, History and the cash book.
5. Dashboard "today" totals and Reports > Monthly agree with what you entered; change the date filter
   (Today / This week / This month / Custom) on a list and confirm the totals change.
6. Add the same bill number from the same supplier on the same date: it is refused.
7. Close the app from the recent-apps screen and open it again: everything is still there.

Scanner
8. Bills > Scan bill. Allow the camera. Photograph a printed bill. Check the review screen, fix the
   total by hand, tick the confirmation, save. Open the bill: the photo opens.
9. Scan again from the gallery: pick the same photo. It must be refused as a duplicate.
10. Deny the camera permission: the screen explains it, and Gallery still works.

Data safety
11. Settings > Back up data. Add one more entry. Settings > Restore backup and choose the file: the
    extra entry is gone. Settings > Undo last restore: the extra entry is back.
12. Reports > Export all transactions as CSV, open it in a spreadsheet app.

## Bill scanner
Bills > **Scan bill** opens the camera (or pick a photo from the gallery). The photo is read on the
phone and shown on a review screen. **Nothing is saved until you check the values, tick the confirmation
and press Confirm and save bill.**

- Reads: shop name, invoice number, date, total, subtotal, discount, tax and item lines where it can.
- The total is only filled in when it sits next to a clear label (GRAND TOTAL, NET PAYABLE, TOTAL
  AMOUNT, plain TOTAL). The biggest number on the bill is never assumed to be the total. If the total is
  uncertain it is left empty, with a few tappable suggestions, and you type it in.
- Duplicates: the same shop + invoice number + date is refused; the same photo is refused; the same shop
  + amount + date asks first.
- The photo is stored in the app's private storage. Items, subtotal and tax are saved in the bill's
  notes (so they are searchable) and the bill shows "Scanned bill".
- Offline: the ML Kit model is bundled in the APK, so no download is needed.
- Languages: the on-device Latin model reads English and Roman-Urdu print. **ML Kit has no Urdu-script
  model**, so Urdu-script bills are mostly not recognised; type those in at the review screen.
- Camera permission is requested only when the scanner opens; gallery and manual entry work without it.

## Signing and your data
- `app/debug.keystore` is committed on purpose, so a new CI build installs over the old one.
  **Uninstalling the app erases its data**, so update by installing over it.
- Keep the repository **private**: anyone with this key could sign an APK that installs as an update.
  Create a separate release key (never committed) before giving the app to others.
- Back up regularly from **Settings > Back up data** and keep a copy off the phone.
- The app has no internet permission. Android's own device backup (Google account) may still copy app
  data if you have it switched on in the phone's settings; this is a phone setting, not something the
  app does.

## Known limitations
- **This release was reviewed by reading the code and was not compiled or run by the person who wrote
  it** (no Android SDK or network was available). The GitHub Actions run is the first real build. If it
  fails, send the failing step's log.
- No automatic tests for screens, the camera, OCR or the database. Use the checklist above.
- Database migrations 1 to 2 and 2 to 3 exist and keep all rows, but they are not covered by an
  automatic migration test, because the schema files are not committed yet (see below).
- Backups and CSV files are not password protected.
- The "Undo last restore" copy is erased if the app is uninstalled, and only the last three are kept.
- OCR is only as good as the photo; Urdu-script bills are not read. Always check scanned values.
- Not built: PDF export, transfers between accounts, customer and supplier ledgers, stock and profit,
  app lock, Urdu screens. Profit is deliberately not shown: it needs stock and cost-of-goods data.
- The APK is a debug build (larger and slower than a release build).

## Architecture
```
app/src/main/java/com/talhaluxury/talhakhata/
  core/               money and date formatting
  domain/model/       plain Kotlin models and enums
  domain/validation/  business rules
  data/local/         Room database, entities, DAOs, migrations, seed categories
  data/repository/    reads and writes for ViewModels
  data/backup         backup, restore, restore validation (BackupValidator)
  data/scan, images, export, prefs   bill OCR, photos, CSV file, theme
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
5. Any entity change needs a higher database version **and** a `Migration`. Never use destructive
   migration. After the first green CI run, download the **room-schemas** artifact and commit its files
   to `app/schemas/`; then migrations can be tested against every earlier version.
6. Categories are archived, not deleted.
7. If you add a column or table, add it to `BackupManager.TABLES` / `BackupValidator`, and raise the
   backup `FORMAT_VERSION`.
8. Every `viewModelScope.launch` that writes to the database must catch `Exception` (and rethrow
   `CancellationException`), so a failure becomes a message and not a crash.

## Database versions
1: first release. 2: `market_bills.imagePath` and the Delivery category (`MIGRATION_1_2`).
3: `market_bills.scanFingerprint`, the hash of a scanned photo (`MIGRATION_2_3`).
Backups have format version 4 (version 3 backups can still be restored). Version 0.6.0 raised the database to version 4; the 3 -> 4 migration only adds tables.
