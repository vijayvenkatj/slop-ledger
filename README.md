# Paper Ledger

A quiet, editorial personal money ledger for Android. Log a payment in two taps, see where the month went, and never be surprised by a recurring bill.

This is the **MVP prototype**, built to a locked **v2 "Editorial, clean"** visual direction:  warm cream paper, hairline rules instead of cards, Newsreader for display and amounts, Inter for UI, terracotta accents, and a floating text tab bar with an ink `+`.

> **Design proposal (not implemented yet):** a v3 redesign direction, **Linen & Ink** — IBM Plex typography, Paper cards, a new analytics system and a full UI component kit — is written up with visual boards in [`design/`](design/). The app described below still ships the v2 design until that proposal is approved and built.

| | |
|---|---|
| **Platform** | Android 8.0+ (minSdk 26), targetSdk 36, compiled with SDK 37.2 |
| **Stack** | Kotlin 2.5, Jetpack Compose (BOM 2026.12), Room 2.8 (KSP), DataStore, Navigation Compose |
| **Type** | Newsreader (display/voice; proportional `pnum` hero figures, tabular in columns) + Inter (chrome; caps +0.09–0.14em); muted tuned to `#6B6A61` for AA contrast |
| **Storage** | 100% local — Room is the source of truth; no `INTERNET` permission, `allowBackup=false` |
| **Money** | `Long` paise everywhere, never floats; amounts parsed and formatted by hand |
| **DI** | Manual (`AppContainer`), no Hilt |

## What is in the prototype

**Core loop**
- **Home** — the month's spend in one serif figure, an **Again** row (your most-used payments as one-tap repeats — amount, merchant and label pre-filled), a day-by-day pulse (today in terracotta, dashed average line, faint future ticks; its header link `The month ›` is the single way into The Month), the Upcoming **bills** (autopay plans only) where anything due within a week or overdue carries a quick `MARK PAID` pill — one tap opens Mark paid straight from Home — Today's payments, and a comparison line when the previous month has data.
- **Activity** — month switcher (`‹` / `›` arrows, plus **Jump to a month**: tap the month label to open a calm sheet listing the current month and every month with payments, each with its spent/received summary and a terracotta dot on the month you're viewing — picking one closes the sheet, scrolls to the top and clears any day filter), search across every month (merchant, note, category *and amount*), All / Expense / Income filters, removable drill-down chips (a category or a single day), day-grouped list.
- **Add / Edit payment** — amount-first custom keypad (no key boxes, serif figures that echo the amount) **or** the system number keyboard: tap the amount figure (or its caret) and type the value in place — the keypad gives way to the keyboard and returns on Done. Expense/Income segment, and a **note line right under the amount**: tap `+ Add a note`, type, Done — the sheet stays put. Label chips come next, then merchant and date as a quieter meta line. Merchant suggestions sit in one fixed-height horizontal strip and the remembered caption fades into a reserved slot, so nothing shifts while you type. Hold the backspace key to clear the whole amount. Unknown merchants get their category learned automatically. "Again" from Home opens the same sheet pre-filled as a new payment.
- **The Month** — step to the previous / next month right from the dateline arrows (next stops at the current month), spent figure with comparison, a quiet budget meter, "received" line when income came in, large pulse, category bars with percentages (and a per-label budget caption when one is set), and daily average / no-spend days / heaviest day (with its date beneath the amount). **Committed & everyday** splits autopay-linked bills from everything logged by hand, hidden when nothing was committed. Tap a bar to see that day's payments in Activity; tap a category row to open Activity filtered to that label; tap the budget line to adjust it. **Who you paid** ranks the month's top merchants with payment counts and share bars.
- **The Year** — *The whole year ›* at the foot of The Month opens a twelve-month sweep with its own previous / next year arrows: year total with a year-over-year line, a twelve-bar pulse, and — when income exists — a **Money in and out** panel (Received · Spent · Kept, a bar of the share kept with "Of every ₹100 that came in, ₹75 stayed."). Every elapsed month is a tap-through row with its payment count, amount and a bar scaled to the heaviest month. **The year in six numbers** adds busiest month and largest single payment to the monthly average, heaviest month, top label and top merchant; **Committed & everyday** splits autopay-linked spending from everything logged by hand (hidden when nothing was committed); **Where it went** shows label shares with sweeping bars, and **Who you paid** ranks the top merchants by spend. When a monthly budget is set, a quiet line under the hero tracks how many months stayed within it (`₹15,000 a month budget · within it every month`). With a **savings target** set (Settings → Plan), the *Money in and out* panel adds one more caption: `Kept ₹37,350 of your ₹48,000 target (78%).` — or, in terracotta when nothing was kept, `No savings counted toward your ₹48,000 target yet.` *The Year* math lives in a pure, unit-tested `YearMath`.
- **Receipt** — inline recategorise that is **just this once** (the merchant rule is left alone; the caption offers *Always* to teach it), note editing in a sheet, editable date & time via "Edit payment", **Again**, Duplicate, Delete with confirm + Undo. A quiet dashed fold rule (`2dp` on, `3dp` off) separates the hero from the key/value block, and a payment that came from an autopay shows `Netflix plan ›` under Source, opening that plan's sheet (plain source text if the plan has since been deleted).

**Budgets & income**
- **Budgets** — Settings → *Plan → Budgets*. Optional monthly ceiling overall and per expense label, edited in place in a sheet. They are deliberately quiet: a hairline that fills as you spend with "₹2,600 left of ₹15,000" (or "₹1,836 over the ₹3,000 budget" in terracotta) on The Month, under each category bar, on Home and in the widget. For the current month The Month's meter ends with a single caption: the month-end projection — *"At this pace, about ₹21,360 by 31 December."* — with the delta against the budget when one is set (*"— ₹6,360 over budget"* in terracotta only when heading over; *"— ₹1,200 under budget"* otherwise). Tap the overall line (on The Month or Home) to edit it, tap a label's budget caption (`… ›`) to edit that label's ceiling, and The Year adds a quiet budget line (`₹15,000 a month budget · within it in 11 of 12 months`). Never an alarm; remove any ceiling in one tap. Income never counts against a budget.
- **Recurring income** — the autopay sheet has an **Expense / Income** segment: salary and other money coming in are recurring plans with income labels (Salary, Refund, Other). They live in their own **Income** section on Autopay and never flatter the monthly outgoings total. *Mark received* logs an income entry, advances the plan and offers Undo. Home and The Month show a calm "₹50,000 received this month" line when income exists.

**Recurring**
- **Autopay** — active expense plans sorted by next due date, the next renewal pill, a `MARK PAID` pill when due within a week (or overdue), a quiet Manage mode for **skip / pause / delete**, and a separate Paused section excluded from the total and reminder schedule. Income plans sit in their own section with `MARK RECEIVED`.
- **Mark paid** — pre-filled amount (with a one-off *change amount* for price changes that leaves the plan untouched), category and today's pay date (changeable to a past date), optional note; confirming logs the expense, advances the renewal by the plan's repeat interval on its billing day and offers Undo. A plan that is several cycles overdue comes current in one go — the next due date is rolled forward past today (so it never stays stuck "due", and handling it on its due date never shows "due today" twice). *Skip* follows the same rule and the snackbar names the real new date. A plan can be marked paid **early** from its edit sheet (*Mark paid…* / *Mark received…*), even when the row's quick pill isn't showing yet.
- **Add / Edit autopay** — name, amount, category, **Repeats** chips (`Once`, `Monthly`, `Quarterly`, `Yearly`, `Custom` with an every-N-months stepper from 2 to 36), renewal day stepper (1–31, rolls over to shorter months) and a tappable **Next due** date that opens a calendar for any custom date from today onward. **Once** is a true one-time plan: it hides the renewal-day stepper, takes its date from Next due, reminds with "the day before this date" — and once paid (or skipped) it moves to a quiet **Done** section: `Passport` · `once · completed 18 Dec 2026` · muted amount, no due pill and no actions until *Edit* reveals `DELETE`. Completing says `Passport completed`, skipping says `Passport skipped · marked done`, and Undo puts it back. One-time plans never count toward the monthly hero figure or income totals. Per-plan reminder toggle, pause/resume/delete. A saved plan's sheet doubles as its track record — `Paid 6× · ₹3,180 · last 18 Nov` (or `Paid never yet`, `Received …` for income) — right under the next due date. The Autopay hero shows the monthly equivalent (quarterly and yearly plans count as one month's share, captioned "a month on average"), and each row names its cadence ("due today · every 3 months", "every year · next 15 Mar 2027").
- **Reminders** — exact `AlarmManager` alarms: autopay day-before and due-day at 09:00 (one-time plans say "is due today / tomorrow"), a daily nudge at a user-chosen time, and an optional "payment logged" confirmation. Autopay notifications carry **Skip**, **Mark paid** and **Open Autopay** actions; the daily nudge has **Remind tomorrow** (a single 24-hour snooze alarm that doesn't disturb the recurring schedule) and tapping it opens Add payment. Reschedules after boot. Android 13+ asks for notification permission only when a reminder is switched on, with an inline explanation and a link to system settings if denied.

**Polish & motion**
- **Entrances & number motion** — content settles in once when a screen appears (hero figures fade + rise 6–8 dp in the draw phase); the month pulse bars grow from the baseline once (460 ms small / 620 ms large) and, when the month's data changes after a payment is saved or deleted, **morph from their current heights to the new figures over 320 ms** instead of replaying the entrance; The Month's category fills sweep out with a small stagger; the Home and Autopay heroes **count to a new total over 400 ms** (never on first composition, tab return or restored state — and screen readers always hear the final amount).
- **Editorial craft** — a front-page double rule (ink over hairline) under the Home masthead; every empty state opens with a small printer's lozenge (two ink hairlines flanking a terracotta diamond); section-header metas (counts, sums) are set in Newsreader italic against the sans caps kicker; chip and filter weights never change on selection, so a pick never nudges its neighbours; the Settings dateline reads *Local only*.
- **Launcher icon & splash** — the adaptive icon (ink ground, cream serif P) also ships a `<monochrome>` layer so Pixel themed icons tint it, and Android 12+ opens on a cream paper starting window with the ink serif P instead of a white flash.
- **Components** — one shared **SegmentedControl** (Expense / Income, label type) with an ink thumb that glides 200 ms with no overshoot and labels that crossfade over 140 ms; **chips** press 4 % under the finger and crossfade fill/border/label over 160 ms; **InkButton** presses 1.5 % with the shared spring; **InlinePill**, **StepKey** and **StepArrow** press 4 % with a soft accent fill for steps; the switch track colour eases with its thumb; the active tab dot pops on a spring and the FAB presses and releases with a light spring. Nothing loops, and Compose's motion scale (system "Remove animations") shortens it all automatically.

**Feel & navigation**
- **Motion:** pushing a page slides it in across the full width while the page underneath recedes 28% and dims into the paper; popping is the exact reverse and uses the same linear spec as Android's predictive-back gesture, so releasing the finger continues the motion. Tab switches are a short fade-through.
- **Persistent tab bar:** the bottom bar stays anchored on pushed pages (The Month, The Year, Budgets, Receipt, Categories, Rules, Recently deleted) with the originating tab lit; tapping the lit tab returns to its root, re-tapping a tab at its root glides back to the top (closing a search first in Activity).
- **Sheets:** spring rise, drag-to-dismiss from the handle (whole panel on picker, export and reminder sheets) with rubber-band, 28% distance or fling commit, threshold haptic, and predictive back that follows the finger; confirmation dialogs fade a paper scrim and scale/rise before reporting.
- **Haptics (Pixel-first):** a small semantic vocabulary mapped to the linear-motor-tuned `View` constants through Compose — `KEYBOARD_TAP` for every keypad digit, `SEGMENT_TICK` for chips/tabs/rows, `SEGMENT_FREQUENT_TICK` for steppers and the month/year arrows, `TEXT_HANDLE_MOVE` when you catch a sheet's grabber, `GESTURE_THRESHOLD_ACTIVATE` at the dismiss line, `GESTURE_END` as a dragged sheet falls away, `LONG_PRESS` for hold-to-clear, `TOGGLE_ON/OFF` for switches, `CONFIRM` on save and `REJECT` on invalid input and destructive confirmations. No extra permission, honours the system touch-feedback setting, and the in-app toggle confirms itself when switched on.

**Settings & data**
- Daily reminder time sheet with hour/minute steppers, autopay reminder and payment confirmation toggles, haptic feedback toggle.
- **Categories** — rename, add custom expense/income labels, remove a label (its payments and autopays move to Other), Other is protected.
- **Merchant rules** — edit, forget, or teach a rule by hand.
- **Savings target** — Settings → *Plan → Savings target* (right after Budgets: a goal, not a ceiling). Opens a small amount sheet — *"A little to keep."* — with `Set target` / `Save target` and a `Remove target` link. One quiet caption in The Year measures what was kept against the goal for the elapsed months; backups carry it, and *Start over* / *Load sample ledger* clear it.
- **Export** — CSV (one row per payment) and JSON (full snapshot with counts and checksum) through the Storage Access Framework; no storage permission needed.
- **Import CSV** — Settings → *Data → Import CSV* (`add payments from a Paper Ledger CSV`). Reads a Paper Ledger CSV export with a proper quoted-field parser (commas, quotes and line breaks in notes survive), previews before anything is written — `Payments 24`, `Dates 1–17 Dec 2026`, `Money in`, `Money out`, a warning when unreadable rows will be skipped — then `Import 24 payments`. Existing payments are never touched, labels are matched by name and type (unknown labels land under Other), rows are added as new payments with source `csv`, and a foreign header or an empty file is refused with a reason inline.
- **App lock** — Settings → *Privacy → App lock*. Needs a device screen lock (PIN, pattern, password or biometric); without one the toggle is disabled and the row says `set a screen lock on this phone first`. Turning it on or off asks for the screen lock first. With it on, a cold start (and returning after 30 seconds in the background — short file-picker detours don't bounce) shows the editorial lock screen — wordmark, `Locked.`, *"Your ledger is waiting behind your screen lock."*, an `Unlock` button — and nothing from the ledger is composed behind it until the device credential succeeds. `FLAG_SECURE` protects screenshots and the Recents preview while it's on.
- **Automatic backup** — Settings → *Data → Automatic backup*. Pick a folder once (SAF, permission persisted); after that every change quietly refreshes `paper-ledger-autobackup.json` in that folder (debounced ~1 s, plus once when the app opens), and Settings shows when it last saved. A *Back up* action beside the toggle writes a fresh copy on demand. If a background write fails (folder deleted, permission revoked) the row says so honestly — `couldn't save · last saved today, 10:42 am` in the error colour, toggle still on, action becomes *Choose folder* to re-pick and repair it — and returns to normal after the next successful save. No storage permission, no cloud, no account; switch it off any time. The same file can be picked in *Restore backup*.
- **Restore backup** — pick a JSON backup; format, version and SHA-256 checksum are verified, the counts, date and saved **budgets** are shown, and *Replace ledger* swaps the payments, autopays, labels, rules and budgets in one go. Budgets travel inside signed JSON backups; older backups without them stay valid and keep the current ceilings. *Start over* and *Load sample ledger* clear the budgets along with the ledger.
- **Home-screen widget** — *Paper Ledger · This month* (compact 2×2, resizable): the month name, the month's spend in serif figures, one italic line for today's figure (`No spend today` on a quiet day) and a `+ Add` pill that opens Add payment directly. Refreshes whenever the ledger changes and every 30 minutes; taps through to the app, and the picker shows a designed preview card instead of an empty ₹0. The earlier 4×2 *Today* card (with the budget line) is still in the codebase but switched off in the manifest — set `android:enabled="true"` on `LedgerWidgetProvider` to bring it back.
- **Quick Settings tile** — *Add payment*: one tap from the shade lands straight in the Add payment sheet.
- **Recently deleted** — soft-deleted payments and autopay plans wait here with one-tap RESTORE (a quieter safety net than the snackbar Undo), and each section has a *Clear* action (with confirmation) to empty the trash for good.
- **Launcher shortcuts** — long-press the app icon for *Add payment*, *Autopay* and *The Month* (singleTop intent handling).
- **Prototype** — Load sample ledger (the December set from the design boards, anchored to today's month) and Start over.

**System surfaces**
- **Home-screen widgets** (classic RemoteViews, no extra dependencies) and **Quick Settings tile** (`LedgerTileService`), all local-only and all able to jump straight into Add payment. Both widgets share one pure `WidgetMath` and one in-process figure cache.

## Project layout

```
app/src/main/java/com/paperledger/
├── MainActivity.kt            edge-to-edge host + notification-open intents
├── PaperLedgerApp.kt          Application, builds AppContainer
├── di/AppContainer.kt         manual wiring (database, repositories, reminders, haptics)
├── core/
│   ├── model/                 domain models + snapshot
│   ├── money/Money.kt         paise parsing, keypad rules, formatting
│   ├── date/Dates.kt          zone-aware date/time helpers
│   ├── domain/                MonthMath (month reports), YearMath (year reports), SampleData
│   ├── data/                  Room entities/DAOs/database (v2 + migration), LedgerRepository, SettingsRepository, Exporter, AutoBackup
│   ├── design/                Ledger tokens, Type scale, shared components, amounts, pulse, overlays
│   ├── haptics/               Haptics service (system + in-app toggle)
│   └── reminders/             Notifications, ReminderScheduler, broadcast receivers
├── widget/                    LedgerWidgetProvider (home-screen widget), LedgerTileService (Quick Settings)
└── ui/
    ├── LedgerApp.kt           NavHost, tab navigation, root sheet + snackbar hosts
    ├── MainViewModel.kt       single ViewModel over the snapshot; all mutations + undo
    ├── Chrome.kt              bottom bar, FAB, tab scaffold, pushed top row
    ├── Sheets.kt              root SheetController (one overlay host)
    ├── Format.kt              copy helpers (due subtitles, next pill, counts)
    ├── screens/               Home, Activity, Autopay, Month, Year, Budgets, Receipt, Settings, Categories, Rules, Trash
    └── sheets/                AddPayment, Autopay, MarkPaid, Budget, WhenPicker, Note, Category, Rule, DailyReminder, Export, Restore
app/src/test/java/com/paperledger/core/DomainTest.kt
```

## Build & run

Requirements: JDK 17+ (built with Temurin 21), Android SDK with platform 37.2 and build-tools 37.0.0.

```bash
export JAVA_HOME="$HOME/Library/Java/JavaVirtualMachines/temurin-21.jdk/Contents/Home"
export ANDROID_HOME="$HOME/Library/Android/sdk"

./gradlew :app:assembleDebug --console=plain        # APK → app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:testDebugUnitTest --console=plain    # unit tests
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.paperledger/.MainActivity
```

On first launch the ledger is empty ("A quiet start."). Load the design sample from **Settings → Prototype → Load sample ledger** to see the December figures from the boards (₹12,400 across 24 payments, four autopays, twelve merchant rules).

## Install on a phone

The APK that goes on a phone is the **release build**: R8-minified, resource-shrunk, non-debuggable, about **3 MB** (Android 8.0+).

```bash
./gradlew :app:assembleRelease --console=plain
# → app/build/outputs/apk/release/app-release.apk (copy it wherever you like)
```

> The release build is signed with a local debug keystore so it installs as an upgrade over a debug build already on your phone (same signature). Swap in a real release keystore before distributing the app to anyone else.

**Over USB**

1. On the phone: Settings → About phone → tap *Build number* 7 times, then Settings → System → Developer options → enable **USB debugging**.
2. Connect the phone, tap **Allow** on the debugging prompt, then:

   ```bash
   adb devices                                    # your phone should appear alongside any emulator
   adb install -r app/build/outputs/apk/release/app-release.apk
   ```

**Without a cable**

1. Send the APK to the phone — or serve the release output folder from this computer on the same Wi‑Fi:
   ```bash
   cd app/build/outputs/apk/release && /usr/bin/python3 -m http.server 8787 --bind 0.0.0.0
   # then open http://<this-computer's-ip>:8787/app-release.apk on the phone
   ```
2. Open the downloaded file from **Files → Downloads**. Android will ask to allow installs from that app the first time — allow it, tap **Install**.
3. If Play Protect says the app is unknown, choose **More details → Install anyway**.

Notes:
- Permissions: **notifications** and **exact alarms** (only requested when you switch a reminder on) and **boot completed** (to reschedule reminders). Haptics go through the system touch-feedback setting and need no permission; automatic backup uses a SAF folder you pick, so no storage permission is needed either. There is no internet permission and no cloud.
- The database is at schema v4 (v2 added `expense` / `income` to autopay plans, v3 the repeat interval `intervalMonths`, v4 `completedAt` for one-time plans); real Room migrations keep existing data across upgrades.
- On Android 13+ the first time you toggle *Autopay reminders* or *Daily log reminder* you will get the system notification-permission prompt.
- To uninstall: long-press the Paper Ledger icon → Uninstall (or `adb uninstall com.paperledger`).

## Tests

`DomainTest.kt` covers the math the UI relies on:

- paise parsing, keypad input rules and rupee formatting (including lakh grouping and zero amounts)
- month boundaries and month-over-month comparison
- month & year insights: month-end projection from elapsed-day pace, and the committed (autopay-linked) vs everyday spending split (income never counts as committed)
- autopay next-due computation, including 29–31st rollover into shorter months and leap years, the post-payment/post-skip schedule (on time, early, late, several cycles overdue, and landing on today), monthly equivalents for repeating amounts, and quarterly / yearly / custom intervals rolling forward in their own cadence
- category share rounding (largest-remainder, always sums to 100%)
- sample-data consistency: totals, category shares, heaviest day, no-spend days, autopay sum and rules
- JSON backup round-trip through the restore parser (including budgets, savings target and autopay repeat cadence travelling with the ledger, older files without them, and dropping budgets for labels that aren't in the file), and rejection of tampered / foreign / newer-version files or malformed budgets
- year report: twelve slices, elapsed months, average, heaviest and busiest month, largest single payment, ranked merchants with counts, category shares, income kept apart, kept amount and share, months within the monthly budget when one is supplied, savings-target progress (kept % of monthly target × elapsed months), year-over-year comparison, and empty/future years
- CSV import: round-trip of a Paper Ledger export with quoted commas/quotes/newlines and income, foreign-header rejection, skipped-row counting, blank lines, and all-unreadable files refused
- home-screen widget figures (shared by the compact 2×2 and the 4×2 card): month spend, today's spend and income kept apart, budget remainder (including over-budget and no-budget cases), and month boundaries

## Performance & engineering notes

- **One source of truth per figure.** Money parsing/formatting, month reports, year reports and the widget's arithmetic are pure Kotlin objects (`Money`, `MonthMath`, `YearMath`, `WidgetMath`) with 25 JVM unit tests; the Compose screens and the RemoteViews widget both read from those functions, so the numbers can never drift apart.
- **The widget does not reopen the database while the app is alive.** MainViewModel computes the widget's four figures from the snapshot and pushes them into the provider's tiny in-process cache (skipping broadcasts when nothing changed). Only when the system wakes the provider cold (first placement, periodic 30-minute tick, after a force-stop) does it read Room once on a background thread.
- **No heavy work on the main thread.** Room flows map and combine on `Dispatchers.Default`; automatic-backup JSON serialisation and writing run on `Dispatchers.IO`; exported CSV/JSON files are built on IO only after the destination is picked; reminder scheduling runs on IO.
- **Recomposition discipline.** Expensive derivations on Home, Activity, The Month and The Year are `remember`ed on their inputs; press, drag, pulse and sheet animations are read in the draw phase so they never recompose the page.
- **"Today" is live.** A single `LocalToday` state refreshes on foreground resume and just after midnight, so an app left open overnight never shows yesterday as today.
- **Lean release.** R8 minification + resource shrinking, no unused storage/network/haptic permissions, and regular dead-code sweeps keep the APK around 3 MB.

## Deliberately left out (MVP)

- SMS / notification capture of payments (shown in Settings as "planned for a later release", disabled, asks for no permission).
- Accounts, transfers, multi-currency, cloud sync, biometric lock.
- Budget rollovers, alerts or notifications (budgets stay quiet by design); custom range reports beyond The Month and The Year.
- Hilt, baseline profiles, screenshot-test pipeline.

## Design credit

Typefaces: **Newsreader** and **Inter** (SIL Open Font License — licence texts in `app/src/main/assets/licenses/`). Visual direction and copy follow the locked v2 design boards.
