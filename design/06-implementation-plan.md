# 06 · Implementation plan — from docs to shipped APK

This document is for after the direction is approved. Until then, nothing here has been applied: the app on `main` (`ee4f416`) still runs the v2 editorial design, and this folder is documentation plus boards only.

The plan is written against the current tree (63 Kotlin files, single `:app` module, package `com.paperledger`, Room v4, AGP 9.5.3 / Kotlin 2.5.0, Compose BOM 2026.12, release APK ~3.0 MB, 31 JVM tests). No new library dependency is required. The only new packaged assets are six IBM Plex font files (and their licence), replacing twelve existing font files.

---

## 1. Scope

**In scope**

- Replace the visual system: colours, typography, shapes, elevation, icons, ledger marks, brand mark, launcher/splash/widget/QS tinting.
- Replace/re-style every UI component, screen, sheet, dialog, snackbar and zero state to the Linen & Ink kit.
- Replace the analytics visuals with DailyColumns, SpendCalendar, MonthColumns, DonutBreakdown, ShareRibbon, AllocationBar/TargetMeter, SplitBar, PaceMeter, RankedCapsuleRows, StatStrip/StatGrid, ChartTooltip and their interactions/a11y/motion.
- Add the small pure-domain additions and tests required by the charts and copy helpers.
- Update `README.md` to describe the new design accurately, and ship a new release APK + update the local untracked `dist/` delivery files (as done in earlier rounds).

**Out of scope (do not change)**

- Room schema/entities/DAOs/migrations; `Long` paise; Indian grouping helpers; autopay roll-forward/cadence/completion logic; reminders/alarms/notification actions; backup/restore/CSV import behaviour; app-lock semantics/grace/FLAG_SECURE; widget refresh logic/WidgetMath; quick settings/add shortcuts deep links; sample data; existing test expectations for behaviour.
- No accounts, sync, cloud, network, permissions (`INTERNET` must remain absent), analytics SDKs, dark mode, tablet-specific layouts, new languages, new features such as merchant drill-down, budget alerts, or new notification types.
- No Glance/Compose-in-widgets unless separately approved (RemoteViews suffices for the 2×2 widget layout).
- No screenshot files or mockup HTML in the app module; design boards stay under `design/boards/`.

**Explicit decisions this plan assumes approved**

1. Direction "Linen & Ink" as documented in `01-principles.md`.
2. Fonts: IBM Plex Sans 400/500/600 + IBM Plex Mono 400/500/600; remove Newsreader + Inter (and their licences).
3. Clay as a signal (today, active dot, series 2, over/negative/danger, caret) with Ink for selection and primary action.
4. Pushed screens drop the bottom bar and use the 40dp back circle top bar.
5. Three ledger marks in zero/lock/saved states only; no mascots/promo/doodle wallpaper.
6. Three-milestone rollout (unless "all at once" is requested; the phases below still apply internally).

---

## 2. Current code → target impact map

| Current file / area | What changes | Risk / notes |
|---|---|---|
| `app/src/main/res/font/` (12 Newsreader/Inter TTFs, ~5.1 MB) | Remove all 12 after adding 6 Plex TTFs (see §3) | Do font swap in Milestone 1 while adding temporary aliases for old `SerifFamily`/`SansFamily` references? Cleaner: add Plex families and update `Theme.kt` alongside the first screen migration. To keep the tree compiling across the milestone, keep old font files until every `Type` reference is migrated, then delete them in a dedicated commit before M1 builds. Shrinks APK source assets. |
| `app/src/main/assets/licenses/` (`OFL-Inter.txt`, `OFL-Newsreader.txt`) | Add `OFL-IBMPlex.txt`; remove old licences once old fonts are deleted | Keep licence visible in README licences section. |
| `core/design/Theme.kt` (`Ledger`, `SerifFamily`, `SerifDisplayFamily`, `SansFamily`, `Type`) | Rewrite `Ledger` tokens (Linen/Paper/Wash/Ink/InkSoft/Muted/Faint/Line/LineStrong/Track/Clay/ClayInk/ClaySoft/BarZero/BarFuture/AvgLine/Graphite/Sand/Taupe/Oat/Scrim/OnInkAction); add `SansFamily` (Plex) + `MonoFamily`; rewrite `Type` per scale; delete serif families and obsolete tokens. During migration, legacy aliases (`Bg=Linen`, `Paper=Paper`, `Ink=Ink`, `Muted=Muted`, `Accent` mapped only for old code until removed…) can bridge compiling, but **do not ship aliases** and audit that old `Accent` isn't silently painting new surfaces Clay. | Highest-leverage file. Do first with tokens, then compile only after first component batch; keep migration commits compiling ideally. |
| `core/design/Basics.kt` (currently ~1000 lines: `tap`, `Label`, `Dateline`, `Hairline`, `InkRule`, `Monogram`, `OrnamentRule`, `SectionHeader`, `Chip`, `InkButton`, `InlinePill`, `QuietLink`, `LedgerToggle`, `BackCircle`, `OutlineCircle`, `StepKey`, `StepArrow`, icons via Canvas, `KeyValueRow`, `RememberedCaption`, `RankedBarRow`, `CommittedSplit`, `SegmentedControl`, `DownChevronIcon`) | Split into cohesive files: `Tokens.kt`/`Theme.kt`, `Foundations.kt` (`tap`, `LocalHaptics`), `Components.kt` (buttons/pills/chips/segmented/toggle/cards/rail), `Lists.kt` (`ListCard`, `ListRow`, `MonogramTile`, `DetailRow`, `SettingRow`), `Fields.kt` (`TextField`, `MetaField`, `NoteChip`, `Keypad`, etc.), `Charts.kt` + `ChartMath` consumers, `LedgerIcons.kt`, `LedgerMarks.kt`. Retire `Dateline`, `OrnamentRule`, `QuietLink`, `BackCircle`/`OutlineCircle` baked into old chrome, `KeyValueRow`, `RankedBarRow`, `CommittedSplit`, `StepKey`, `StepArrow`, old `MonthPulse`/`YearPulse` code. `tap` press behaviour stays (update default dims if needed for chips/pills). | Avoid one giant rewrite that is hard to review; move in small components with docs references. |
| `core/design/Amounts.kt` (`BigAmount`, `RowAmount`, `AnimatedBigAmount`) | Update to Plex SemiBold, new rupee span (60%/500/72% for big amounts), auto-shrink helper for overflow, keep 400ms count animation and draw-phase approach. Add `AmountText`/`StatValueText` helper for table/legend auto-shrink. | Test with large numbers and 200% font scale. |
| `core/design/Motion.kt` | Keep existing `PaperMotion` springs/durations; add chart tokens (`CHART_GROW_MS=600`, `CHART_STAGGER_MS=14`, `CHART_MORPH_MS=320`, `DONUT_SWEEP_MS=720`, `CHART_SELECT_MS=180`, `TOOLTIP_MS=140`, `SNACKBAR_MS=240`, `DIALOG_MS=220`, `MARK_MS=280`), motion-scale helper for reduced-motion snap. | Do not change existing motion values that already feel right; reduced-motion check used by new charts. |
| `core/design/Pulse.kt` (`MonthPulse` + `YearPulse`?) | Replace drawing with `DailyColumns` (compact/large) and `MonthColumns`, preserving the grow-then-morph choreography (retarget from current interpolated values) and existing `pulseFootLabels`; move calendar and donut etc. into new `Charts.kt` or per-component files. Delete old `MonthPulse` code once unused. | Keep pure math helpers tested. |
| `core/design/Overlays.kt` (`LedgerSheet`, `ConfirmDialog`, `SnackbarHost`) | Keep structural physics/back handling. Restyle to Paper panel r28, 36×4 LineStrong handle, header 20sp + 36dp Wash close circle, body; ConfirmDialog Paper r22 + 24/60 shadow + 40dp buttons; Snackbar Ink r14 + OnInkAction action. Ensure predictive back and drag callbacks still work; add optional `titleTrailing` if needed for sheets without close buttons (keep close circle default). | Test drag/predictive back/IME insets/scrim on API 36 emulator. |
| `ui/Chrome.kt` (`Tab`, `BottomBar`, `TabItem`, `Fab`, `TabScaffold`, `PushedTopRow`, `TabReselect`, `rememberNavBarBottom`) | Rewrite `BottomBar` as Paper r24-top bar with icon+label tabs, 4dp Clay dot spring, 46dp Ink FAB, 15dp gesture inset; keep `TabReselect`; add `PageHeader` and new `PushedTopBar` (with optional trailing step group/icon); update hosts. Remove old text-tab `TabItem`/`PushedTopRow` after migration. **Hide the bar on pushed routes** in `LedgerApp.kt` (currently hosted once by LedgerApp; switch to conditionally rendering bottom chrome only for `home`, `activity`, `autopay`, `settings`, and let pushed screens use `PushedTopBar` with their own safe-area padding; verify sheet scrims still overlay correctly and content does not leave a gap). | Shell change converts many screens at once; do in M1 step 1b with Home/Activity and a temporary migration of other tab/pushed screens? If other screens haven't been restyled yet, their old bottom padding must be adjusted when the bar is hidden per route; simplest is to convert all pushed screens' bottom padding in the same commit (mechanical: remove `Spacer` for bar; add safebar) and leave visual restyle for later milestones. Keep changes compiling. |
| `ui/Format.kt` | Add copy helpers for new labels/sentences: comparison lede, projection sentence, no-budget projection, savings target sentences, day/month tooltip strings, payment counts singularisation, month labels under badges, backup status strings (already exists), etc. Keep existing formatting functions and tests. | Pure string functions; add unit tests where practical (JVM-friendly if they don't depend on Android resources). |
| `core/domain/MonthMath.kt` (`DaySpend`, `CategoryShare`, `MonthReport`, `buildReport`, `pulseFootLabels`, `pulseFootDays`) | Add `dailyCounts` to `MonthReport`, `count` to `CategoryShare` (default 0), optional committed/everyday counts if showing counts in SplitBar, plus pure `merchantShares(expenses, categories, limit)` if moving Month top-merchants computation; fill in `buildReport`; keep all existing totals/percent/committed/projection logic identical. | Existing tests must pass; add new tests. |
| `core/domain/YearMath.kt` (`MonthSlice`, `MerchantShare`, `YearReport`, `buildYearReport`) | Add `count` to `CategoryShare` instances (already same type), optional committed/everyday counts; keep `keptPct`/`savingsTargetPct`/`monthsWithinBudget` formulas as-is; ensure zero/negative edge tests. | No structural changes beyond additive fields. |
| New `core/domain/ChartMath.kt` | `mergeTailShares`, `calendarLevel(frac/value,max)`, `firstWeekdayOffset`, `monthGridCells`, `barFraction`, `paceFraction`, maybe display-name helper for merged Other. | Pure Kotlin/JVM; unit tests in `DomainTest.kt` or new `ChartMathTest.kt`. |
| `core/design/LedgerIcons.kt` + `LedgerMarks.kt` (new) | `ImageVector` definitions for icon list (~24) and 3 ledger marks; optional `BrandMark` composable (26dp ink square + P) and a `LedgerP` vector for launcher/splash/widget small icons. Replace ad-hoc Canvas icons. | Use Material `Icons` only if already available; preferred: self-authored paths (no new dependency). |
| `ui/LedgerApp.kt` (`LedgerApp`, NavHost routes, `SheetHost`, `pendingOpen`, Snackbar placement, bottom bar hosting, lock integration) | Conditional bottom bar for tab routes only; sheet hosts keep root overlay; dialog/snackbar stacking above sheet; routes unchanged (`home`, `activity`, `autopay`, `settings`, `month/{y}/{m}`, `year/{y}`, `receipt/{id}`, `budgets`, `categories`, `rules`, `recently-deleted`); Add pending deep links / notification / widget / shortcut routing unchanged. Ensure snackbar sits above bar or sheet properly. | High-touch but structural; test nav/back/predictive back/deep links. |
| `ui/MainViewModel.kt` | No behavioural change expected. If sheet titles/labels need new UI-only state (e.g., default segment for Add income), pass through existing callbacks or sheet controller; do not move business logic into composables. | Treat as read-only unless a small UI-state field is required. |
| `ui/screens/HomeScreen.kt`, `ActivityScreen.kt`, `AutopayScreen.kt`, `SettingsScreen.kt`, `MonthScreen.kt`, `YearScreen.kt`, `ReceiptScreen.kt`, `BudgetsScreen.kt`, `CategoriesScreen.kt`, `RulesScreen.kt`, `TrashScreen.kt`, `LockScreen.kt` | Restyle each per `05-screens.md`; integrate new components/charts; remove old serif/caps/italic code; update layouts/paddings for new nav and bottom insets; preserve all callbacks and business logic. | Do Home/Activity in M1, Month/Year in M2, rest in M2/M3 as per phases. |
| `ui/sheets/` (14 sheets: AddPaymentSheet, AutopaySheet, MarkPaidSheet, BudgetSheet, SavingsTargetSheet, CategorySheet, RuleSheet, NoteSheet, DailyReminderSheet, ExportSheet, ImportCsvSheet, RestoreSheet, WhenPickerSheet, MonthPickerSheet) | Convert to new `LedgerSheet` chrome; replace fields/buttons/chips/segmented/toggles/rows; AddPaymentSheet new keypad & MetaFields; AutopaySheet cadence chips and layout; MarkPaidSheet; pickers selected states; Export/Restore/Import callouts & saved states; keep every existing flow/callback/validation copy semantics. | Test each sheet open/save/cancel/undo/rotation/process-death? At least smoke-test on emulator with UI dumps and manual run. |
| `ui/LockScreen.kt`, `MainActivity.kt` | Restyle lock layout (Linen, mark, brand row, "Locked.", Ink Unlock); keep auth/FLAG_SECURE/30s grace logic untouched. `MainActivity` mostly unchanged (theme/splash via resources). | Don't alter lock logic beyond composable layout. |
| `core/design/LocalToday.kt`, `core/haptics/Haptics.kt`, `ui/PlatformHaptics.kt`, reminders, widget providers, `WidgetMath`, `LedgerRepository`, `AppContainer`, `Exporter`, `CsvImport`, `AutoBackup`, DB files | No planned changes, except widget layouts/backgrounds/previews & launcher/splash drawables/colors/themes/shortcut icons if the new brand mark requires. Widget provider text colours/styles come from layouts; keep logic/caching. | Widget uses RemoteViews; test fonts fallback. QS tile/notification icons updated drawables only. |
| `app/src/main/res/layout/widget_*.xml`, `drawable/widget_bg.xml`, `widget_pill.xml`, `drawable/ic_launcher_foreground.xml`, `ic_splash_ledger.xml`, `mipmap-anydpi-v26/ic_launcher.xml`, `values/colors.xml`, `values/themes.xml`, `values-v31/themes.xml`, `xml/shortcuts.xml` (icons/colors) | Restyle widget backgrounds/card to Paper/Linen + Ink text + Ink `+ Add` pill; recompose widget previews; redraw launcher/splash P in Plex on Ink/Linen keeping monochrome; update `paper_bg`/`icon_bg` and any shortcut/tile drawable refs; notification small icon `ic_stat_ledger` updated glyph. | Keep XML IDs and provider classes unchanged so manifest/deep links/widget logic untouched. Verify widget sizing on launcher and splash on API 36 emulator. |
| `README.md` | After implementation: describe Linen & Ink, IBM Plex fonts, new components/charts, remove v2 claims (Newsreader/Inter, terracotta, hairlines, lozenge/masthead double rule, typography/copy references), update design docs links (`design/`), keep builds/features/install accurate; no personal paths/IPs/QR/dist references. | Do only when code ships, not in this proposal commit (a one-line pointer may be added now). |
| `app/src/test/java/com/paperledger/core/DomainTest.kt` (+ new tests) | Keep 31 tests; add ChartMath/count/merge/calendar/pace/copy-helper tests (see §6). | Run `:app:testDebugUnitTest`. |

---

## 3. Font swap — exact steps

1. Resolve the OFL TTFs from the IBM Plex upstream release (SIL OFL 1.1, Copyright © 2017 IBM Corp., Reserved Font Name "Plex"):
   - `IBMPlexSans-Regular.ttf` (400), `IBMPlexSans-Medium.ttf` (500), `IBMPlexSans-SemiBold.ttf` (600)
   - `IBMPlexMono-Regular.ttf` (400), `IBMPlexMono-Medium.ttf` (500), `IBMPlexMono-SemiBold.ttf` (600)
   - (The board previews were rendered from these exact weights; the subset copies embedded in the HTML are only Latin/rupee preview subsets, **not** what ships. Ship the full upstream TTFs so future copy/characters are covered.)
2. Rename lowercase into `app/src/main/res/font/`:
   `ibm_plex_sans_regular.ttf`, `ibm_plex_sans_medium.ttf`, `ibm_plex_sans_semibold.ttf`, `ibm_plex_mono_regular.ttf`, `ibm_plex_mono_medium.ttf`, `ibm_plex_mono_semibold.ttf`.
3. Add `app/src/main/assets/licenses/OFL-IBMPlex.txt` from the upstream `LICENSE.txt`.
4. In `Theme.kt`, define:
   ```kotlin
   val SansFamily = FontFamily(
       Font(R.font.ibm_plex_sans_regular, FontWeight.Normal),
       Font(R.font.ibm_plex_sans_medium, FontWeight.Medium),
       Font(R.font.ibm_plex_sans_semibold, FontWeight.SemiBold),
   )
   val MonoFamily = FontFamily(
       Font(R.font.ibm_plex_mono_regular, FontWeight.Normal),
       Font(R.font.ibm_plex_mono_medium, FontWeight.Medium),
       Font(R.font.ibm_plex_mono_semibold, FontWeight.SemiBold),
   )
   ```
   No italic fonts; never set `FontStyle.Italic` in new tokens. All `Type` tokens per `02-foundations.md` §2.2 (use `TextUnit.em` for tracking; do not set `fontFeatureSettings` for tabular digits — Plex Sans digits are tabular by default).
5. Delete all `newsreader_*` / `inter_*` files and `OFL-Inter.txt`, `OFL-Newsreader.txt` once migration compiles with no references. `grep -rn "newsreader\\|inter_\\|SerifFamily\\|SerifDisplayFamily\\|FontStyle.Italic" app/src/main` must return nothing.
6. Verify on device: hero `₹12,400` renders digits aligned in a column with row amounts; `₹` present (not a tofu box) in Plex Sans and Mono; check `.`/`×`/`·`/`—` glyphs; APK shrinks by roughly the difference in font assets (~3.6 MB uncompressed, partially offset by R8/resource shrink in current build; final APK should stay ~3 MB or smaller).
7. Update typography mentions in `README.md` (when shipping) to IBM Plex Sans + Mono, OFL licence path, and the bundled-files list.

---

## 4. Phased delivery

Three milestones; each ends with a working debug build and tests green. Commit granularity is one focused commit (or PR-style commit group) per item below; keep the repo clean (no build artifacts, screenshots, APKs or dist files tracked).

### Milestone 1 — Foundations, shell, Home, Activity, Add payment

Goal: a shippable build that already looks like the new direction on the most-used paths; old screens still compilable using transitional aliases but restyled in subsequent milestones.

1. **Fonts + tokens + theme** — add Plex TTFs/licence, rewrite `Ledger` tokens and `Type` scale, add `BrandMark`, base shapes (`SurfaceCard`, text atoms, `Link`, `Label`, `Meta`), add `PaperMotion` chart tokens, `OnInkAction`, `Scrim`. Add pure `ChartMath` skeleton only if needed now (DailyColumns growth can use simple fractions in M1; full `ChartMath` in M2).
2. **Icons, marks, chip/button/segmented/toggle** — `LedgerIcons.kt`, `LedgerMarks.kt` (Quiet first; Locked/Saved in M3 if time), `PrimaryButton`/`SecondaryButton`/`DangerButton`/`IconButton`, `InlinePill`, `Badge`, `Chip`/`ChipPicker`, `SegmentedControl`, `LedgerToggle`, `StepArrows`, `MonthPickerPill`, `QuickActionRail`.
3. **Inputs** — `TextField`, `MetaField`, `NoteChip`, `SearchField`, `Keypad`; update `Amounts.kt` (Plex, rupee spans, auto-shrink, `RowAmount`, `AnimatedHeroAmount`).
4. **Shell + navigation** — rewrite `BottomBar`/`Fab`, `PageHeader`, `PushedTopBar`; conditionally hide the bar on pushed routes; adjust pushed screens' bottom insets mechanically; restyle `LedgerSheet`, `ConfirmDialog`, `SnackbarHost` frames (all sheets immediately inherit new Paper chrome; individual sheet content restyled as touched in M1/M2/M3, but ensure no broken visuals in the interim — milestone can only ship when every sheet is at least coherent; budget time to restyle all sheet content in M2–M3 before final).
5. **Home** — HeroCard, compact DailyColumns card (with average line + tag), Again chips, Upcoming/Today cards, zero states, quick rail wiring. Replace `HomeScreen` entirely. Widget / launcher can wait for M3.
6. **Activity** — PageHeader, month pill + StepArrows, summary, full-width segment, day-grouped list cards, chips, search mode, zero states. Replace old Activity layout.
7. **AddPaymentSheet** — new sheet content (segment, AmountField, NoteChip, label ChipPicker, MetaFields, RememberedCaption, hairline Keypad, PrimaryButton); EditPaymentSheet shares it. Test block keypad / system keyboard toggle / long-press clear / focus fixes / save + Undo.
8. **Smoke tests & cleanup** — M1 commit(s); run unit tests, assemble debug, install on emulator; UI dump checks of Home/Activity/Add/Keyboard/search/zero state (no screenshots in repo).

Exit M1: Home, Activity, Add payment, shell/nav, overlays look and behave per boards; other screens compilable (some still awaiting restyle, tracked in M2/M3).

### Milestone 2 — The Month, The Year, analytics system, remaining screens & sheets

Goal: all analytics shipped; every screen restyled; visual QA of full app.

1. **Domain additions + ChartMath + tests** — `MonthReport.dailyCounts`, `CategoryShare.count`, optional committed/everyday counts, Month top-merchants helper, `ChartMath` (merge tail, calendar level/offset, bar fraction/pacing), copy helpers; keep existing 31 tests passing; add new tests.
2. **Chart components** — `ChartCard`/`ChartWell`/`ChartFoot`, `DailyColumns` (compact + large, selection, tooltip), `SpendCalendar`, `MonthColumns`, `DonutBreakdown`, `ShareRibbon`, `SplitBar`, `AllocationBar`+`TargetMeter` (MoneyInOut card), `PaceMeter`, `RankedCapsuleRows`, `StatStrip`, `StatGrid`, `ChartTooltip`, selection/drill-down state helpers, entrance/morph/selection animations, semantics/accessibility. Remove old `MonthPulse`/`RankedBarRow`/`CommittedSplit`/`BudgetMeter` code once unused.
3. **Home analytics update** — wire compact DailyColumns copy to new component (if M1 had a simpler bars version, replace with final).
4. **The Month** — full screen per `05-screens.md` §4: hero, pace card, Day-by-day card with Columns⇄Calendar, donut card, StatStrip, SplitBar, Who you paid, whole-year link, zero states; verify tooltips, drill-downs to Activity, budget sheet opens from pace/legend captions.
5. **The Year** — full screen per `05` §5: hero, MonthColumns, Money in and out + target, Where it went ribbon, The year in numbers grid, Committed & everyday, Who you paid, zero states; verify tooltips/two-tap/footer open to Month, year steppers, illustrative data with income/committed vs sample.
6. **Remaining screens** — Receipt (ticket, label chips, rule caption, details card, actions, confirm), Autopay (overview card, Active/Income/Paused/Done, add links, MarkPaid flows), Settings + subscreens (Budgets, Categories, Rules, Recently deleted), LockScreen; settings rows/toggles.
7. **Remaining sheet content** — AutopaySheet, MarkPaidSheet, BudgetSheet, SavingsTargetSheet, CategorySheet, RuleSheet, NoteSheet, DailyReminderSheet, ExportSheet, ImportCsvSheet, RestoreSheet, WhenPickerSheet, MonthPickerSheet: new chrome/fields/chips/segmented/toggles/callouts/primary buttons; verify every flow's behaviour and validation.
8. **Analytics & UX verification on emulator** — sample ledger: Home, Month (tooltip, Calendar toggle, donut drill-down, legend budget caption if set), Year: seed/verify full-year data scenario (temporary test data or an instrumentation/debug fixture outside shipped sample data — do not change SampleData contract; can use existing import CSV? Or unit-test + manual with a debug seed), Activity filter chips/search, Add sheet modes, Autopay mark paid/pause/resume, Receipt label change/Always/Delete/Undo, Settings toggles, lock screen, empty states, large font scale.

Exit M2: entire UI on Linen & Ink; all charts interactions live; unit tests + smoke checks green.

### Milestone 3 — System surfaces, polish, documentation, release

1. **Brand surfaces & system UI** — launcher adaptive icon/monochrome/splash (`values-v31`), `colors.xml`, app mark; compact widget layouts/backgrounds/previews + legacy 4×2 widget layouts kept disabled but palette-consistent; Quick Settings tile/notification small icon/shortcut icons.
2. **Polish & accessibility audit** — TalkBack pass (charts summaries, tabs, buttons, sheets, toggles, legend rows, calendar cells), font scale 150–200% screenshots? (verify via UI dumps/manual), contrast token grep, touch-target padding audit, reduced-motion check, empty/future/past month states, snackbar placement above bar/sheets, dark-mode check (app stays light), large-amount stress via test input, physical Pixel 10a smoke if available (notifications, widget, QS tile, lock, predictive back).
3. **Docs & README** — update `README.md` (design system section, typography/fonts/licences, components/analytics, project structure if new files, screenshots none, install unchanged); keep `design/` docs as the v3 specification and update them if anything changed during build (docs must not lie); add a short "Design docs" link in README.
4. **Release** — `./gradlew :app:testDebugUnitTest :app:assembleRelease --console=plain`; verify tests, APK size (~3 MB or smaller), `aapt dump permissions` has no INTERNET, install on emulator (`adb install -r …`), smoke-run; copy APK to untracked `dist/paper-ledger-0.1.apk` and refresh `dist/scan-to-install.png` if the local phone-delivery server is still in use; commit source (README, app/, design/); push `main` to `https://github.com/vijayvenkatj/slop-ledger`; verify `git status` clean and no artifacts/screenshots tracked.

---

## 5. Testing strategy

### 5.1 JVM unit tests (keep 31 + add)

Keep `app/src/test/java/com/paperledger/core/DomainTest.kt` green with identical expectations for Money, Dates, MonthMath, YearMath, WidgetMath, AutopaySchedule, AutopayCadenceMath, MonthAndYearInsights, Backup, CsvImport. Add tests for:

- `ChartMath.barFraction`: zero max, value > max clamp, normal; small values.
- `ChartMath.calendarLevel`: exact boundaries 0, 0.25, 0.2501, 0.50, 0.75, 1.0, >1 clamped; max ≤ 0 safe.
- `ChartMath.firstWeekdayOffset` / `monthGridCells`: December 2026 starts Tuesday (offset 1), Feb 2028 leap, Feb 2026 28 days, a month starting Monday/Sunday; total cells multiple of 7; trailing blank counts.
- `ChartMath.mergeTailShares`: ≤6 returns unchanged; 7+ merges tail into final "Other"/"Other + n" with sums preserved (paise), percents sum to 100 (largest remainder), counts summed, deterministic ordering/tie; real "Other" category interaction.
- `ChartMath.paceFraction`: elapsed 0, mid-month, 100% clamp, past month assumption handled by caller (fraction 1).
- New report fields: `dailyCounts` sums per day = count of expenses that day, zeros on no-spend days, length = days in month; `CategoryShare.count` matches transactions per category, incl. income reports if shared; committed/everyday counts (if added) sum to expense count and committed share still matches `committedPaise`.
- `MonthMath.merchantShares` (if moved): ranking by total desc, count tie-break, name fallback to category/"Payment", limit 4, empty list.
- Year edge cases for AllocationBar/TargetMeter copy helpers if placed in pure code: kept = 0, kept negative, target reached >100%, no income.
- Copy helpers in `Format.kt` only where they are pure (no Android resources): projection sentence formatting, savings sentence, percent strings, count pluralisation, badge text ("NEXT · IN 2 DAYS"), tooltip day/month strings.

### 5.2 Emulator / manual verification (no screenshots committed)

- Use the existing AVD `paperledger_api36` on sample data (₹12,400, 24 payments, 4 autopays, 12 rules, 3 active + 1 paused; app lock off; emulator PIN noted previously, clear/re-set as needed). Use `adb` UI dumps, logcat crash filtering (`FATAL EXCEPTION`) and the temp `pl-tools/tap.py` style driver; do not add screenshots to the repo.
- **Home:** header mark/wordmark/DEC 2026; hero ₹12,400, delta, budget bar 83%; rail 3 actions; chart bars with clay today and avg tag; Again chips scroll; Upcoming Netflix/Airtel; Today 3 rows; bottom bar active Home; press `Add income` opens Add sheet with Income selected; `Autopay` rail opens Autopay tab; `The month ›`/chart card opens Month; zero data after Start over → "A quiet start." state.
- **Activity:** title + search; month pill opens picker; segment filters; day cards/totals; scrolling; filtered chip removal; search query + no-results state; empty month state; bottom bar active Activity.
- **Add payment:** block keypad digits result in `₹320`, long-press backspace clears; tap amount → system keyboard; note chip edit; label chip select; Paid to/When MetaFields and Remembered caption reserve; save → sheet closes, snackbar Undo, Home/Month/Year/Activity update; Edit mode; zero-amount primary disabled.
- **The Month:** arrows prev/next disabled logic; hero, pace card tick/projection; Columns selection → tooltip → footer `Open 14 Dec ›` / `Clear` → Activity filtered to day; Calendar toggle grid levels/today ring/future dashed/no shape errors; donut segment select/centre change/legend drill-down; stat strip values; whole-year link. With a test ledger that has autopay-linked payments/budget/categories: SplitBar shows, hidden when none; category budget caption opens BudgetSheet.
- **The Year:** arrows; MonthColumns selection/tooltip/second tap opens Month; avg tag; Money in and out with income data (use a test ledger/backup loaded via Restore or temporarily seeded debug data during testing, then restore sample); target meter; ribbon + legend; six-stat grid; SplitBar & Who you paid below; zero year (past empty) state. Confirm sample ledger Year behaves sanely with only one month of data (other months zero/future ticks; income card hidden if no income; committed hidden; merchants from sample).
- **Receipt:** ticket, label chips recategorise, Always rule link, Note row edit, Edit payment, Again/Duplicate/Delete confirm+Undo, autopay-linked receipt Plan row (via test ledger).
- **Autopay:** overview ₹817 monthly average, badge `NEXT · IN 2 DAYS`, rows, Mark paid sheet flow → Undo, Paused Resume, add autopay/income sheets with cadence chips (Once hides renewal day; Custom stepper 2–36), history line, completed plan Done section/Delete-only via test data.
- **Settings/sheets:** rows/kickers/toggles, budgets/savings/categories/rules/trash/sheets, Export/Import/Restore/backup failure callout, reminder sheets & notification permission flows unchanged.
- **Lock:** enable app lock with PIN/password, background >30s, return → Lock screen Linen/mark/Unlock; wrong auth message; unlock returns to prior state.
- **System:** launcher icon normal + themed monochrome; splash on cold start (Linen + mark); 2×2 widget on launcher + Add deep link + refresh after adding payment; QS tile adds payment; shortcuts; notifications action buttons (Mark paid / Skip / Remind tomorrow) still work.
- **Accessibility/quality:** TalkBack on Home, Month chart, calendar, donut legend, tabs, Add sheet keypad; font scale 1.5/2.0 on Home, Month, Add sheet, Settings; animation scale 0 (reduce motion); Haptics off; dark mode (app stays light); large amounts; offline/no INTERNET permission.

### 5.3 Release verification commands

```bash
export JAVA_HOME="$HOME/Library/Java/JavaVirtualMachines/temurin-21.jdk/Contents/Home"
export ANDROID_HOME="$HOME/Library/Android/sdk"
./gradlew :app:testDebugUnitTest :app:assembleRelease --console=plain
# test count from app/build/test-results/testDebugUnitTest/*.xml
$ANDROID_HOME/build-tools/<version>/aapt dump permissions app/build/outputs/apk/release/app-release.apk | grep -i internet   # must be empty
$ANDROID_HOME/platform-tools/adb install -r app/build/outputs/apk/release/app-release.apk
# smoke via adb UI dumps + logcat crash filter
git status --short   # only intended source/docs/README changes; no dist/, *.apk, screenshots
```

---

## 6. Acceptance checklist (ship gate)

**Typography & foundations**

- [ ] Six IBM Plex TTFs are bundled and referenced; no Newsreader/Inter files, families, licences or `FontStyle.Italic` remain in shipped UI code; README fonts/licences updated.
- [ ] `Type` has no serif tokens; every text in screens/sheets uses a token from `02-foundations.md` (spot-check hero/title/section/row/meta/label/mono/button/chip/tab roles).
- [ ] All buttons, chips, tabs, pills and links are sentence case, Plex Sans; caps appear only on micro labels, badges and mono data tags.
- [ ] Hero amounts are 52sp SemiBold Plex with a 60%/500/72% rupee; row amounts tabular and right-aligned; digit columns line up in list rows.
- [ ] No `SerifFamily`, `Dateline`, `OrnamentRule`, `QuietLink`, `InkRule` section use, `PushedTopRow`, `RankedBarRow`, `CommittedSplit`, old `MonthPulse`/`YearPulse` remain in UI code; `grep` for `Accent` shows only intended Clay signal usage (no selected chips/toggles painted Clay).

**Colour, shape, surfaces**

- [ ] Palette values in code match the token table (Linen/Paper/Wash/Ink/InkSoft/Muted/Faint/Line/LineStrong/Track/Clay/ClayInk/ClaySoft/BarZero/BarFuture/AvgLine/Graphite/Sand/Taupe/Oat/Scrim/OnInkAction).
- [ ] Cards are Paper r22 pad 18 flat with ink-at-4.5% edge; no shadows on content; only sheet/dialog shadows exist.
- [ ] Icons are vector line icons at 1.75dp/24dp grid; no new icon dependency; icon-only buttons have descriptions; labels accompany tabs and rail.
- [ ] Ledger marks appear only in zero/lock/saved contexts; Quiet mark replaced lozenge + italic empty lines; no mascot/promo art/doodle wallpaper anywhere.

**Navigation & components**

- [ ] Bottom bar: Paper top-corner-24 bar, icon + label tabs, active Ink + 4dp Clay dot, 46dp Ink FAB, 15dp inset, no shadow; tabs switch with fade-through; reselect scroll-to-top still works; re-tap does not replay animations unexpectedly.
- [ ] Pushed screens (Month, Year, Receipt, Budgets, Categories, Reports, Recently deleted) show the 40dp back circle + 22sp title + trailing action only, no bottom bar, and include the 22dp safe area.
- [ ] HeroCard, QuickActionRail, ListCard/ListRow/MonogramTile, InlinePills/Badges, Chip/ChipPicker, SegmentedControl (40dp + small 30dp), LedgerToggle, StepArrows, MonthPickerPill, TextField, MetaField, NoteChip, Keypad, SearchField, ConfirmDialog, SnackbarHost, Callout, EmptyState, BrandMark, PageHeader, PushedTopBar, TicketCard, SettingRow, DetailRow all exist and match their board/spec states (default, pressed/selected, focus, disabled).
- [ ] All sheets use the Paper r28 frame with handle/title/close; drag/rubber-band/28%-or-fling/predictive-back/spring/scrim behaviours verified; every sheet's primary is a full-width Ink 54dp button; destructive actions confirm and/or Undo; snackbars sit clear of bars, keypads and primary buttons.
- [ ] Add sheet: block keypad and system number keyboard both work; note-first order kept; MetaFields replaced dotted editors; long-press backspace clears; Remembered slot reserves height (no jump); save/edit flows + Undo intact.
- [ ] Settings groups use Paper ListCards with kickers and toggles (Ink ON); no dateline; "LOCAL ONLY" mono tag.

**Analytics**

- [ ] All chart acceptance items in `04-analytics.md` §9 pass (DailyColumns compact/large, pace tick/projection, Columns⇄Calendar, donut + legend + drill-down/budget captions, split bar, stat strip/grid, MonthColumns + tooltip + open link, Money in/out allocation + target + negative-kept case, ShareRibbon, RankedCapsuleRows, chart footers, tooltip placement/clamp/flip, no line charts/grid lines).
- [ ] Home/Month/Year order matches `05-screens.md`; The Year's old month-row list removed; no zero-filled charts anywhere; selected states clear on period/view change; tooltip semantics/spoken summaries present; reduce motion snaps; haptics only on selection/drill.
- [ ] Sample ledger figures unchanged (₹12,400, 24 payments, 4 autopays, 12 rules, 3 active + 1 paused; category shares 39/21/12/11/11/6; heaviest 5 Dec ₹1,904; etc.); Year board illustrative numbers are only in docs, not seeded into sample data.

**System, quality, privacy, repo**

- [ ] Launcher icon (Plex P on Ink, monochrome layer), Linen splash, updated widget (2×2 active, 4×2 disabled coherent), QS tile icon, shortcuts/notification small icon updated; deep links still work; widget uses RemoteViews-safe fonts with fallback verified.
- [ ] Lock screen restyled; auth/FLAG_SECURE/30s grace logic untouched and verified with PIN/password; no ledger composed while locked.
- [ ] Existing 31 JVM tests pass plus new ChartMath/report/copy tests; release `assembleRelease` succeeds; APK ~3 MB or smaller; no `INTERNET` permission or new dependencies; no crashes in logcat across smoke flows.
- [ ] TalkBack + font scale 150–200% + large amounts + reduce motion + haptics off sanity checks done; AA contrast token audit passes (including calendar L3 Ink text and no Muted on ClaySoft).
- [ ] README updated (design, fonts, licences, components/charts, design docs link) and still free of personal paths/IPs/QR/dist/APK references; `design/` docs remain accurate after any build-time adjustments; repo clean with only intended tracked files; no screenshots/APKs/dist/temp artifacts; `main` pushed and verified with `git ls-remote`/`git status`.

---

## 7. Risks, unknowns & mitigations

| Risk | Likelihood / impact | Mitigation |
|---|---|---|
| Visual regression during the big component migration (half old/half new screens) | Medium / Medium | Milestones: M1 touches shell + Home/Activity/Add fully; mechanical pushed-bar padding fix in one commit; don't ship intermediate states to the user's phone until each milestone passes smoke checks. Keep old tokens aliased only until compile passes, then remove. |
| Custom fonts in RemoteViews widget ignored by some launchers | Medium / Low | Use XML `@font` where supported and a system `sans-serif-medium` fallback in widget TextViews; widget logic and `WidgetMath` unchanged; visual check on Pixel launcher; document fallback in README if needed. |
| Amount overflow at 3 columns / large font / 8-digit rupees | Medium / Medium | `AmountText` auto-shrink helper (min 0.72–0.8×), test `₹99,99,999` and font scale 200%; stat columns/legend allow ellipsis only on names, never on digits; legal chars `−`, `₹`, `×`, `·` verified in Plex Sans/Mono. |
| Calendar cell hit targets below 48dp (7 cols on 314dp) | Medium / Medium | Use 44dp-high cells with 4dp gaps (hit slop/overlap-safe semantics), weekday numbering and footer `Open … ›` link; TalkBack relies on cell semantics + footer link; document trade-off; test taps at cell edges. |
| Chart tooltip clipping inside card/well, overlap on tall bars | Medium / Low | `clip = false` on well/canvas overlay; clamp + flip logic specified in 04 §3.2; QA all months/highest bars (`5 Dec ₹1,904`, `Sep ₹23,280`) and 3-col layouts; tooltip follows selection and clears on scroll. |
| Donut segment gaps/hit-testing off-by-angle | Low / Medium | Pure geometry helper + tests; `strokeCap = Butt`, 3dp gap via angle; hit test using angle & radius; legend rows remain primary accessible drill-down. |
| Year sample ledger lacks income/committed/full-year data → Year analytics visually empty on default sample | Medium / Low | Acceptable honest behaviour (cards conditionally hidden; zero months as ticks); use unit tests + a temporary test ledger for QA; docs boards mark the full-year illustration clearly; do not alter `SampleData` contract unless the user asks for a richer sample later (could be a follow-up). |
| Hiding bottom bar on pushed routes breaks padding/gesture insets or snackbar anchor | Medium / Medium | Adjust pushed screens' bottom padding/safebar in one shell commit; verify snackbar placement above sheets/tab bar; test nav back stack/predictive back and deep links (Receipt/Autopay). |
| Scope/time creep from restyling 14 sheets + 12 screens | High / Medium | Prioritize per milestones; keep sheet layouts single-column and reuse kit components; every sheet is mostly chrome + field/segment/toggle swaps; budget explicit polish time; no new features. |
| TalkBack/accessibility issues in Canvas charts | Medium / Medium | Plot `contentDescription` summaries, semantic legend rows/cells, footer link for drill-down; avoid tooltip-only values; manual TalkBack pass in M3; custom actions only as enhancement. |
| Haptics/animation regressions | Low / Low | Keep existing `Haptics`/`PlatformHaptics` and `PaperMotion` values; new chart animations draw-phase only; test reduce-motion scale 0 and haptics off. |
| Font licensing/docs accuracy | Low / Low | Bundle upstream OFL text, list exact 6 files in README; remove old licences with old fonts; `design/boards` embed subsets only as OFL-permitted preview (not shipped). |
| Pushed work to public repo includes personal data | Low / High | Keep README de-personalised; never commit `dist/`, APKs, screenshots, keystores; verify `git status` and `git ls-files` before push; `design/` docs contain no local paths or IPs. |

**Open decisions to confirm before M1 starts** (same list as `design/README.md`): direction approval; fonts (Plex Sans + Mono, removal of Newsreader/Inter); Clay as signal vs fill; pushed screens dropping the bottom bar; ledger marks; rollout (three milestones vs single pass). If any answer differs, update the affected docs/boards first so code and docs never diverge.

---

## 8. Definition of done (summary)

The redesign is done when every screen and sheet matches the Linen & Ink boards and docs, every chart behaves as specified, the existing 31 tests plus new pure tests pass, the release APK builds at ~3 MB with no new permissions/dependencies, TalkBack/font-scale/reduce-motion sanity checks pass, the emulator smoke run is crash-free, README + `design/` docs are accurate, and `main` is pushed clean to `https://github.com/vijayvenkatj/slop-ledger`.
