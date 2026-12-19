# Paper Ledger

A personal, local-only money ledger for Android, tuned for the Pixel 10a. Kotlin, Jetpack Compose, Room and DataStore. No accounts, no cloud, no internet permission.

This is v3, **Linen & Ink**: a warm linen page, white paper cards, ink for structure and clay as the single signal colour, set in IBM Plex Sans with Plex Mono for dates and figures in charts. The design docs and boards live in `design/`.

## What it does

- **Home**: the month's spend, a quick action rail (Add payment, Add income, Autopay), a day-by-day chart that opens The Month, one-tap **Again** repeats, upcoming autopay plans with Mark paid, and today's payments.
- **Activity**: every payment by day, with search across all months, Expense/Income filter, month picker and drill-down from charts.
- **Add / edit payment**: amount-first keypad (hold backspace to clear), note, label chips, merchant with suggestions and learned labels, date and time.
- **Autopay**: monthly, quarterly, yearly, custom and one-time plans for expenses and income; mark paid, skip, pause and resume; reminders the day before and on the due day.
- **The Month**: pace and projection, daily columns or a spend calendar with tap-to-inspect, where it went (donut and legend), budgets, committed vs everyday split, top merchants.
- **The Year**: month-by-month columns, money in and out with a savings target, share ribbon, the year in numbers, top merchants.
- **Receipt**: one payment as a ticket, relabel just this once or always, note, repeat, duplicate, delete with undo.
- **Settings**: budgets, savings target, categories, merchant rules, reminders, haptics, payment confirmations, app lock (device screen lock), CSV/JSON export, automatic backup to a folder you pick, CSV import, restore from backup, recently deleted, sample ledger, start over.
- **System surfaces**: a 2×2 home-screen widget, a Quick Settings tile and launcher shortcuts, all opening straight into Add payment, Autopay or The Month.

## Project layout

```
app/                          the application: activity, wiring, screens, sheets, widget, reminders
  di/AppContainer.kt          manual dependency wiring, created once in PaperLedgerApp
  app/                        LedgerStore (app-wide state), LedgerActions (every mutation, undo snackbars),
                              LedgerSync (widget, backups, reminders), TodayClock, BackupWriter
  ui/                         LedgerApp (NavHost, bottom bar, sheet and snackbar hosts), navigation contract
  ui/<feature>/               Screen + ViewModel + UiState per feature: home, activity, autopay, month,
                              year, receipt, settings, lock
  ui/sheets/                  every bottom sheet, each with its own ViewModel
  core/reminders/             notifications, alarm scheduling, receivers
  widget/                     home-screen widget and Quick Settings tile
core/domain/                  pure Kotlin: models, Money, Dates, MonthMath, YearMath, ChartMath, WidgetMath, SampleData
core/data/                    Room database (schema v4 with migrations), repositories, Exporter, CsvImport, AutoBackup
core/designsystem/            tokens and type (core.design), haptics, the component kit, charts and icons
                              (core.designsystem.components / charts / icons)
```

Screens are stateless `Content` composables over an immutable `UiState`. Each ViewModel combines the store's snapshot, settings and today's date, then builds its state in a pure function on `Dispatchers.Default`, so the reports, grouping, search and string building never run in composition.

## Build

Requirements: JDK 17+ (built with Temurin 21), Android SDK platform 37.2 and build-tools 37.0.0.

```bash
./gradlew :app:assembleDebug
./gradlew :core:domain:test :core:data:testDebugUnitTest
./gradlew :app:assembleRelease          # R8-minified, resource-shrunk, about 2.5 MB
adb install -r app/build/outputs/apk/release/app-release.apk
```

The release build is signed with the local debug keystore so it installs as an upgrade over earlier builds on the phone. Use a real keystore before giving the app to anyone else.

## Data and upgrades

- App id `com.paperledger`, Room schema v4 with real migrations, DataStore preferences and the JSON backup format are unchanged from v1/v2, so v3 installs over an existing ledger and keeps everything.
- `GoldenBackupTest` pins the backup format: a fixed ledger must export byte-for-byte to `core/data/src/test/resources/backup-golden.json` and restore to exactly the same ledger and plan.
- Permissions: notifications and exact alarms (requested only when a reminder is switched on) and boot completed (to reschedule reminders). Backups use a folder picked through the system picker, so no storage permission. No internet permission.

## Tests

- `core/data` `DomainTest`: money parsing and formatting, month and year reports, autopay schedules and cadences, category share rounding, sample data, backup round-trip and rejection of damaged files, CSV import, widget figures.
- `core/data` `GoldenBackupTest`: byte-identical export and exact restore.
- `core/domain` `ChartMathTest`: bar scaling, calendar levels and grid, donut tail merging, pace, merchant shares, kept percentages, per-day and per-category counts.

## Credits

Typefaces: IBM Plex Sans and IBM Plex Mono (SIL Open Font License, text in `app/src/main/assets/licenses/OFL-IBMPlex.txt`).
