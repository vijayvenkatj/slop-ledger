# 05 · Screens — every surface, top to bottom

This is the screen-by-screen build sheet for Linen & Ink. Each section gives the visual order (top → bottom), the components used, copy, interactions, and states. Behaviour that already ships is preserved unless this document explicitly says otherwise; the main explicit changes are visual, plus two navigation decisions: **pushed screens drop the bottom bar**, and **The Year's month list is replaced by the MonthColumns chart**.

Boards: 01 Home & The Month · 02 The Year & Analytics · 06 Activity & Add payment · 07 Autopay, Receipt & Settings. Token and component details are in [02-foundations.md](02-foundations.md), [03-components.md](03-components.md), [04-analytics.md](04-analytics.md).

Global screen rules:

- Background is always Linen `#F8EFE5`. Content padding 20dp left/right. Status bar icons dark (Ink) on Linen; system bars transparent.
- Tab screens (Home, Activity, Autopay, Settings) use status inset + 6dp top margin and end with the Paper `BottomBar` (66dp row + 15dp inset + 2dp).
- Pushed screens (The Month, The Year, Receipt, Budgets, Categories, Merchant rules, Recently deleted) start with `PushedTopBar`, have no bottom bar, and end with a 22dp safe area behind the gesture pill.
- Sheets/dialogs use scrim Ink 46%; content behind stays in place (no scale/parallax).
- Copy uses Plex Sans/Plex Mono; amounts via `Money`; no italics/serif/all-caps buttons.
- Zero states use `EmptyState` with a ledger mark; never a zero-filled chart.

---

## 1. Home (tab · board 01)

**Job:** answer "how is this month going, what needs attention, and what did I spend today?" in one calm scroll, with logging one tap away.

**Layout (top → bottom):**

1. Status bar inset, 6dp.
2. **Header row** (padding 20dp): `BrandMark` 26dp + 9dp + `Paper Ledger` wordmark 19sp SemiBold Ink on the left; `DEC 2026` in Plex Mono 10.5sp Muted (+6%) on the right. (Replaces the v2 masthead, dateline, double rule.)
3. 15dp gap → **HeroCard** (Paper r22, pad 18/18/16):
   - Row: `SPENT THIS MONTH` label 11sp SemiBold caps Muted left; `● December` month tag (5dp Clay dot + 12sp Medium Muted) right.
   - 10dp → `AnimatedHeroAmount` 52sp/54 SemiBold −4.5% Ink, rupee 60%/500/72% (`₹12,400`).
   - 9dp → delta row: 14dp arrow icon + percent 13sp SemiBold + words 13sp Muted: `↘ 8%  less than November` (favourable = Ink; unfavourable spend-up = ClayInk + `↗ 12%  more than November`-style copy). If there is no previous-month spend/comparison, omit the delta row.
   - 15dp → **compact budget block** when `settings.monthlyBudgetPaise > 0`: 10dp meter (`Track` track, Ink fill, Clay fill when over, width = spent/budget clamped) → 8dp → row: left 12.5sp Medium Ink tabular `₹2,600 left of ₹15,000` (or ClayInk `₹7,600 over` when over); right Mono 10.5 Muted `83%`. If no budget is set, the card ends after the delta row (no empty block, no projection line).
4. 12dp → **QuickActionRail** (Ink r20, height 70dp): 3 equal actions with 22dp Paper icons + 12.5sp Medium Paper labels, thin Paper-15% dividers: `Add payment` (plus) → Add sheet, Expense default; `Add income` (arrow-down-left) → Add sheet with the Income segment selected; `Autopay` (repeat) → Autopay tab. Press dims to .6 alpha + `select` haptic.
5. 12dp → **Day-by-day card** (`SurfaceCard`, pad 15/18/13): `cardhead`: `Day by day` cardTitle 15sp SemiBold left; `The month ›` Link 13.5sp SemiBold Ink (chevron 15dp) right. 11dp → ChartWell (Wash r14, pad 10/12/8) with compact `DailyColumns` (56dp plot, 5dp bars, avg dashed line + `avg ₹729` tag, foot labels 1/8/15/22/29, today Clay, future/zero ticks). Whole card is one button (`Role.Button`, pressed dim .56 via `tap`, `select` haptic) → The Month for the displayed month; contentDescription summary ("Daily spending for December 2026. Total ₹12,400. Average ₹729 a day. Today ₹1,799. Double-tap to open The Month."). No per-bar selection on Home.
6. 15dp → **Again row**: left label `AGAIN` with 14dp repeat icon (labelSmall 10sp, Ink; gap 5dp; flex none) then a horizontally scrolling row of small chips (32dp, Paper + Line border, `+` in Muted, 12.5sp Medium label, e.g., `+ Zomato · ₹800`, `+ Swiggy · ₹320`, `+ Uber · ₹180`) that runs off the right content edge (negative right margin + right padding 20dp) and scrolls. Chips come from the existing "Again" logic (last/top repeat candidates) — keep the data rule as today; tapping opens Add payment prefilled with that payment (existing repeat behaviour), with `select` haptic. If there are no repeat candidates, hide the whole Again row (do not leave a lonely label).
7. 22dp after previous content → `SectionHeader` **Upcoming** + muted Link `Autopay ›` at right. 10dp → `ListCard` with the next **two upcoming expense plans** only (existing rule: not income, not paused; next two by due date): each row 40dp tile (plan initial), rowTitle plan name, meta `₹199 · due in 2 days` (amount metaStrong Ink tabular; words Muted, or ClayInk Medium when due within 2 days / overdue copy from existing formatting), trailing `InlinePill` Ink `Mark paid` (30dp, 12sp SemiBold Paper) → existing `MarkPaidSheet`. Rows are not otherwise clickable (pill is the action; keep tap target 48dp around pill). If no upcoming expense plans: hide section head and card entirely (as today).
8. `SectionHeader` **Today** + right `Meta` `3 payments · ₹1,799` (tabular). 10dp → `ListCard` of today's payments in the existing display order (most recent first): each row `MonogramTile` (first letter of merchant/fallback), rowTitle merchant, meta `Category · time` (`Food · 8:42 PM`), trailing `RowAmount` (`₹320`). Row tap → Receipt (existing). If there are no payments today but the month has expenses, show the Today section with a single 56dp Paper row: `Nothing today.` in 14.5sp Muted on the left and `+ Add payment` Ink Link on the right (48dp target). When the month has no expenses at all, the zero state replaces the whole analytics/list stack.
9. 18dp → BottomBar (active Home).
10. Scroll bottom padding 18dp before the bar (bar is part of the layout, not overlaying the last row).

**First-run / zero state (no expenses in the current month):** Home keeps the header row. Instead of the hero card, rail, chart, Again, Upcoming and Today, show a centered `EmptyState` directly on Linen (~40dp below the header): Quiet ledger mark (126×78), 18dp, title 28sp/34 SemiBold Ink — **"A quiet start."** for first-run (empty ledger) or **"A quiet month."** when the ledger has data but no expenses this month — 8dp, body 14.5sp/22 Muted centered max 280dp (first-run: "Add your first payment and the month begins to take shape."; quiet month: "Once you add a payment, the month takes shape here — day by day, category by category."), 18dp, `QuickActionRail` (Add payment / Add income / Autopay), 18dp, Ink Link `+ Add your first payment` (first-run) or `+ Add a payment` (quiet month). If it is a quiet month and upcoming expense plans exist, render the `Upcoming` section below the link so obligations stay visible; hide the chart, Again and Today. First-run never shows Upcoming or Today because there is no data.
   - Ledger empty (no transactions at all, fresh Start over): "A quiet start." + "Add your first payment and the month begins to take shape." + rail + `+ Add your first payment`.
   - Ledger has data but no expenses this month: same mark + title **"A quiet month."** + "Once you add a payment, the month takes shape here — day by day, category by category." (existing zero line) + rail + `+ Add a payment`.
   - Future/other months are not reachable on Home (Home always shows the current month).
   - `Add payment` always opens the Add sheet in Expense mode; adding logs against today. An income-only month still shows the quiet-month state for spending (the hero card is not shown).

**Interactions & behaviours kept:** hero count-to-total once when Home first appears (400ms, respects reduced motion); tab reselect scrolls to top; tapping `The month ›`, chart card, or Today row navigates; `Mark paid` → Mark paid sheet (existing confirm + Undo/snackbar); Add sheet Save → success snackbar with Undo; budgets edit via The Month/Settings (Home budget block is not a control); `LocalToday` rollover still updates "today" as the date crosses midnight on resume.

**Removed from v2:** wordmark serif mix, dateline, masthead double rule, ink rule before Upcoming, caps `AGAIN` text-only label (now icon + labelSmall), italic delta caption, text `The month ›` serif link, `+ Add a payment` italic zero link, lozenge ornament.

---

## 2. Activity (tab · board 06)

**Job:** find any payment across months, filter it, search it, open it; and review a month's logbook day by day.

**Layout (top → bottom):**

1. Status inset, 6dp, padding 20dp.
2. **PageHeader:** `Activity` 30sp/36 SemiBold −3% Ink left; 40dp Paper circle `IconButton` (18dp Search icon, contentDescription "Search payments") right.
3. 12dp → **Month row:** `MonthPickerPill` (`December 2026` 14sp SemiBold Ink + 15dp ChevronDown Muted; 38dp pill Paper/Line border/r999; 48dp target; opens Jump-to-month sheet) on the left; `StepArrows` (36dp Paper circles, chevron-left enabled, chevron-right disabled on the current month) on the right. Step arrows change the displayed month (past months always enabled going back; next disabled at current month). Picker lists the current month + months that have payments, with totals/counts, Clay dot for current, selected row marked; clearing day filter on pick (existing Jump-to-month behaviour).
4. 14dp → **Summary row:** left `₹12,400` (20sp/25 SemiBold −2.5% Ink tabular) + 6dp + `spent` (12.5sp Muted); right `24 payments` (12.5sp Muted tabular). Figures follow the active filter with the existing summary logic: All → spent total + all-payments count; Expense → expense total + expense count; Income → income total + income count with the verb `received` (e.g., `₹5,00,000 received`, `2 payments`). Only typography and layout change.
5. 13dp → **SegmentedControl full-width** (40dp Wash track r14, 4dp inset, r10 Ink thumb): `All` (selected default) · `Expense` · `Income`; labels 13sp Medium; 200ms thumb; label colour crossfade; `select` haptic on change. Selecting Expense/Income filters list; summary follows.
6. Optional **Drill-down filter chips** (when navigated from Month/Year by category or day, or when a filter is applied): a horizontally scrolling `ChipPicker` row 14dp below the segment with removable Ink chips (32dp small, Ink fill, Paper label, 12dp close icon on the left, e.g., `Food`), plus a `14 Dec` day chip when both filters exist. Tapping a chip clears that filter (`select` haptic); clearing all returns to the default list. The summary and day groups reflect the active filters (existing logic, restyled).
7. **Day-grouped list:** each day group starts with a `dayhead` row (margin `18dp 0 8dp`): left day name 14.5sp/19 SemiBold Ink (`Today`, `Yesterday`, or weekday name for other days; existing naming logic) + 7dp + muted date 12.5sp (`17 Dec`); right day total 12.5sp SemiBold Ink tabular (`₹1,799`). Below: a `ListCard` (r22, edge ink 4.5%) of that day's payments in existing order: 40dp tile, rowTitle merchant, meta `Category · time` (`Food · 8:42 PM`), trailing RowAmount (`₹320`). Whole row tap → Receipt (pushed). Row press = existing `tap` dim; `select` haptic on open. Standard row 60dp; cards of 1–3 rows as in board 06.
8. Bottom padding 18dp → BottomBar (active Activity). The bar sits in layout flow at the bottom as today (NavHost + bar); list content scrolls above it, not under it.

**Search mode (same screen):** tapping the search icon replaces the header row with a `SearchField` (44dp Wash r14 with 18dp Search icon and text) and a trailing `Cancel` Link (13.5sp SemiBold Ink). The field focuses and the system keyboard opens; the month row, summary and segment hide while searching (search covers all months: merchant, note, category, amount). Typing filters live. Results are grouped by date descending with simple day headers (`17 Dec`, right day total) and the same row cards; a small result-count line (`3 matches`, 12.5sp Muted) sits under the field when there is a query. Before any query is typed, show the hint "Search across all months." (14.5sp Muted) with no mark. `Cancel` or system back closes search and restores the month view with a cleared query (existing behaviour). The field shows a 15dp Clear icon (48dp target) when non-empty. No-results state: Quiet mark + title "No matches." (20sp SemiBold) + body "Try a merchant, a note, a label or an amount." + optional `Clear search` Ink Link, ~34dp top spacing.

**Empty states:**
- Month with no payments at all: after the segment (and chips if any), centered `EmptyState` with Quiet mark (126×78), title "A quiet month." (20sp SemiBold) or existing copy; body "No payments were logged in this month." or future-month copy "When the month arrives, its days will fill in here."; if this is the current month and no filters: Ink link `+ Add a payment`. Contextual empty copy for filters/search is preserved (existing contextual zero copy).
- Filter yields nothing: Quiet mark + "Nothing here with that filter." + body "Try clearing it." + `Clear filter` Ink link.
- Search no results: as above.
- No bottom-bar changes.

**Removed from v2:** pushed caps label + italic dateline (`YOUR MONEY` / italic month in the old header — replaced by the 30sp title, month pill and summary), caps filter pills (replaced by the full-width segment), serif summary and links, hairlines between rows (replaced by a card per day), italic empty lines and the lozenge.

**Board reference:** phone 08 on board 06 shows default All, December 2026, sample data: Today (17 Dec, ₹1,799: Swiggy ₹320, Uber ₹180, Amazon ₹1,299), Yesterday (16 Dec, ₹160 BookMyShow), Tuesday 15 Dec (₹1,340: Zomato ₹800, Royal Tailors ₹540), Monday 14 Dec (₹1,489: Myntra ₹665, Green Trends ₹824).

---

## 3. Add payment sheet (board 06, phone 09)

**Job:** log a payment in two taps (amount → Save) while keeping note-first entry, labels, merchant, date/time, keypad/system keyboard choice, remembered merchants and editing intact.

**Frame:** `LedgerSheet` (Dialog) with scrim Ink 46% and Paper panel, top radius 28dp, handle 36×4dp LineStrong, header row (`Add payment` 20sp/26 SemiBold Ink left; 36dp Wash close circle with 15dp Close icon, contentDescription "Close"), body padding 20dp, bottom padding 22dp + inset. The sheet rises to near-full height for the keypad (content-driven; should fit on a 844dp phone without scrolling at default font scale — if the system keyboard or large font needs space, the body scrolls above the system keyboard).

**Content order (top → bottom, inside the sheet body):**

1. **SegmentedControl** `Expense | Income`, full width, 40dp, 12dp below header; default Expense (or Income when opened from Home's `Add income` / Add income contexts / editing an income). Selection switches labels, keypad save label (`Save payment` / `Save income`), category chip list (income labels), merchant suggestions/remembered logic as today.
2. 13dp → **AmountField** centered: `sheetAmount` 46sp/48 SemiBold −4% Ink (`₹320`; rupee 60%/500/72%), 2dp × 36dp Clay caret after digits; zero state `₹0` in Muted. Digits/animation not decorative; no underline, no box. Tapping the amount or caret toggles system number-keyboard editing (keypad hidden, system keyboard shown in its place, rest of the sheet fixed); tapping Done/IME action or the note/merchant field returns to block keypad mode when appropriate (existing editor state machine; keep `PaymentEditor` semantics).
3. 11dp → **NoteChip** centered (38dp r12 Wash, padding 0 14dp, 14dp edit icon Muted, 13.5sp Medium Ink): shows the note (`Dinner with Riya`) or placeholder `+ Add a note` in Muted when empty. Tapping opens the note editor (existing: chip becomes an inline focused input / NoteSheet flow; while editing the note the system keyboard appears in place of the block keypad); committing an empty note keeps placeholder; note-first order directly under the amount is preserved. No label above the note chip.
4. 14dp → **ChipPicker** row for labels (horizontally scrolling; 8dp gaps; 32dp small chips; selected Ink fill Paper label, others Paper + Line border; 14dp padding, run off right edge): Food (selected in board), Transport, Bills, Shopping, Fun, Health, … (all expense labels in user order; income labels when Income). Preselected by the remembered rule/guess as today; tapping selects with `select` haptic; single-select.
5. 13dp → **Meta row:** two equal `MetaField`s in a grid (`1fr 1fr`, gap 10dp, height 50dp r14 Wash):
   - Left `PAID TO` (8.5sp Mono 500 caps Muted) over value `Swiggy` (13.5sp Medium Ink) with 13dp Muted ChevronDown after; tap opens the merchant editor (existing inline editing / remembered suggestions strip; while editing a merchant, the suggestions strip of remembered merchants appears below the row as 32dp chips; selecting one fills and closes). Placeholder when empty: `Add merchant` in Muted (13.5sp Medium). Do **not** render an empty label value in Ink.
   - Right `WHEN` over value `Today, 8:42 PM`; tap opens existing `WhenPickerSheet` (restyled); value formatting stays existing (Today/Yesterday/date + time).
6. 7dp → **RememberedCaption** row (reserved 15dp height, never collapses): 5dp Ink dot + 11.5sp Muted text `Remembered · Swiggy is saved as Food` when a rule exists, or the existing alternate caption when merchant is new/edited; if nothing to say, keep the slot empty (reserve space to avoid keypad jump). Plain Plex, no italics.
7. 7dp → **Keypad** (hidden when editing via system keyboard): 3×4 hairline grid on Paper, 48–49dp rows, digits 24sp Medium Ink tabular, decimal `.`, backspace 22dp icon; hairline dividers as specified in [03-components.md](03-components.md) §4.5; no key boxes; press .96 + `key` haptic; long-press backspace clears the amount (`settle` haptic). Keypad extends horizontally within the 20dp body padding (`margin 0 -6dp` allowed for hairline bleed in board; in app keep hairlines inside body bounds).
8. 6–10dp → **PrimaryButton** `Save payment` (or `Save income`), 52–54dp, Ink r16, full width; disabled state when amount is zero/invalid (Ink 12% fill, Muted label; no press). On tap: existing validation/save (`MainViewModel` mutation), sheet closes, snackbar "Payment saved" with Undo, haptics `confirm`; duplicate/quick-save protections as existing. The primary sits at the bottom of the scroll content (not a floating footer overlapping the keypad) with 22dp bottom padding below.

**Edit mode:** Same sheet chrome with title `Edit payment` (20sp), fields prefilled; label chips reflect current category; primary `Save changes`; no delete inside this sheet (delete lives on Receipt with confirm + Undo, and in Trash); remembered caption logic still reserved. When launched from a receipt's "Edit payment", same layout; closing returns to Receipt updated.

**Other contexts:** Tapping a repeat chip (`Again`), notification action (opens Add payment), Quick Settings tile, shortcut `Add payment` → same sheet. `Mark paid` is its own `MarkPaidSheet` (see §7), not this sheet.

**Board reference:** phone 09 shows keypad mode: Expense selected, `₹320` with caret, note chip `Dinner with Riya`, Food selected, `PAID TO Swiggy`, `WHEN Today, 8:42 PM`, caption `Remembered · Swiggy is saved as Food`, keypad 1–9/./0/⌫, `Save payment`.

**Removed from v2:** 62sp serif amount, accent serif caret, 26sp sans keypad digits on boxed keys (now 24sp Medium hairline keypad), dotted-underline merchant/when editors, caps `SAVE PAYMENT`, italic "remembered" caption, serif section flourishes; segment stays but restyled.

---

## 4. The Month (pushed · board 01, phone 02; analytics board 02)

**Job:** explain the month: how much was spent, whether it is on pace, which days and categories drove it, what is committed, and who was paid. Every block is tappable to drill in.

**Top bar:** `PushedTopBar` with back circle (chevron-left, "Back"), title `December` 22sp SemiBold, trailing `StepArrows` (prev enabled, next disabled on current month; for past months both enabled up to the current month; future months never visited via arrows). `tick` haptic; contentDescriptions "Previous month"/"Next month". Month/year change reloads the report, clears chart selections, and plays chart entrance once.

**Hero block (on Linen, padding 20dp, 14dp below top bar):**
- `SPENT IN DECEMBER` (11sp SemiBold caps Muted; "PLANNED FOR {MONTH}" for future months) left; no right meta.
- 7dp → `AnimatedHeroAmount` 52sp/54 SemiBold (`₹12,400`), rupee 60/500/72%.
- 8dp → delta row: 14dp arrow + percent 13sp SemiBold + words 13sp Muted (`↘ 8% less than November`; unfavourable ClayInk). Omitted when no comparison.
- 6–8dp → Received line, only when income exists this month: `Received` (13sp Muted) + 16sp Medium tabular amount + ` this month` (13.5 Muted) — e.g., "Received ₹5,000 this month"; kept single-line with tabular amount.

**Pace card (Paper r22, margin `15dp 20dp 0`, padding 15dp 18dp):** shown when a monthly budget is set; otherwise the no-budget projection caption appears on Linen (13sp Muted with amount Ink SemiBold: "At this pace, about ₹22,600 by 31 December.") after the hero if total > 0, with no card. With budget:
- Header row: `MONTHLY BUDGET` labelSmall 10sp SemiBold caps Muted left; `₹15,000` Mono 10.5 Muted tabular right.
- 12dp → 10dp `PaceMeter` track (`Track`, Ink fill clamped, Clay fill when over; width 82.7% for ₹12,400/₹15,000) with the pace tick at `elapsedDays/dayCount` (17/31 = 54.8%; 2×16dp InkSoft bar with 1.5dp Paper halo, 4dp above/below) only for the current month. For past months: no tick.
- 11dp → row: left `₹2,600 left` 13sp SemiBold Ink tabular (over: `₹7,600 over` ClayInk SemiBold); right `83% used` Mono 10.5 Muted. (Past months same actual figures; no projection line.)
- 7dp → projection sentence (current month only, when total > 0): 13sp/19 Muted: `At this pace, about ` + `₹22,600` (SemiBold Ink tabular) + ` by 31 December — ` + `₹7,600 over budget` (SemiBold ClayInk) + `.`; under budget → `₹2,400 under budget` SemiBold Ink; exactly on budget → `right on budget` SemiBold Ink. If total == 0: show only the header/meter/label row (`₹15,000 left of ₹15,000`, `0% used`) and no projection. The whole card is a button that opens the overall Budget sheet (pressed dim .56, `select` haptic, contentDescription "Edit monthly budget"); the projection is visually a caption inside that tappable card (same as today's tappable budget block).
- Future months: never rendered (zero state).
- The tick and projection are based on `report.elapsedDays`, `report.dayCount`, `report.projectedTotalPaise`; do not show the tick for past months.

**Day-by-day card (Paper r22, margin `12dp 20dp 0`, padding 15dp 18dp 13dp):** only when `report.hasExpenses` (else zero state below).
- `cardhead` (14dp bottom margin, 11dp in board): `Day by day` cardTitle 15sp SemiBold left; small `SegmentedControl` `Columns | Calendar` (30dp height, 158dp wide, 3dp inset, r10/r8) right. Default `Columns`.
- `ChartWell` (Wash r14, padding 12/12/8): **large DailyColumns** (plot 104dp, 6dp bars, average dashed line + `avg ₹729` tag, foot labels 1/8/15/22/29, today Clay; 104dp in Columns view) **or** **SpendCalendar** (weekday header + 7-column grid of 36dp-high rounded cells, 5dp gaps, fills L0–L4, today inset Ink ring, future dashed cells, compact Less–More legend under the grid on phones; full legend/summaries as in [04-analytics.md](04-analytics.md) §4.2). Switching the segment replaces the well content (content crossfade 180ms) and clears any selection; no extra card or page length.
- `ChartFoot` (min height 28dp, 4dp top margin): default helper left 11.5sp Muted `Tap a day to inspect` with no right item. When a day is selected: left `Open 14 Dec ›` Link 13.5sp SemiBold Ink, right `Clear` 12.5sp Medium Muted (both 48dp targets). First tap on a column/cell selects + shows the tooltip; a second tap on the selected item or `Open 14 Dec ›` opens Activity filtered to that day; `Clear` clears selection. Tapping outside the plot (e.g., the card header strip) also clears; changing month or switching Columns/Calendar clears. (Tooltips, dim opacity, colours, hit-testing and animations: [04-analytics.md](04-analytics.md).)
- The Day-by-day card itself is **not** a button; interactions live on the columns/cells and the footer links.

**Where-it-went card (Paper r22, margin `12dp 20dp 0`, padding 15dp 18dp 17dp):** only when expenses exist.
- `cardhead` (14dp): `Where it went` cardTitle left; right meta 12.5sp Muted = `{report.shares.size} categories` (singular "1 category"). If more than six categories exist, the donut merges the tail into a final "Other + n" legend entry (Oat); the right meta still reports the source count (e.g., `7 categories`).
- **DonutBreakdown** centered (152dp, r60, 16dp stroke, 3dp gaps, starts 12 o'clock, colors by rank Ink→Clay→Graphite→Sand→Taupe→Oat) with center total `₹12,400` 17sp SemiBold + `24 payments` 11sp Muted; 16dp gap; **two-column legend grid** (column gap 16, row gap 12): each cell top row dot 8dp + name 13.5sp/18 Medium + amount 13.5sp/18 SemiBold tabular right; second row indented 15dp meta 11.5sp/15 Muted `39% · 10 payments`; optional third row budget caption: if category budget set, existing budget state text (`Within budget` Muted, or `₹X over budget` ClayInk Medium, or budget left copy) rendered 11.5sp/15 with its own ≥48dp target that opens that category's Budget sheet. Legend row top area (dot+name+amount+meta) taps → Activity filtered by that category for the month (`select` haptic). Donut segment taps select/isolate the segment (others fade 32%, centre shows name/percent/amount/count, 180ms crossfade, `tick` haptic; tap same/centre clears); legend remains the drill-down path. `cardhead` links: none.
- If the user has >6 categories, use merged "Other" tail (Oat; label `Other` or `Other + n`; totals/counts merged) as specified in 04 §4.4. One category → full Ink ring with one legend cell.

**StatStrip card (Paper r22, margin `12dp 20dp 0`, padding 14dp 6dp 13dp):**
- Three equal columns, vertical 1dp Line dividers (`stretch`, 0dp top/bottom inset; 10–12dp cell padding), each: label 12sp/16 Medium Muted sentence case (`Daily average`, `No-spend days`, `Heaviest day`), 4dp, value 19sp/25 SemiBold −2.5% Ink tabular: `₹729`; `2` + `of 17` (11.5sp Muted, baseline, 4dp gap); `₹1,904` + `5 Dec` (11.5sp Muted, 5dp gap). When no value, `—`. Values from `avgPerElapsedDayPaise`, `noSpendDays`, `elapsedDays`, `heaviest` (day + month short). Non-interactive.

**Committed & everyday card (Paper r22, margin `12dp 20dp 0`, padding 15dp 18dp 17dp):** only when `report.hasCommitted` (none in the sample ledger, since sample payments are manual; appears once autopay-linked payments exist).
- `cardhead`: `Committed & everyday` cardTitle left + `{percent}% committed` meta right. 14dp → `SplitBar` (12dp Ink/Clay capsules, 3dp gap) → 12dp → two legend columns: caption dot+label (`Autopay` / `Everyday`), 3dp, value 16sp/21 SemiBold Ink tabular (`₹76,850` / `₹1,49,180`), 2dp, cap 11.5sp Muted `34% · 28 payments` / `66% · 92 payments` (count suffix included only if counts are implemented in the report). Hidden when committed == 0. Non-interactive.

**Who-you-paid card (Paper r22, margin `12dp 20dp 0`, padding 15dp 18dp 17dp):** only when `topMerchants.isNotEmpty()` (with expenses there is at least one).
- `cardhead`: `Who you paid` cardTitle left + right meta `Top 4` when there are 4 rows, otherwise `{n} merchants` (n ≥ 1).
- 13dp gap → 4 `RankedCapsuleRow`s: top row name 14.5sp/19 Medium Ink (flex, ellipsis) + meta `5×` Mono 10 Muted + amount 14.5sp/19 SemiBold tabular right; 7dp → 8dp track (Track) with 8dp Ink capsule fill (width relative to top merchant; top = 100%); 13dp between rows. All Ink fills (no Clay highlight); rows non-interactive; entrance grow 460ms stagger 45ms; counts from MonthMath merchant aggregation (move to pure helper). Ranked relative to top row, not total share.

**Bottom link:** centered `View the whole year ›` Ink Link 13.5sp SemiBold, 16dp top margin, 48dp target → The Year (current year). Then `safebar` 22dp with gesture pill.

**Zero state (no expenses in the displayed month):** keep the hero block (label `SPENT IN {MONTH}` or `PLANNED FOR {MONTH}`, `₹0` in Muted, received line only when income exists; no delta, pace card or projection). Do not render any analytics cards. Show the centered `EmptyState`: Quiet mark 126×78, 20dp, title 28sp/34 SemiBold Ink (`A quiet month.` for past/current; `Nothing planned yet.` for a future month), 8dp, existing contextual body copy 14.5sp/22 Muted (past: "No payments were logged in this month."; current: "Once you add a payment, the month takes shape here — day by day, category by category."; future: "When the month arrives, its days will fill in here."), 18dp, Ink Link `+ Add a payment` only for the current month, 16dp, `View the whole year ›` Link. End with the safebar.

**Order of analytics cards:** Hero/pace → Day-by-day → Where it went → StatStrip → Committed & everyday (if any) → Who you paid → View whole year. (This is the order on board 01 minus the hidden committed card; committed sits between stats and merchants as in current Month, replacing its old 2dp block.)

**Removed from v2:** pushed caps+italic meta row (`THE MONTH` / `December 2026`), serif hero/amount, italic delta and Received copy (Received line becomes a plain sentence with tabular amount), `BudgetMeter` 2dp line + italic projection caption (now Pace card + sentence), `MonthPulse` 5dp hairline bars (now large DailyColumns 104dp + Calendar toggle in card), category share rows with 2dp bars (now donut + legend grid), hairline-topped `StatsRow` (now StatStrip card), 2dp committed line (now SplitBar card), thin merchant bars (now capsule rows), serif `Who you paid` link etc.

---

## 5. The Year (pushed · board 02)

**Job:** answer "how did this year go?" — total and year-over-year, month-by-month shape, money in vs out and savings target, category mix, six headline figures, committed vs everyday, and top merchants.

**Top bar:** `PushedTopBar`: back circle, title `2026` 22sp SemiBold, trailing `StepArrows` (prev enabled, next disabled on current year; future years never visited via arrows). Year change reloads and clears selection.

**Hero block (on Linen, 14dp below top bar):**
- `SPENT IN 2026` (11sp caps SemiBold Muted).
- 7dp → `AnimatedHeroAmount` 52sp/54 SemiBold (`₹2,26,030`; for huge totals auto-shrinks as per 02 §2.4).
- 8dp → delta row with arrow + percent + `more than 2025` (or `less than`); spend-up = ClayInk arrow/percent + words Muted; spend-down = Ink. Omitted if no prior-year total.
- 7dp → budget caption when `monthlyBudgetPaise > 0` and `monthsWithinBudget != null`: 12.5sp Muted tabular `₹20,000 monthly budget · within it in 7 of 12 months` (exact existing logic/copy; e.g., "within it every month"). If no budget, omit.

**MonthColumns card (Paper r22, margin `15dp 20dp 0`, padding 15dp 18dp 13dp):** only when `report.hasExpenses`.
- `cardhead`: `Month by month` cardTitle left; `avg ₹18,836` Mono 10.5 Muted right.
- `ChartWell` (Wash r14, padding 12/10) with **MonthColumns** plot: 12 columns, 112dp height, 14dp bars radius 6, Ink for elapsed months, Clay for the current month, `BarFuture` ticks for future months (current year) or `BarZero` ticks for zero-spend elapsed months, dashed AvgLine at `avg/max` with `avg ₹18,836` tag (same rules as 04 §4.3), foot initials `J F M A M J J A S O N D` in Mono 9.5 (current = Ink 600, others Muted, future = Faint).
- `chart-foot` (10dp top margin, min 28dp): default helper left `Tap a month to inspect` 11.5sp Muted; when selected: left `Open September ›` Link Ink 13.5sp SemiBold, right `Clear` 12.5sp Medium Muted. First tap selects + tooltip (`<small>SEP 2026</small>₹23,280 · 14 payments`), others dim to 28% (current month Clay stays Clay if selected; dims if not); second tap on selected bar or `Open September ›` opens The Month for that month; `Clear`/outside/arrow clears. Future months are not tappable. Full spec in 04 §4.3. Tooltip must render above the well (no clipping).
- No separate "Month by month" list (removed); month counts/amounts are in tooltip + spoken summary.

**Money in and out card (Paper r22, margin `12dp 20dp 0`, padding 15dp 18dp 16dp):** only when `report.hasIncome`.
- `cardhead`: `Money in and out` cardTitle left; right Mono 10.5 Ink `58% kept` (or ClayInk 12.5 SemiBold `Over income` when kept < 0; see 04 §4.7).
- Three-column stat row (gap 8dp): `RECEIVED` label 10sp caps Muted / 5dp / value 16sp/21 SemiBold −2.5% Ink tabular (`₹5,40,000`); `SPENT` (`₹2,26,030`); `KEPT` (`₹3,13,970`, or `−₹12,340` ClayInk when negative). Auto-shrink to 0.8× if needed.
- 14dp → **AllocationBar** 12dp with 3dp gaps, pill segments: Kept Ink + Spent Clay, flex by amounts of income; when kept < 0, a single full-width Clay capsule.
- 8dp → legend row (only when kept ≥ 0): left dot Ink + `Kept 58%` cap 11.5 Muted, right `Spent 42%` + dot Clay cap; when kept < 0 omit this row.
- 6dp → caption 12.5sp/18 Muted (ClayInk Medium when kept < 0): kept ≥ 0 → `Of every ₹100 that came in, ₹58 stayed.`; kept < 0 → `Spending ran ₹12,340 past income this year.`
- Savings target block (only when `savingsTargetPaise > 0`): 14dp horizontal `Line` divider (right margin 22dp per board; simple inset 0) → 12dp → label row: left 12.5sp Muted `Savings target · ` + Ink SemiBold + tabular `₹4,80,000`; right Mono 10.5 Ink `65%`; 9dp → 8dp `TargetMeter` track + Ink fill width `(kept/target).coerceIn(0,1)` (65% for ₹3,13,970/₹4,80,000 → 65.4% fill, label 65%); 6dp → caption 12.5sp/18 Muted: kept ≥ 0 → `Kept ₹3,13,970 of your ₹4,80,000 target so far.` (amount in Ink Medium tabular, target tabular); kept < 0 → `No savings counted toward your ₹4,80,000 target yet.` in ClayInk.
- Values from board 02 are illustrative full-year data (not the sample ledger). Full behaviors in 04 §4.7.

**Where it went card (Paper r22, margin `12dp 20dp 0`, padding 15dp 18dp 17dp):**
- `cardhead`: `Where it went` cardTitle left; right meta `6 categories` (report.shares.size; singular handled; if merged, source count and legend merged label).
- 14dp gap → **ShareRibbon** (14dp height pill segments, 3dp gaps, flex by amounts, colours Ink, Clay, Graphite, Sand, Taupe, Oat, max 6 segments with merged tail) → 16dp → two-column legend grid (column gap 16, row gap 12): dot 8dp, name 13.5sp/18 Medium, amount 13.5sp/18 SemiBold tabular right; second row meta 11.5sp/15 Muted indented 15dp `32% of the year`. Six items fill 3 rows. Non-interactive; no budget captions on the Year ribbon.

**"The year in numbers" StatGrid:**
- `SectionHeader` (margin `18dp 20dp 10dp`): `The year in numbers` 17sp SemiBold left; right meta `6 figures`.
- Paper card (`margin 0 20dp`, r22, edge ink 4.5%, no padding): 2 columns × 3 rows grid with 1dp Line internal borders (odd cells right border, rows 2–3 top border). Each cell padding `12dp 16dp 11dp`: label 12sp/16 Medium Muted (`Heaviest month`, `Busiest month`, `Monthly average`, `Largest payment`, `Top category`, `Top merchant`); 3dp → value 16sp/21 SemiBold −2% Ink (`September`, `June`, `₹18,836`, `₹8,999`, `Food`, `Zomato`; single line ellipsis; use the empty-merchant fallback as today); 1dp → detail 11.5sp/15 Muted (`₹23,280`, `14 payments`, `over 12 months`, `Amazon · 3 Oct`, `₹72,330 · 32%`, `₹18,240 · 23×`). Values from `heaviestMonth`, `busiestMonth`, `avgPerMonthPaise`, `elapsedMonths`, `largestTxn*`, `shares.first()`, `merchants.first()`. Non-interactive.

**Committed & everyday card (margin `12dp 20dp 0`):** only when `report.hasCommitted`; same `SplitBar` card as Month (cardhead + 12dp Ink/Clay split + legend with amounts, shares, counts optional). It sits below the numbers grid, as the board 02 SplitBar panel notes ("The Year places it below the six numbers").

**Who you paid card:** only when `report.merchants.isNotEmpty()` (i.e., the year has expenses); cardhead `Who you paid` + `Top 4` (when 4 rows; otherwise `{n} merchants`); 4 `RankedCapsuleRow`s from `report.merchants.take(4)` (name, `count×`, amount, bar relative to the top merchant), entrance grow 460ms with 45ms stagger; non-interactive.

**Final order on The Year:** Hero → MonthColumns → Money in and out (when income) → Where it went → The year in numbers → Committed & everyday (when committed > 0) → Who you paid → 22dp safe area. The phone illustration on board 02 shows through "The year in numbers"; Committed & everyday and Who you paid continue below it using the same cards shown in the kit and on The Month.

**Other states:**
- No expenses in the year: hero `₹0` + label (`SPENT IN {YEAR}`), no delta/budget caption; centered zero `EmptyState`: Quiet mark + title 28sp (`A quiet year.` for past/current; `Nothing planned yet.` for future) + body existing copy + safebar; no charts/cards.
- Future year via arrows is not reachable (next arrow disabled at current year; StepArrows disable future), so zero state mainly applies to past empty years; keep logic existing.
- Year with income but no expenses: zero state hides income card too (existing `if (!report.hasExpenses) return` block), keep.
- Selected month cleared on year change; tooltip clipping handled as 04.

**Removed from v2:** caps+italic top row, serif hero, italic delta, italic budget caption (now plain 12.5 Muted), `YearPulse` 66dp hairline bars (now MonthColumns 112dp card with tooltip), month rows list (removed; chart replaces), 4dp `MoneyInOut` bar (now allocation bar + target meter in card), 2dp category share rows (now ShareRibbon + legend), hairline six-stat table (now 2×3 Paper grid card), 2dp committed line, thin merchant bars, serif links.

---

## 6. Receipt (pushed · board 07, phone 11)

**Job:** a clear record of one payment with ways to fix its label/note, edit, duplicate, repeat or delete.

**Layout:**
1. `PushedTopBar`: 40dp back circle, title `Receipt` 22sp SemiBold; trailing 36dp Paper `IconButton` with 17dp Edit icon (contentDescription "Edit payment"; same action as the primary Edit button — optional redundancy, matches board; if duplicated, both route to EditPaymentSheet).
2. 12dp → **TicketCard** (Paper r24, margin 0 20dp, no shadow): top centered: 50dp tile (r16, Wash, 19sp SemiBold initial, e.g., `Z`); 9dp; title 19sp/25 SemiBold −1.5% Ink (merchant for expenses, or the existing "Received from …" wording for income, matching what the screen shows today); 2dp; meta 12.5sp Muted `Today, 1:30 PM · Food`; 10dp; amount 46sp/48 SemiBold −4% tabular Ink (`receiptAmount`, rupee 60/500/72). Income receipts use the same geometry and Ink amount (no green); only wording differs.
3. **Fold** 20dp: dashed 1.5dp LineStrong line 14dp inset + two 22dp Linen circles cut into the left/right edges (radii 50%).
4. **Label block** inside ticket bottom (padding `2dp 18dp 16dp`): row `LABEL` labelSmall 10sp SemiBold caps Muted left; `Just this once` 11.5sp Muted right; 8dp → horizontally scrolling label chips (32dp small; selected = current category Ink fill Paper label, unselected Paper + Line border; the default selected category is the payment's current category). Tapping another label recategorises this payment only (existing "just this once" behaviour via the repository; show the existing Undo snackbar if the current flow does; the receipt stays open). 10dp → rule caption row (min 28dp, wraps if needed): left 11.5sp/15 Muted `Always use Food for Zomato?` (current category and merchant names); right `Always` Link 12.5sp SemiBold Ink (48dp target) → existing teach-rule behaviour (saves the MerchantRule, updates the remembered caption and shows the existing Undo snackbar). If a rule already points to this category, show the quiet Remembered caption instead of the question + Always. Income labels keep the existing income rule behaviour.
5. 12dp → **Details ListCard** (Paper r22, edge ink 4.5%, margin 0 20dp): `DetailRow`s (40dp min, padding 9×16, dividers inset 16): `Date` / `17 December 2026`; `Time` / `1:30 PM`; `Note` / the note text or `—` (the row is tappable only if the current build opens the note editor from it; if so it opens `EditNoteSheet` with contentDescription "Edit note"); `Source` / `Added by hand` (manual) or `Imported from CSV` (CSV), or the existing source wording; for autopay-linked payments, add a `Plan` row whose value is the Ink SemiBold link `Netflix plan ›` (48dp target) opening the plan sheet. Keep the existing data mapping and sentence-case labels; no extra duplicate Payment/Expense row.
6. 15dp → **PrimaryButton** `Edit payment` (52–54dp, Ink r16, full width in 20dp padding) → opens EditPaymentSheet (title "Edit payment", primary "Save changes").
7. 14dp → centered row of three `Link`s, gap 22dp (min height 48dp): `Again` Ink → opens AddPaymentSheet prefilled from this payment with the date/time set to now (existing behaviour); `Duplicate` Ink → existing Duplicate behaviour (copy the payment for now; follow `MainViewModel` and its snackbar Undo); `Delete` ClayInk → opens ConfirmDialog "Delete this payment?" with body `Swiggy · ₹320 · Today. You can undo this for a few seconds after it goes.` and actions Cancel (Secondary small) + Delete (Danger small, ClayInk fill) → soft-delete + snackbar "Payment deleted" with Undo (existing).
8. 18dp + `safebar` 22dp. No bottom bar.

**States:** income receipts (label chips = income categories; "Received from" wording per existing); autopay-linked receipts include the Plan link; deleted/unavailable payment route pops back (existing); large amounts auto-shrink; long merchant names wrap to 2 lines centered in ticket top; long notes ellipsize in the detail row with full text on Note edit sheet. Ticket fold notches must be Linen even if the Receipt is opened from a sheet context (it only lives on Linen).

**Removed from v2:** pushed caps+italic top row, serif merchant/amount/note, italic recategorise caption, dashed fold hairline (now real ticket fold with notches), key-value hairline rows (now card), serif `Edit payment`/Again/Duplicate/Delete styling, `Netflix plan ›` serif italic link (now Ink SemiBold sans link).

---

## 7. Autopay (tab · board 07, phone 10)

**Job:** see what recurring commitments cost per month on average, what's due, and manage plans (pause, skip, resume, delete, mark paid/received, add expense/income).

**Layout (top → bottom):**
1. Status inset, 6dp, padding 20dp.
2. **PageHeader:** `Autopay` 30sp/36 SemiBold left; 40dp `IconButton` Wash variant with 19dp Plus icon (contentDescription "Add an autopay") right → opens AutopaySheet defaulting to Expense.
3. 15dp → **Overview HeroCard** (Paper r22, pad 17/18/16): top row: `A MONTH ON AVERAGE` label 11sp SemiBold caps Muted left (the existing monthly-equivalent caption, uppercased per the label token); right `Badge Soft` 26dp, 11sp SemiBold caps ClayInk on ClaySoft, computed from the next-due active expense plan: `NEXT · IN 2 DAYS`, `NEXT · TODAY`, `NEXT · TOMORROW`; hidden when there are no active expense plans. 10dp → amount 44sp/46 SemiBold −4% Ink with rupee 60/500/72% (`₹817`): the monthly-equivalent outgoings of active recurring **expense** plans (existing calculation; paused/done/income plans excluded, and the paused clause is omitted when zero). 8dp → meta 12.5sp Muted `Across 3 active plans · 1 paused` (existing counts; `Across 3 active plans` when none paused).
4. 20dp → `SectionHeader` **Active** + meta `3 plans` (only when active expense plans exist). 10dp → `ListCard` of active expense plans (existing order):
   - Row (64–72dp; padding 10–11×14): 40dp tile (plan initial, Wash, Ink even when due soon — state lives in the meta text and pill), rowTitle plan name, meta 12.5sp `{Cadence} · {due text}`. Later plans read `Monthly · next 19 Dec` in Muted; plans due within 2 days or overdue use the existing due wording (`Monthly · due in 2 days`, `Monthly · due today`, etc.) with the date phrase in ClayInk Medium. Trailing: normally `RowAmount` (`₹499`); for plans due within 7 days or overdue, a right-aligned column (gap 5dp) with the 15.5sp SemiBold amount over a 26dp Ink `InlinePill` `Mark paid` (11sp SemiBold Paper, padding 0 10dp, 48dp target) that opens the existing `MarkPaidSheet`. Cadence labels for non-monthly/one-time plans keep the existing copy (Once / Quarterly / Yearly / Custom); one-time plans use the existing due copy without a repeating cadence prefix.
   - Row tap (anywhere outside the pill's 48dp target, kept ≥ 8dp away) opens `AutopaySheet` for that plan; pill tap opens `MarkPaidSheet`. Both use `select`/`confirm` haptics as existing.
5. 20dp → `SectionHeader` **Income** + meta `{n} plans` when active income plans exist (existing Income section). Same list layout; rows show amount + `Mark received` pill for due-soon income plans; row tap → AutopaySheet (Income); pill → MarkPaidSheet (received flow). If no income plans, hide section (add income via bottom link).
6. 20dp → `SectionHeader` **Paused** + meta `1 plan` when paused plans exist (existing): `ListCard` rows with Muted initial tile (`Wash` fill, Muted glyph) and Muted rowTitle; meta `Monthly · paused` (or cadence label + paused, existing wording); trailing `InlinePill Ghost` 28dp `Resume` (11.5sp SemiBold Ink, Paper fill Line border; also row tap → AutopaySheet). Resume action handled in AutopaySheet / existing Resume flow (with Undo if existing). No amount shown in the board (board 07 shows only Resume pill); for consistency with hidden totals, paused rows show the Resume pill only (the amount is visible in the plan sheet). If a paused plan is one-time, copy `Paused` stays.
7. 20dp → `SectionHeader` **Done** + meta `{n} completed plans` when completed one-time plans exist (existing Done section; not in the sample): `ListCard` of muted rows — Wash tile with Muted initial, Muted name, meta `Once · completed 17 Dec 2026` in 12.5sp Muted, 17dp Muted chevron at right (no amount; the plan sheet shows the full record). Row tap opens `AutopaySheet` in its completed state, offering only Delete; switching the plan to a repeating cadence and saving revives it (existing behaviour).
8. 17dp → centered row, gap 20dp: `+ Add an autopay` Ink Link 13.5sp SemiBold (opens `AutopaySheet` Expense) and `+ Add income` Ink Link (opens `AutopaySheet` Income); both 48dp targets and always visible. When there are no plans at all, show a centered zero state above this links row: Quiet mark 126×78, 18dp, title 28sp/34 SemiBold Ink `Nothing on autopilot.`, 8dp, body 14.5sp/22 Muted max 280dp "Add a bill, a subscription or a salary and it will show up here when it's due.", 18dp, then the two links.
9. 18dp → BottomBar (active Autopay).

**AutopaySheet (add/edit/manage plan)** — same `LedgerSheet` frame (Paper, r28, handle, title 20sp, Wash close circle; body scrolls above keyboard when editing text/amount). Order and content (existing behaviour + new chrome):
- **Title:** `Add an autopay`, `Add income`, or `Edit plan` (20sp, sheet title).
- **Type segment:** `SegmentedControl` `Expense | Income` at the top for Add sheets (defaults to the entry point: header plus → Expense, `+ Add income` → Income). In Edit mode the segment is hidden and the plan's type is fixed (title `Edit plan`).
- 12dp → **Plan name:** label `NAME` (11sp caps Muted) above a 52dp Wash r14 `TextField` (placeholder `Netflix`, value 14.5sp Medium). Empty name on save shows the Clay border + helper "Give this plan a name." in ClayInk.
- 12dp → **Amount:** label `AMOUNT` above a 52dp Wash r14 field with a fixed 15sp Medium Muted `₹` prefix and an 18sp SemiBold tabular value (numeric keyboard). Zero/invalid shows the Clay border + helper "Add an amount." in ClayInk. (The 46sp hero amount + keypad treatment is reserved for the Add payment sheet.)
- 12dp → **Category** `ChipPicker` (label above `LABEL` optional; horizontal 32dp chips, selected Ink; expense or income labels; single select; built from labels).
- 14dp → **Repeats** label 11sp caps Muted + 8dp + `ChipPicker` `Once · Monthly · Quarterly · Yearly · Custom` (32dp chips, selected Ink; existing cadence logic; `Custom` reveals a 2–36 month stepper below: label `Every {n} months` with 36dp Paper circular step arrows and value 13.5 SemiBold tabular; min 2 max 36; existing `intervalMonths` mapping; `Once` hides the renewal-day stepper). Chips could wrap 2 rows in sheet if width requires (5 chips × ~62 + gaps > 350) → allow horizontal scroll or wrap; spec: wrap into two rows with 8dp gaps, not scroll, since all five options should be visible (Once, Monthly, Quarterly, Yearly, Custom). Selected chip stays Ink, weight 500.
- 12dp → **Next due row:** a 50dp Wash r14 tappable `MetaField` (padding 0 14dp, leading 18dp Calendar icon Muted, column label `NEXT DUE` in Mono 8.5sp caps Muted over value `19 Dec 2026` 13.5sp Medium Ink, trailing Muted chevron; 48dp target). Tap opens `WhenPickerSheet` in future-allowed mode to change the next date. For repeating plans, a compact renewal-day row sits directly below: `Renews on day {n}` (13.5sp Medium Ink) with 36dp Paper circular `StepArrows` at right, bounded 1–31; hidden when cadence is Once (existing rules).
- 12dp → **Reminder row:** a simple 56dp row (no card): leading column `Remind me` 14.5sp Medium Ink over summary 12sp Muted using the existing reminder copy (`The day before each renewal` / `Expected date` / `This date`), trailing 42×26 `LedgerToggle` (Ink ON). Switching it on may trigger the existing notification-permission request with inline explanation; denial leaves the toggle off with existing guidance.
- 12dp → **History line** (existing plans only): plain text, 12.5sp Muted with values Ink Medium, e.g., `Paid 6× · ₹3,180 · last 18 Nov` / `Paid never yet` / `Completed 17 Dec 2026`; 2dp; optional `Mark paid…` / `Mark received…` Link 13.5sp SemiBold (opens MarkPaidSheet) for active plans. Keep existing history logic.
- 16dp → **PrimaryButton** 54dp Ink r16, full width, labels per existing context: `Save autopay` / `Save income` (add) or `Save changes` (edit). Disabled when name is empty or amount is zero; validation errors appear inline as specified above.
- Below primary (only when editing existing plan), 10dp → centered destructive `Link`s row: `Pause`/`Resume` Ink (existing pause state label) and `Delete` ClayInk; for completed plans only `Delete` is shown (delete returns to edit with Undo snackbar if existing); gap 20dp; 48dp targets; Delete uses ConfirmDialog; Pause/Resume applies immediately with snackbar Undo (if existing); switching a completed plan's cadence to a repeating one and saving revives it (existing).
- Income plans use the same Repeats chips (monthly salary, quarterly etc.); nothing in the sheet is expense-only except the amount context.

**MarkPaidSheet (one-time & recurring confirm)** — `LedgerSheet` Paper r28, 20sp title using the existing copy (`Mark paid` / `Mark received` as today). Content: `ONE-TIME PLAN` labelSmall caps Muted when the plan is one-time (the existing eyebrow); plan name + due context meta (12.5sp Muted); prefilled amount in a 52dp Wash r14 field with `₹` prefix and 18sp SemiBold tabular value (editable for a one-off change; error helper if zero); category `ChipPicker`; a `WHEN` MetaField row (50dp Wash, past dates allowed, opens `WhenPickerSheet`); optional Note field/NoteChip; 12.5sp Muted caption describing what happens next (`Next renewal: 24 January` for recurring plans, or `This plan will be marked done.` for one-time plans, using existing wording). 16dp → PrimaryButton `Mark paid` / `Mark received` 54dp Ink, full width; close circle/back cancels. Saving uses the existing repository flow, closes the sheet, shows the existing snackbar with Undo, and updates reminders/widget/auto-backup as today. All existing roll-forward, amount/category override and completion behaviour is untouched.

---

## 8. Settings and its sub-screens

### 8.1 Settings (tab · board 07, phone 12)

- Status inset 6dp, padding 20dp. **PageHeader:** `Settings` 30sp/36 SemiBold left; `LOCAL ONLY` Plex Mono 10.5sp Muted +6% right (a quiet tag, not a button, not all-caps label style).
- Content: vertical scroll of grouped `ListCard`s under Mono/Sans caps kickers (`PLAN`, `EXPERIENCE`, `YOUR DATA`, then lower groups as today: likely `PRIVACY`, `PROTOTYPE`; keep existing grouping, restyled). Kicker: 10sp SemiBold caps +8% Muted, margin `18dp 4dp 7dp` (first group 18dp below title). Card rows are `SettingRow` (57dp min; 14.5sp Medium label + optional 12sp/16 Muted summary; trailing Ink toggle or Mono value+chevron or 17dp Muted chevron; dividers inset 16dp both ends). No leading icons, no dateline. The top of the scroll (board 07):
  - **PLAN**: `Budgets` (summary `₹15,000 a month` or existing summary when unset → "None set" etc.) → BudgetsScreen; `Savings target` (summary existing monthly target format, e.g., `₹40,000 a month`, or "Not set") → SavingsTargetSheet (or a small sheet restyled); `Categories` → CategoriesScreen; `Merchant rules` (summary `{n} remembered`, e.g., `12 remembered`) → RulesScreen.
  - **EXPERIENCE**: `Autopay reminders` (summary existing schedule copy, e.g., `09:00 · day before and due day`; trailing toggle ON = Ink) — respects existing enable permission flow; `Daily nudge` (trailing Mono 10.5 Muted time `21:00`, e.g., 24h or existing formatted time; chevron) → DailyReminderSheet; `Haptics` (toggle) ; `App lock` (summary `Asks for your screen lock on open` or existing explanation; toggle; enabling/disabling triggers BiometricPrompt/device credential; if no secure lock is set, show existing inline error copy and keep toggle off; toggle haptic).
  - **YOUR DATA**: `Export & backup` (summary `CSV or JSON · last saved today` or honest backup state copy: `Couldn't save · last saved yesterday` etc.; chevron) → ExportSheet; `Import CSV` → ImportCsvSheet; `Restore a backup` → RestoreSheet; `Recently deleted` → TrashScreen.
  - Below (off the board, existing sections kept, restyled): **PRIVACY** (existing lock-related explanation rows; the app-lock toggle itself lives in Experience) and **PROTOTYPE** (`Load sample ledger`, `Start over`) with the existing destructive confirmations and snackbars. Implementation follows the actual current SettingsScreen groups; only chrome changes: Paper cards, caps kickers, Ink toggles, Muted chevrons, sentence case, no dateline or leading icons.
- 18dp → BottomBar (active Settings).

### 8.2 Sub-screens (pushed, same chrome)

- **Budgets** (`PushedTopBar` title `Budgets`): overall monthly budget card + optional per-label ceilings, restyled. Meters are 10dp tracks (Ink fill, Clay over, no tick, no projection here — those live on The Month). Overall card: label `MONTHLY BUDGET`, right `₹15,000`, 10dp meter, row `₹2,600 left` / `83% used` (ClayInk when over), 14dp gap. Category rows as Paper cards/rows: 40dp tile + label 14.5sp Medium + caption `spent of budget` 12.5sp Muted + 10dp meter + left/over text, chevron; tapping opens `BudgetSheet` (amount field, Save primary Ink, Remove ClayInk link, existing copy). `+ Add a category budget` Ink Link at the end. No alerts, no warning icons, no red badges. Empty state: Quiet mark + title 20sp `No budgets yet.` + body "Set a monthly ceiling and The Month will show how the pace is going." + Ink Link `Set a monthly budget`.
- **Categories** (`PushedTopBar` title `Categories`): full-width 40dp `SegmentedControl` `Expense | Income` at top; below, a `ListCard` of labels for the active type: 36dp Wash tile with initial, name 15sp Medium, usage caption 12.5sp Muted (`24 payments` / existing), 17dp Muted chevron; row tap opens `CategorySheet`. End with `+ Add label` Ink Link (or 32dp dashed chip). Other stays protected (row opens sheet with Remove disabled and its explanation). Empty state uses Quiet mark + existing copy (e.g., "No extra labels yet.") restyled; no italics.
- **Merchant rules** (`PushedTopBar` title `Merchant rules`): list cards of remembered rules (merchant name 15sp Medium + `→ Food` label caption 12.5 Muted or chip; trailing forget link / chevron opens RuleSheet); `+ Add a rule` Ink link; row tap opens RuleSheet (TextField merchant + ChipPicker label, Save primary, Forget ClayInk link); empty state Quiet + "No remembered merchants yet." + body; counts in meta.
- **Recently deleted** (`PushedTopBar` title `Recently deleted`): keep the existing TrashScreen content and any Payments/Plans split it already has (styled as a 40dp `SegmentedControl` if present); restyle entries as Paper list cards with 36dp tile, name 15sp Medium, meta (deleted date · amount) 12.5sp Muted, trailing `Restore` Ink pill/link (or Ink `Restore` Link 13.5sp SemiBold); footer `Clear all` ClayInk link → ConfirmDialog; empty state Quiet mark + "Nothing deleted." + body; snackbars with Undo on restore/clear (existing behaviour).
- **CategorySheet, RuleSheet, BudgetSheet, SavingsTargetSheet, NoteSheet, DailyReminderSheet, ExportSheet, ImportCsvSheet, RestoreSheet, WhenPickerSheet, MonthPickerSheet:** all use `LedgerSheet` Paper frame; titles 20sp; body controls from kit (TextField, TextField numeric, ChipPicker, SegmentedControl, LedgerToggle, rows/tiles); primary full-width Ink `PrimaryButton` 54dp; secondary/destructive links; Empty/panic states with Quiet mark where they have no content. Behaviour and copy stay as shipped.
  - `SavingsTargetSheet`: existing title and copy (restyled to `LedgerSheet` chrome); a numeric field with `₹` prefix, `Save` PrimaryButton, `Remove` ClayInk link when a target is set, existing caption.
  - `ExportSheet`: title `Export & backup`; rows as Paper tiles/rows for `Export CSV`, `Export JSON snapshot`, and the Automatic backup block (folder name/state, last saved timestamp, `Choose folder` action, `Back up now` PrimaryButton); when a backup fails show the ClaySoft callout with ClayInk text `Couldn't save a backup · last saved yesterday` + `Choose folder` action. Exports open the system share/save picker as today. When a backup succeeds in this session, a small Saved ledger mark + `Backup saved` confirmation may appear at the top of the sheet (not a full-screen state).
  - `ImportCsvSheet`: title `Import CSV`; pick file row, file name, preview counts (payments/categories/income etc. existing), skipped-rows warning callout (ClaySoft if any), primary `Import payments` disabled until a valid file; inline errors; no network.
  - `RestoreSheet`: title `Restore a backup`; pick-file row, Valid/Invalid state (ClaySoft callout for invalid with ClayInk message or plain Muted/Ink valid summary), preview card with counts + budgets + savings target in `DetailRow`s, caption `This replaces what's in the ledger now.` (12.5sp Muted), `Restore ledger` PrimaryButton Ink 54dp (confirmation follows existing flow; keep its honest caption), error callout in ClayInk; success shows the Saved mark + copy and closes.
  - `WhenPickerSheet` / `MonthPickerSheet`: LedgerSheet Paper frame; calendar/list selection restyled Ink selected circles/pills, Clay today; quick actions `Today`, `Done`; titles 20sp; `Role.Button` + selected semantics.
  - `DailyReminderSheet`: title existing; time row Mono, toggle, primary Save.
  - `NoteSheet`/note editor: title `Note`; multi-line Wash r14 TextField (min 80dp, 14.5sp/21), helper char count if existing, `Save` PrimaryButton, optional `Clear` Ink/ClayInk link when text is non-empty (existing behaviour).
  - `BudgetSheet`: title `Monthly budget` / `Food budget`; amount field, Remove link, caption how budgets work; Save primary; no alerts.
  - `CategorySheet` / `RuleSheet`: title `Add label` / `Edit label` / `Add rule` / `Edit rule`; fields, label chips, Save primary, Delete/Forget destructive link.

---

## 9. Lock screen

- Shown instead of (never behind) the ledger when app lock is on and the app starts cold or returns after ≥ 30 seconds in background; `FLAG_SECURE` stays on when enabled; auth via `BiometricPrompt`/device credential (existing). Unlocking success → ledger composes (Home or pending deep link); failure/cancel → stays locked, shows a quiet inline message (existing copy) in ClayInk 12.5sp, not a red banner.
- **Layout (Linen full screen, no status icons change):** centered column horizontally padded 28dp: top area brand row centered (BrandMark 26dp + `Paper Ledger` wordmark 19sp) near top (below status inset + 18dp); flexible space; `LedgerMark.Locked` 128×84dp centered; 20dp gap; title `Locked.` 30sp/36 SemiBold −3% Ink centered (maybe 32sp; token `pageTitle` 30 is fine); 8dp; body 14.5sp/22 Muted centered max 280dp: "Your ledger is locked. Unlock with your screen lock to see it." (or existing copy); 26dp; `PrimaryButton` `Unlock` (full width within 28dp padding, 54dp Ink r16, default focused for TalkBack; triggers auth) with confirm haptic/settle; 12dp; caption 11.5sp Muted centered "Nothing is shown until you unlock." (optional; keep one sentence total). Bottom: gesture inset.
- No bottom bar, no cards, no decoration beyond the mark. If device lock was removed while app lock on, existing graceful error: keep locked + message "Screen lock is no longer set up. Turn off app lock from system settings or set a screen lock." — follow existing copy; present in body Muted/ClayInk. On auth enable/disable flows, existing screens stay restyled (settings row copy).
- Reduce motion: no dramatic fade; simple crossfade 220ms between locked/unlocked states; no content preview.

---

## 10. Sheets, dialogs & overlays inventory

All sheets share `LedgerSheet` (Paper panel, r28 top, handle, 20sp title, 36dp Wash close circle, body 20dp, inset, scrim Ink 46%, spring/drag/predictive back) and all confirmations use `ConfirmDialog`. Every sheet's primary is full-width Ink 54dp sentence case; secondary actions are outline or Ink/ClayInk links; destructive list actions confirm or Undo (existing rules).

| Sheet / dialog | Title | Key content (restyled components) | Primary / actions |
|---|---|---|---|
| AddPaymentSheet / EditPaymentSheet | `Add payment` / `Edit payment` | Expense/Income segment, 46sp amount + caret, NoteChip, label ChipPicker, MetaFields Paid to/When, RememberedCaption, hairline Keypad or system keyboard | `Save payment` / `Save changes`; close; snackbar + Undo |
| AutopaySheet | `Add an autopay` / `Add income` / `Edit plan` | Expense/Income segment (add), name/amount fields, category ChipPicker, Repeats chips (Once · Monthly · Quarterly · Yearly · Custom + 2–36 mo stepper), next due MetaField → WhenPicker, renewal day stepper (repeating), Reminder toggle + summary, history line + `Mark paid…` link when editing, Pause/Resume + Delete links | Save; Pause/Resume; Delete → ConfirmDialog; Undo snackbars |
| MarkPaidSheet | `Mark as paid` / `Mark as received` (keep existing copy) | One-time label when applicable, plan context, prefilled amount field (one-off editable), category ChipPicker, When MetaField (past allowed), note field, next-renewal/completion caption | `Mark paid` / `Mark received`; Undo snackbar |
| BudgetSheet | `Monthly budget` / `{Label} budget` | Amount field, caption, Remove link when existing | Save; Remove; Undo snackbar |
| SavingsTargetSheet | existing title (e.g., `A little to keep.`) | Monthly amount field, caption explaining how it is counted across elapsed months, Remove link when set | Save; Remove; Undo |
| CategorySheet | `Add label` / `Edit label` | Name TextField, type context (Expense/Income from caller), Remove link (disabled for Other with helper) | Save; Remove; Undo |
| RuleSheet | `Add rule` / `Edit rule` | Merchant TextField, label ChipPicker, Forget link when existing | Save; Forget; Undo |
| NoteSheet | `Note` | Multi-line TextField (Wash), char limit/helper existing | Done/Save; Clear link optional |
| DailyReminderSheet | `Daily nudge` | Time MetaField/row → picker, permission explanation text, toggle as existing | Save; Undo |
| ExportSheet | `Export & backup` | Export CSV / JSON snapshot rows/buttons, Automatic backup block with folder + last saved/backup failure callout + `Choose folder` + `Back up now`, Restore link optional | Export actions open system picker; `Back up now` primary; snackbar "Backup saved" |
| ImportCsvSheet | `Import CSV` | Pick file row, file name, preview tiles/counts, skipped-rows warning callout, inline errors (ClayInk helper) | `Import payments` (disabled until valid); Undo snackbar |
| RestoreSheet | `Restore a backup` | Pick file row, Valid/Invalid state callout, preview card (payments/plans/labels/budgets/savings target), replace caption | `Restore ledger` primary (existing confirmation flow); Valid → restore + Saved state; Invalid → inline ClayInk callout, primary disabled |
| WhenPickerSheet | `When` / existing copy | Calendar/date & time pickers restyled: Ink selected circle/pill, Clay today, Paper wells, quick actions Today / Done, future-allowed variant for autopay/custom next due | `Done` primary; Cancel link/close |
| MonthPickerSheet (Jump to month) | `Jump to a month` | List of current + months with payments: month name 15sp Medium, right meta total + count 12.5 Muted, Clay dot current, selected row Ink-check; scroll if long | Row tap selects & dismisses; close |
| ConfirmDialog (global) | `Delete this payment?`, `Clear all recently deleted?`, `Start over?`, `Restore this backup?` etc. | Body contextual with amounts/tile; Cancel secondary + destructive Danger (ClayInk) for deletes/clears/starts over; positive confirm uses Primary Ink | Cancel default focus; scrim/back cancel; 220ms rise |
| SnackbarHost | — | Ink bar r14, Paper message, action `OnInkAction` `Undo`/`Choose folder`/etc.; floats 12dp above bar/inset; never covers primary/keypad | Tap action; 2.5s or 4–5s with action; swipe dismiss |
| Callout (inline, not dialog) | — | ClaySoft r16 block with icon + ClayInk text + optional action (over-pace explanation equivalent when needed; backup failure; reminder permission explanation) | Inline link |

**Existing sheet behaviours to keep (test them):** spring rise, handle-drag with rubber band, 28% or fling dismiss, threshold/handle/settle haptics, predictive back on Android 14+, scrim tap-to-dismiss, sheet content scrolling with IME insets, Undo snackbars, reminder permission request only when a reminder is switched on (with inline explanation + link to system settings if denied), predictive picker quick actions, validation errors inline, no data loss on dismiss beyond existing behaviour.

---

## 11. System surfaces

### 11.1 Compact 2×2 widget ("Paper Ledger · This month") — active

- **Layout (RemoteViews, 2×2 cells):** Paper (`#FFFDFA`) rounded container (corner radius from the existing widget background; the launcher controls the outer mask), Ink text, no other fills:
  - Row 1: `BrandMark` (18dp Ink rounded square + Paper P, via a small drawable/pre-rendered icon) + `Paper Ledger` 11sp Medium Ink (system sans-serif-medium is acceptable if custom fonts are unreliable in RemoteViews; if supported, use `@font/ibm_plex_sans_medium`), right: month `DEC` in Mono/sans 9sp Muted (+8%, caps).
  - Row 2: hero amount `₹12,400` in Plex Sans SemiBold 24–26sp (fallback `sans-serif-medium`) Ink, rupee at 60%/72% if feasible via a separate TextView or Spannable in RemoteViews (a simple solution: separate small rupee TextView 15sp SemiBold 72% opacity aligned baseline); auto-shrink not available in RemoteViews — reduce text size via existing WidgetMath formatting/ellipsis; test with large amounts.
  - Row 3: today line 11sp Muted `Today · ₹1,799` or `No spending today` (tabular digits; existing wording) at left, and an Ink pill `+ Add` (Paper text 11sp SemiBold, radius 999, padding 10×5dp) at right. Pill click → Add payment deep link; whole widget click → Home (existing PendingIntent behaviour).
  - Nothing else is added inside the widget: no progress line, no secondary amounts, no clay dot. Keep it minimal.
- Colours come from widget layout/background resources updated to Paper `#FFFDFA`, Ink `#0C0C0D`, Muted `#6A645C` and Linen `#F8EFE5`; Clay is not used in the widget. The brand mark is the Ink rounded square with a Paper `P`.
- Keep existing refresh logic: `LedgerWidgetProvider`/compact provider, `WidgetMath`, in-process cache, refresh on ledger change + every 30 minutes, picker preview layout updated to match. Old 4×2 widget remains disabled in manifest; if re-enabled later, apply the same style (Paper card, Ink hero, Plex-fallback type, Ink `+ Add` pill).
- Do not implement widgets with Compose/Glance unless adding a dependency is explicitly approved; RemoteViews is fine with these simple rows. Test on launcher (Pixel) with default and large system font.

### 11.2 Quick Settings tile — `Add payment`

- Label `Add payment`; icon = updated single-colour ledger mark (ink/white via system tile tint — check `LedgerTileService` and `ic_stat_ledger`/tile icon); tap launches Add payment sheet directly (existing PendingIntent flow); unlocked/locked behaviour unchanged (if app lock on, unlock first, then open Add sheet). No color/branding beyond icon/label.

### 11.3 Launcher shortcuts & notifications

- **Static shortcuts** (`res/xml/shortcuts.xml`): `Add payment`, `Autopay`, `The Month` — labels stay sentence case; icons updated to the new rounded-P/ledger mark in Ink; no new shortcuts.
- **Notification small icon** `ic_stat_ledger`: white-on-transparent new rounded-P/ledger glyph sized 24dp; notification channels/names unchanged. **Notification actions** (Skip, Mark paid, Remind tomorrow, Open Autopay, etc.) stay as shipped; the confirmation notification text style unchanged; if custom notification layout exists, restyle to Paper/Ink text (system template preferred).
- **Reminders:** no change to scheduling, permissions, or copy except restyled settings rows.

### 11.4 Launcher icon & splash

- Adaptive icon: Ink `#0C0C0D` background, Linen `#F8EFE5` Plex-derived `P` foreground (safe zone consistent with current `ic_launcher_foreground.xml`), keep `<monochrome>` layer (same P path). Round/squircle masks tested.
- Android 12+ splash (`values-v31/themes.xml`): `windowSplashScreenBackground` = Linen `#F8EFE5`; `windowSplashScreenAnimatedIcon` = new `ic_splash_ledger` vector (Ink rounded-square mark with Paper P, or Ink P glyph if masking crops a square; choose after a device check on Pixel 10a); duration 180ms as today. Pre-31 window background Linen. `values/colors.xml` `paper_bg` = `#F8EFE5`, `icon_bg` = `#0C0C0D`; widget background drawables to Paper/Linen palette; legacy color names only where still referenced until cleanup.

### 11.5 Privacy & system behaviour (unchanged)

- No `INTERNET` permission or network library; no analytics/crash SDK; no backup to cloud (`allowBackup=false`); `FLAG_SECURE` on when app lock is enabled; app lock 30-second grace; job/alarm scheduling and boot/timezone rescheduling untouched; widget/QS/shortcut deep links preserved.

---

## 12. Cross-screen state & copy matrix

| State | Home | Month | Year | Activity | Autopay | Receipt |
|---|---|---|---|---|---|---|
| First run (empty ledger) | Header + Quiet mark + "A quiet start." + body + quick rail + `+ Add your first payment`; no cards | If visited: zero block with mark + "A quiet month." + current-month copy + `+ Add a payment` | Zero block "A quiet year." / "Nothing planned yet." + body; no charts | Zero block "A quiet month." + copy; `+ Add a payment` when current month | Quiet mark + "Nothing on autopilot." + body + `+ Add an autopay` / `+ Add income` links | — |
| Has data in other months, none in current | Header + Quiet mark + "A quiet month." + body + rail + optional Upcoming; no chart | Zero block with current-month copy + `+ Add a payment` (if current) | Zero block if year empty | Zero block for that month + copy | Existing empty state copy (if no plans) | n/a |
| Future month (via arrows/pickers) | Not reachable | Hero `PLANNED FOR {MONTH}` + `₹0`; zero block "Nothing planned yet." + future copy; no budget/chart cards | Future year is not reachable via arrows; if deep-linked: zero block "Nothing planned yet." | Picker lists current + past months with payments; future months are not reachable via arrows | — | — |
| Month with income but no expenses | Header + "A quiet month." block (rail/Upcoming); hero cards not shown | Hero `₹0`, received line `Received ₹X this month`, zero block; no pace/chart/donut/stats/split/merchants | If expenses none → zero year block (income not shown in empty state, as today) | Summary shows income lines per filter; lists show income rows | Income section lists plans; overview total counts expense plans only | Income receipt layout |
| Budget unset | Hero card ends after delta; month card omits budget block | No pace card; after hero show no-budget projection caption (current month, total > 0) `At this pace, about ₹X by 31 December.`; otherwise nothing | No budget caption | — | — | — |
| No previous period data | No delta row | No delta row | No delta row | — | — | — |
| No committed spend | Split card hidden | Split card hidden | Split card hidden | — | — | Manual receipts have no Plan row |
| No income / no target | — | No Received line | Income card hidden; no target block; no income caption | — | `+ Add income` Link stays visible; the Income section header/card is hidden when there are no active income plans | — |
| Backup failed / permission denied | — | — | — | — | — | — |
| App lock on, locked | Lock screen replaces everything: brand row + Locked mark + "Locked." + body + Ink `Unlock` primary + tiny caption; no ledger composed | same | same | same | same | same |

**Copy changes (old → new):**

| Old | New |
|---|---|
| `SAVE PAYMENT`, `MARK AS PAID`, `DONE` caps button labels | `Save payment`, `Mark paid`, `Done` |
| `MARK PAID` caps ink pill | `Mark paid` pill (sentence case) |
| Caps section headers + hairline + italic meta (`WHERE IT WENT` …) | `Where it went` 17sp SemiBold + quiet meta/link |
| Italic datelines (`December 2026`, `THE MONTH` caps label) | Period in hero label/tag or `PushedTopBar` title; Home right `DEC 2026` Mono; Settings right `LOCAL ONLY` Mono |
| `The whole year ›` serif italic link | `View the whole year ›` Ink 13.5sp SemiBold link (with chevron) |
| `A quiet start.` serif 28 + italic line | `A quiet start.` 28sp SemiBold + 14.5sp Muted sentence, with Quiet mark |
| `+ Add a payment` italic link | `+ Add a payment` Ink SemiBold Link |
| `avg ₹729 a day` tiny sans | `avg ₹729` Mono 10.5sp tag (header meta may read `avg ₹18,836`) |
| `Remembered` italic caption | `Remembered · Swiggy is saved as Food` 11.5sp Muted with 5dp Ink dot |
| `Just this once` italic caption | `Just this once` 11.5sp Muted caption; `Always` Ink link |
| `Today` caps labels (old day groups) | `Today · 17 Dec` day name SemiBold + muted date, right day total |
| `YOUR MONEY` + italic month Activity header | `Activity` 30sp page title + month pill `December 2026 ⌄` |
| (no Settings dateline in v2: it read "You") | `LOCAL ONLY` Mono 10.5sp Muted at Settings top right |
| Old Autopay monthly caption (lowercase, small) | `A MONTH ON AVERAGE` label + 44sp `₹817` inside the Paper overview card + ClaySoft `NEXT · IN 2 DAYS` badge |
| `Top up / Send / Withdraw`-like third-party actions | `Add payment`, `Add income`, `Autopay` quick rail — real actions only |
| `Tap a month to open it` helper | `Tap a month to inspect`; on selection `Open September ›` + `Clear` |
| `The year in six numbers` (bare table) | `The year in numbers` SectionHeader + `6 figures` meta + Paper StatGrid card |
| Old "Month by month" rows | Removed (MonthColumns chart card replaces it) |

Copy that remains (examples): `A quiet start.`, `A quiet month.`, `A quiet year.`, `Nothing planned yet.`, `Committed & everyday`, `Who you paid`, `Money in and out`, `Where it went`, `The whole year`, `Just this once`, `Always`, `Remembered`, `Nothing here yet.`, `Sam · last month` (or the existing last-month copy from `Format`), `Of every ₹100 that came in, ₹58 stayed.`, `Kept ₹X of your ₹Y target so far.`, `No savings counted toward your ₹Y target yet.`, `Couldn't save a backup · last saved …`, `Load sample ledger`, `Start over`, `Recently deleted`, `Private by design`, etc. (the existing voice is kept; only typesetting changes).
