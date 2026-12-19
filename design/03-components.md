# 03 · Components — the Linen & Ink UI kit

This is the specification for every reusable piece of UI. Boards 04 and 05 draw the kit at true size; this document is the source of truth for anatomy, sizes, states, motion/haptics, content rules and accessibility. Numeric tokens refer to [02-foundations.md](02-foundations.md). Data-display components (columns, donut, ribbon, calendar, meters, ranked bars) live in [04-analytics.md](04-analytics.md) and are listed here only in the mapping table.

Each component entry is intentionally short: **Replaces → Anatomy → States & behaviour → Rules / a11y**.

---

## 0. Component map: what happens to the v2 building blocks

| v2 component (current code) | v3 component | Action |
|---|---|---|
| `Label` (Inter caps) | `Label` | Keep name; restyle to Plex Sans SemiBold 11sp +8.5% | 
| `Dateline` (Newsreader italic) | — | **Retire.** Month/year moves into hero labels, meta, or Mono tags (`DEC 2026`, `LOCAL ONLY`) |
| `Hairline`, `InkRule` as section ornaments | `HorizontalDivider` (Line, 1dp) | Hairlines remain only as list/row/card dividers; **no section rules**, no masthead double rule |
| `OrnamentRule` (lozenge) | `LedgerMark` (Quiet / Locked / Saved) | Replace with the line-art mark component in zero/lock/saved states |
| `Monogram` (serif italic circle) | `MonogramTile` | Rounded 14dp square in Wash, Plex SemiBold initial; Ink/ClaySoft variants for state only |
| `SectionHeader` (caps + hairline + italic meta) | `SectionHeader` | Title 17sp SemiBold + trailing quiet `Link` or `Meta`; no hairline, caps, or italics |
| `Chip` | `Chip` | Restyle: Paper pill + Line border; selected = Ink fill + Paper text (not Clay); stable 500 weight retained; 36dp / 32dp small |
| `InkButton` (caps, 52dp) | `PrimaryButton` (+ `SecondaryButton`, `DangerButton`) | Sentence-case 15sp SemiBold; 54dp, r16; press .985; full-width in forms/sheets |
| `InlinePill` (caps micro ink pill) | `InlinePill` + `Badge` | Sentence-case 30dp pill (`Mark paid`, 12sp SemiBold), ghost and due variants; badges 22dp caps 10.5sp for states |
| `QuietLink` (serif italic + clay underline) | `Link` / `TextLink` | Plex Sans 13.5sp SemiBold Ink (ClayInk destructive), no underline, optional chevron |
| `LedgerToggle` (accent terracotta) | `LedgerToggle` | 42×26dp; ON = Ink (not Clay); 180ms; toggle haptic |
| `BackCircle`, `PushedTopRow` | `PushedTopBar` | 40dp Paper back circle + 22sp SemiBold title + trailing icon button(s)/stepper; no caps label, no dateline |
| `StepKey`/`StepArrow` (36dp circles) | `StepArrows` / `StepButton` | Paper circles 36dp, Line border, chevron icon; grouped 6dp gap; disabled = 55% + Faint |
| Custom Canvas glyphs (`PlusIcon`, `SearchIcon`, `BackspaceIcon`, …) | `LedgerIcons` | Single `ImageVector` set, 24dp/1.75dp; add missing icons (income, calendar, copy, play/pause, export/import, chevron-down) |
| `BigAmount`, `AnimatedBigAmount`, `RowAmount` | `HeroAmount` / `AnimatedHeroAmount`, `RowAmount` | Same behaviour (count-to-total 400ms; hero 52sp SemiBold Plex, rupee 60%/500/72%; rows 15.5sp SemiBold tabular) |
| `SegmentedControl` | `SegmentedControl` | 40dp Wash track, r14, r10 Ink thumb; 200ms; labels stay 500; small 30dp variant for chart card headers |
| `MonthPulse`, `YearPulse`, `MonthColumns` (new) | `DailyColumns`, `MonthColumns` | Replace hairline bars with real columns, average line, selection, tooltip; see [04-analytics.md](04-analytics.md) |
| `RankedBarRow` | `RankedCapsuleRow` | 8dp track + capsule fill, count in Mono, amount 14.5sp SemiBold |
| `CommittedSplit` | `SplitBar` | 12dp two-segment capsule (Ink / Clay), 3dp gap, legend with values and shares |
| `BudgetMeter` | `PaceMeter` | 10dp track, pace tick, Ink fill, Clay when over; Home compact variant |
| `KeyValueRow` | `DetailRow` | 40dp key–value rows inside `ListCard` (Receipt), 16dp inset dividers |
| `RememberedCaption` | `RememberedCaption` | Keep reserved-slot behaviour; restyle to 11.5sp Muted with 5dp Ink dot; plain text, no italics |
| `ChipPicker`-style rows | `ChipPicker` (horizontal scroller) | 8dp gaps, 36/32dp chips, runs off the right edge as scroll affordance |
| Dotted-underline editors (merchant, when) | `MetaField` | Two-line Wash field: 8.5sp Mono caps label + 13.5sp Medium value; trailing chevron; tap opens suggestion strip or WhenPicker |
| `AddPaymentSheet` keypad (boxed keys) | `Keypad` | Hairline 3×4 grid on Paper; keys 49dp rows, digits 24sp Medium; long-press backspace; press .96 + key haptic |
| `LedgerSheet` | `LedgerSheet` | Keep Dialog, spring rise, drag physics, predictive back, scrim; restyle to Paper panel, r28 top, 36×4 LineStrong handle, 20sp title, 36dp Wash close circle |
| `ConfirmDialog` | `ConfirmDialog` | Paper r22, 24/60 shadow, title 17–20sp SemiBold, body 12.5–14sp Muted, 40dp secondary + danger buttons; scrim Ink 46% |
| `SnackbarHost` | `SnackbarHost` | Ink bar r14, Paper 13.5sp Medium message, action 13.5sp SemiBold `OnInkAction` `#F2C9B8`; same Undo behaviours |
| `BottomBar` (text tabs, caps) | `BottomBar` | Paper bar with top corners 24, hairline, icon + 10.5sp label tabs, 4dp Clay dot on active, 46dp Ink FAB; pushed screens hide it |
| Status/date labels | `Tag` | Small Mono caps tags for docs; in product `Badge`/`Meta` |
| `BudgetSheet`, `SavingsTargetSheet`, `AutopaySheet`, `MarkPaidSheet`, etc. | Same sheets, new chrome | Titles 20sp, fields MetaFields/TextFields, buttons Primary/Secondary, chips Segmented; behaviours unchanged (see [05-screens.md](05-screens.md) §10) |

**Retired concepts:** dateline, italic captions, lozenge ornament, ink section rules, double masthead rule, boxed keypad keys, accent-filled selected chips, accent toggle, clay italic links, icon-less caps buttons, text-only tab labels, dotted-underline inline editors, `OrnamentRule`, serif app mark, any Clay gradient or Clay selected fill.

---

## 1. Text, brand and amounts

### 1.1 `BrandMark` + `Wordmark` (Home header)

- **Anatomy:** `[P]` 26×26dp Ink rounded square (r8) with a Paper `P` in Plex SemiBold 15sp, 9dp gap, `Paper Ledger` in Plex SemiBold 19sp/24 −2%. At the far right of the Home header only: `DEC 2026` in Plex Mono 10.5sp Muted, uppercase (+6% tracking). This right-hand period tag is static text (not a button, no chevron); the month is also readable in the hero label ("SPENT THIS MONTH") and the tag "● December".
- **Rules:** the mark never gets a shadow, glow, clay dot or gradient. It does not replace the page title on Activity/Autopay/Settings. Do not squish the wordmark below 19sp or stack it.
- **A11y:** the mark is decorative (`contentDescription = null`); the wordmark is normal text. Header height ~40dp, top margin 6dp after status inset.

### 1.2 `PageHeader` (tab screens)

```
[ Activity (30sp SemiBold, Ink) ]            [ 40dp Paper search circle ]
```
- 30sp `pageTitle`, left-aligned, padded 20dp; optional one trailing `IconButton` (40dp Paper circle, 18dp icon) aligned to the title's optical centre. No dateline, no subtitle, no eyebrow. Sub-content begins 12–15dp below.
- Activity: title + Search icon button. Autopay: title + `+` icon button (Wash variant) to add an expense plan. Settings: title + `LOCAL ONLY` Mono tag at right (10.5sp, Muted, +6% tracking).

### 1.3 `PushedTopBar` (all pushed screens, and non-tab flows)

```
[ (chevron-left) ]   December                       (chev-left) (chev-right)
```
- Height min 48dp, top padding 2dp, horizontal 20dp. `BackCircle`: 40dp circle, Paper fill, 1dp Line border, 19dp `ChevronLeft` Ink icon, 48dp hit target, contentDescription "Back". 12dp gap to title.
- Title: 22sp `pushedTitle` SemiBold, single line, ellipsize if ever needed, 10dp gap to a leading icon if used (Autopay sheet has none). For step screens (Month, Year) the title is the current period ("December", "2026"); the label above the hero ("SPENT IN DECEMBER") provides the context.
- Trailing actions: `StepArrows` for month/year navigation; a single 36–40dp `IconButton` for Receipt edit; nothing on Budgets/Categories/Rules (their content has inline add links).
- **No caps label, no italic dateline, no bottom hairline.** The bar floats on Linen.
- Used on: The Month, The Year, Receipt, Budgets, Categories, Merchant rules, Recently deleted, and any future pushed page.

### 1.4 `SectionHeader`

- Left: title 17sp `sectionTitle` SemiBold Ink, sentence case. Right (optional): `Link` 13.5sp SemiBold Ink/Muted (`Autopay ›`, `The month ›`) or `Meta` 12.5sp Muted (`3 payments · ₹1,799`, `6 categories`, `Top 4`, `3 plans`, `6 figures`). Single baseline row, `spaceBetween`.
- Spacing: 22dp top, 10dp bottom for Linen-level sections; 18dp/10dp when it sits above a stat grid; `margin:0 0 10dp` when reused inside demo cards.
- **Never** add an underline/hairline, caps kicker, or italic note. Inside cards, use `cardTitle` (15sp SemiBold) in a `cardhead` row instead of `SectionHeader`.

### 1.5 `Label`, `Meta`, `Mono`, `Link`

| Atom | Style | Notes |
|---|---|---|
| `Label` | 11sp SemiBold caps +8.5% Muted (or Ink when it is the primary tag, e.g. "AGAIN") | Only for the vocabulary in [01-principles.md](01-principles.md) §4. Never for sentences or buttons. `labelSmall` 10sp +8% for stat labels/secondary caps. |
| `Meta` | 12.5sp/17 Regular Muted | Use `metaStrong` (Medium Ink) for embedded numerical values (`₹199` in a meta line, `₹2,600 left`). |
| `Link` | 13.5sp/18 SemiBold Ink; destructive ClayInk; optional 15dp chevron-right/15dp plus | No underline, no italic. Optional `muted` variant = 500 Muted for non-primary actions (`Autopay ›` on Home Upcoming). Inline links inside captions stay at caption size (12.5sp SemiBold Ink, e.g. `Always`). |
| `Mono` | Plex Mono 500 10.5sp/14 (+2%) or 9.5sp/12 for foot labels | Chart headers/ticks (`avg ₹18,836`, month initials), tiny tags (`DEC 2026`, `LOCAL ONLY`), tooltip eyebrows (`MON · 14 DEC`). Never use for names, amounts in lists, buttons or chips. |

### 1.6 Amounts: `HeroAmount`, `AnimatedHeroAmount`, `RowAmount`, `AmountText`

- **`HeroAmount(text, digitSize = 52sp, rupeeSize = 0.60 × digitSize, …)`** — Plex SemiBold 52sp/54, −4.5% tracking, Ink, tabular by default. Renders the rupee sign as a `SpanStyle`: `fontSize = 0.60em`, `fontWeight = Medium`, `letterSpacing = −0.02em`, colour Ink with 0.72 alpha. Auto-shrink only on width overflow, down to 0.72×, using `Text` layout result or `autoSize`; never wrap. Locale-independent Indian grouping comes from the pre-formatted string.
- **`AnimatedHeroAmount`** — same visuals; counts from the currently drawn figure to the new value in 400ms with FastOutSlowIn, draw-phase only via `Animatable`/`derivedStateOf` on the displayed number. First composition shows the value directly (or counts from 0 only on the Home hero once per screen entrance — keep existing behaviour: settles in once). Numbers are re-formatted on each frame (no "rolling digit" slot machine, no easing bounce). Respect animation scale 0 → snap.
- **`RowAmount(text, …)`** — 15.5sp/20 SemiBold −1%, Ink, right-aligned, single line, tabular. Full-size rupee sign (no 0.6 opacity trick). Fixed width not needed if trailing; in rank rows use `Arrangement.End` with `maxLines = 1`.
- **Stats:** 22sp in stat strips/hero cells; 19–20sp where three columns share 314dp (Month stats); 16–17sp in the 2×3 Year stat grid and Money in/out columns (`amountDisplay` token) so up to `₹99,99,999` fits at 350dp. Use `maxLines = 1`, and allow auto-shrink to 0.8× in three-column contexts.
- **Never** right-align hero amounts, center row amounts, or use serif/monospace for amounts outside chart data tags. Never show negative rupee amounts with a hyphen inside the glyph; use the proper minus sign `−` and ClayInk for negative "Kept" (existing Format helpers decide the sign/colour; keep consistent).

---

## 2. Surfaces, cards & lists

### 2.1 `SurfaceCard`

- Paper fill, radius 22dp, padding 18dp (compact 14–16dp where the card holds one line of chrome, e.g. stats strip 14×6), 1dp edge `rgba(12,12,12,0.045)`, no shadow. Optional semantic title row via `cardhead` (cardTitle left, meta/segmented right, 14dp bottom margin).
- **When a card:** grouping items the user thinks of together — hero summary, a chart and its controls, a day's payments, an upcoming plan list, budget card, receipt ticket, stats. **Not:** each row (rows live in one `ListCard`), decorative emphasis, or a second card inside a card (the Wash chart well is the only nested "panel", and it is a well, not a card).
- **Spacing:** cards on Linen are separated by 12dp inside a story (Home hero→rail→chart) and 14–22dp across sections; sections are introduced by `SectionHeader`, not by a card header unless the entire section is one analysis card (Month/Day by day, Where it went, Money in and out, Year Month by month, Who you paid).

### 2.2 `HeroCard` (Home summary)

```
SPENT THIS MONTH                             ● December
₹12,400
↘ 8%  less than November
[███████████████████████░░░░░░]               ← 10dp meter
₹2,600 left of ₹15,000                          83%
```
- Padding 18/18/16; label left, month tag right (`●` 5dp Clay dot + December 12sp Medium Muted); hero amount 10dp below label; delta row 9dp below (arrow 14dp + percent SemiBold 13sp + words 13sp Muted); budget block 15dp below (meter 10dp + row 8dp below with metaStrong left and Mono 10.5sp Muted right).
- Budget variants:
  - Budget set, under: Ink fill, width = `spent / budget` clamped 0–1; left label `₹X left of ₹Y`; right `NN%`.
  - Budget set, over: Clay fill (clamped 1.0), left `₹X over` in ClayInk SemiBold, right `NN%` (may exceed 100%); Home does not show the projection sentence (that is The Month's job).
  - No budget: the block is omitted entirely; the hero card ends after the delta row.
  - No expenses yet: Home shows the first-run "A quiet start." empty state instead of the hero card (see §6.4).
- Amounts auto-shrink as in §1.6. The card is not tappable as a whole and the budget block is not a separate control on Home; budgets are edited from The Month's pace card or Settings → Budgets.

### 2.3 `ListCard`, `ListRow`, `MonogramTile`

- **`ListCard`:** Paper, radius 22dp, edge ink 4.5%, `overflow: clip`, no outer padding. Rows separated by 1dp `Line` inset `66dp` from the left (14 left padding + 40 tile + 12 gap) and `14dp` right. Used for: Upcoming, Today, Activity day groups, Autopay Active/Paused, Receipt details (as `DetailRow` variant), Settings groups (as `SettingRow` variant).
- **`ListRow`:** `minHeight 60dp`, padding `10dp 14dp`, horizontal: 40dp `MonogramTile` → 12dp → flexible text column (15sp Medium rowTitle over 12.5sp Regular Muted meta, 1dp gap; both single-line ellipsis) → 12dp → trailing slot (RowAmount 15.5sp SemiBold tabular, or an `InlinePill`, or a 17dp chevron). Two-line rows (Autopay Netflix with a `Mark paid` pill under the amount) are allowed: trailing column align-end, gap 5dp, pill height 26dp, font 11sp SemiBold, padding 10dp; row padding 11dp vertical.
- **Meta composition:** `₹199 · due in 2 days` → the amount in `metaStrong` + ` · ` + words Muted. Due-soon words ("next 19 Dec", "due in 2 days") may be ClayInk Medium when the plan is due within 2 days; ordinary dates stay Muted.
- **`MonogramTile`:** 40×40dp, radius 14dp, Wash fill, Ink initial in Plex SemiBold 14sp centred (one letter; for two-word merchants use the first letter of the first word; for a plan use the plan name's first letter; fall back to a category initial or a dot). Variants: `Wash` default; `MutedInk` for paused rows (initials Muted); `ClaySoft` + ClayInk for attention/overdue; `Ink` + Paper only for symbolic contexts (none on Home lists in v3.0). Size `sm` = 36×36dp, radius 12dp, 13sp. No photos, no logos, no multicolour.
- **Semantics:** each row is one clickable node (if clickable) with merged text: "Swiggy, Food, 8:42 PM, ₹320" (Compose `Modifier.clickable` on the row; `MonogramTile` is decorative). Trailing `Mark paid` pill is its own button with a separate target ≥ 48dp; in the same row, keep the pill's hit target at least 8dp from any other clickable region. Long-press actions (if Manage mode uses them) must also be available via visible buttons.

### 2.4 `DetailRow` (Receipt key–values)

Inside a `ListCard`: 40dp min height, padding `9dp 16dp`, left key 12.5sp Muted, right value 13.5sp Medium Ink, tabular, single-line (values like `17 December 2026` fit; if not, wrap right 2 lines). Dividers inset 16dp both sides. Used for Date, Time, Note, Source, and an optional Plan row (`Netflix plan ›` as an Ink SemiBold link) on autopay-linked receipts.

### 2.5 `SettingRow` (Settings groups)

- Inside `ListCard`: min 57dp, padding `10dp 16dp`; flexible column: 14.5sp Medium label Ink over 12sp/16 Muted summary (optional; omit on simple rows), 1dp gap; trailing control: `LedgerToggle` (42×26dp) or Mono value (`21:00`, 10.5sp Muted) + 17dp Muted `ChevronRight` or just a 17dp chevron. Dividers inset 16dp both sides.
- Group kicker above the card: `Label` (10sp Mono/Sans caps, Muted) with 18dp top margin, 7dp bottom, 4dp left inset (`PLAN`, `EXPERIENCE`, `YOUR DATA`, and further groups below the scroll: `PRIVACY`, `PROTOTYPE`).
- No leading icons in Settings rows (the label is the icon). Rows are full-width clickable (48dp+ target); toggle rows: the whole row's trailing toggle is the target, and the row itself does not also open a route.

### 2.6 `Callout`

- ClaySoft fill, radius 16dp, padding `11dp 13dp`; leading 16dp arrow icon in ClayInk (or Ink for neutral), 10dp gap, flexible text column: primary line 12.5sp/17 Medium ClayInk ("₹7,600 over budget at this pace") + optional secondary 11.5sp/15 action/link ClayInk ("Open budget ›" in SemiBold) or muted note. Used for: over-pace insight shown in the Month budget card (inline projection sentence, not a separate callout in the default layout), backup-failure message inside Export/Backup sheet ("Couldn't save a backup · last saved yesterday" + `Choose folder` action in ClayInk Semibold), and permission-denied explanation in reminder rows. Text on ClaySoft must be ClayInk or Ink, never Muted.
- Only one callout per screen. Not a generic error banner; form errors stay inline on fields.

### 2.7 `TicketCard` (Receipt)

- Paper, radius 24dp, no padding on the outer container. **Top section** padding `18dp 18dp 15dp`, centered: 50×50dp tile radius 16dp (Wash, 19sp SemiBold initial), merchant 19sp SemiBold/25 −1.5% Ink 9dp below, meta 12.5sp Muted 2dp below ("Today, 1:30 PM · Food"), amount 46sp/48 −4% SemiBold (`receiptAmount`) 10dp below.
- **Fold:** 20dp tall row; two 22dp circles filled Linen positioned at the left/right edges (`-11dp`), a 1.5dp dashed LineStrong line 14dp inset from each side, centred vertically. The circles must match the Linen background so they read as cut-outs; do not draw them on Paper cards anywhere else.
- **Bottom section** padding `2dp 18dp 16dp`: label row (`LABEL` 10sp SemiBold caps Muted + "Just this once" 11.5sp Muted right), 8dp gap, horizontally scrolling label chips (32dp, selected Ink), 10dp gap, rule caption row (11.5sp Muted "Always use Food for Zomato?" + `Always` 12.5sp SemiBold Ink link; if a rule already exists, the caption says so and offers the existing "Remembered" state instead — keep current rule logic).
- **A11y:** ticket is one grouped surface; chips are toggle-like buttons (selected state); "Always" is a ≥48dp target button with contentDescription "Always use Food for Zomato".

---

## 3. Actions & selection

### 3.1 Buttons

| Variant | Spec | States | Use |
|---|---|---|---|
| `PrimaryButton` | Full width in forms/sheets (intrinsic width in kits/docs); height 54dp (44dp small), radius 16dp, Ink fill, Paper label 15sp SemiBold sentence case, optional 18dp leading/trailing icon (`Add income` outline icon in specimens only), gap 8dp. Press scale 0.985 + `confirm` haptic on release. | Default; Pressed (scale .985, 8% lighter); Disabled (Ink at 12%, label Muted, no press, semantics disabled); Loading not needed (operations are local & instant; keep sheet open and disable while saving if a flow is slow) | `Save payment`, `Edit payment`, `Unlock`, `Save changes` in sheets, `Try again` |
| `SecondaryButton` | 54dp (44dp small), radius 16dp, 1.25dp Ink outline, transparent fill on Linen (or Paper inside sheets), Ink label 15sp SemiBold, optional 18dp leading icon. Press .985, light Wash flash behind outline (no full fill), `confirm` haptic. | Default; Pressed; Disabled (outline at 30%, Muted label) | Dialog Cancel when paired with a quiet action? See dialog rules; `Add income` specimen; `Cancel` in full-width forms; `Load sample`? Keep one primary per view. |
| `DangerButton` | Same geometry as primary/secondary; ClayInk fill, Paper label. Press .985 + confirm; destructive confirmation haptic as existing | Default; Pressed; Disabled (ClayInk at 20%, label Muted/Paper 60%) | Confirm dialog "Delete"; `Clear all` in Trash confirm; never as a normal-form primary |
| `TextLink` / `Link` | 13.5sp SemiBold Ink (destructive ClayInk; muted variant 500 Muted); optional chevron 15dp. Hit target padded to ≥48dp; press dims to .6 alpha + `select` haptic | Default; Pressed; Disabled (Faint, no press) | Section-head actions, `Edit payment`, `Again`, `Duplicate`, `Delete`, `Always`, `View the whole year ›`, `+ Add an autopay` |
| `InlinePill` | Height 30dp (26dp small in Autopay row), radius pill, padding 12dp (10dp small), label 12sp SemiBold (11sp small), single line. Variants: **Ink** (Paper text; default for `Mark paid`); **Ghost** (Paper fill, 1dp Line border, Ink text; `Resume`, `Skip`); **Due** (ClaySoft fill, ClayInk text; optional non-interactive status) | Press .96 + `select` haptic; dims to .88 while pressed; min target 48dp around | `Mark paid`, `Resume`, `Skip`, `Mark paid` quick action |
| `IconButton` | Circle 40dp (36dp small, 32dp compact in stepper docs), Paper fill + 1dp Line border or Wash variant (no border), 18dp Ink icon (17dp small), target ≥48dp. Press .94 + `select` haptic. Must have contentDescription; no toggled/selected icon-only buttons in v3.0 (use a toggle or chip instead). | Default; Pressed; Disabled (55% + Faint icon) | Search on Activity, close on sheets, stepper arrows, Receipt edit, Autopay add, calendar icon specimens |
| `Badge` | Static 22dp (or 26dp for Autopay hero) pill, padding 8dp, caps 10.5sp SemiBold +4% (11sp on 26dp). Variants: `Soft` (ClaySoft + ClayInk, attention/due), `Wash` (Wash + Muted, paused/done), `Ink` (Ink + Paper, "PAID" if needed). Non-interactive. | — | `DUE IN 2 DAYS`, `NEXT · IN 2 DAYS`, `PAUSED`, `PAID` |

**Button rules:** one primary per view; full-width in sheets/forms; never two filled Ink buttons side by side; never uppercase labels; never underline button text; never a Clay fill for a normal primary; keep the label verb-first (`Save payment`, `Edit payment`, not `Submit`). Avoid icon-only actions for anything destructive. Long labels ellipsize, never wrap to two lines inside a 54dp button (use a smaller concise label or 44dp with 2-line allowance if unavoidable).

### 3.2 `QuickActionRail` (Home)

```
[  +            |   ↙            |   ⇄          ]
[ Add payment   | Add income     | Autopay      ]
```
- Ink block, radius 20dp, height 70dp, full content width (350dp), `margin-top 12dp` under the hero card. Three equal items (`flex:1`), each centered vertically with 22dp Paper line icon and 12.5sp Medium Paper label, gap 6dp. 1dp vertical dividers at `rgba(248,239,229,0.15)`, 18dp top/bottom inset.
- **Actions:** `Add payment` → Add sheet (Expense default); `Add income` → same Add sheet with the `Income` segment selected; `Autopay` → the Autopay tab. Press: item dims to 0.6 alpha over 90ms, `select` haptic on tap; whole item is the target (≥ 70×48dp).
- Demoted to disabled / hidden when the ledger has no data? No — on first run the rail shows under the empty state's hero-less layout only if it helps start; see [05-screens.md](05-screens.md) §1. If shown in first-run state, only `Add payment` and `Add income` are active, `Autopay` still navigates to an empty Autopay screen with its zero state. Simpler spec: keep the rail visible in both populated and first-run Home.
- Never add a fourth item, a badge count, or a centred FAB inside the rail; the FAB lives in the bottom bar.

### 3.3 `Chip`, `ChipPicker`

- **Visual:** pill, height 36dp (32dp small; 30dp in docs-only specimens), horizontal padding 14dp (12dp small), Paper fill, 1dp `Line` border, 13sp/17 (12.5sp small) Medium Ink label, optional leading 14dp icon (plus for Again chips / dashed add; close 12dp for removable filter chips), 5–6dp gap. Selected: Ink fill, Ink border, Paper label — **font weight stays 500**. Disabled: 50% Paper opacity, Faint label. Dashed add variant (`+ Add label`): transparent fill, 1dp dashed LineStrong, Muted label, 500 weight.
- **States/motion:** press scale 0.96 spring (`PaperMotion.pressScale`), dims to 88%, colour crossfade 160ms, `select` haptic on tap; selected semantics (`Role.Checkbox` or `Role.Tab` for single-select pickers), state announced.
- **`ChipPicker`:** horizontally scrolling row (`LazyRow`/Row with `horizontalScroll`) of chips, 8dp gaps, 14dp top margin in forms, extends past the right edge of the 20dp content padding (scroll affordance). Single-select (Expense labels) or multi-select (filters). No wrap in the Add sheet; wrapping grid allowed only in filter sheets if needed.
- **Again chips on Home:** small 32dp chips, leading `+` in Muted (Ink/Paper when on Ink? Again chips are never selected; they are action chips, Paper + Line border, label `Zomato · ₹800` where amount is styled tabular). They repeat a past payment; label caps "AGAIN" with repeat icon sits to the left of the scroller. No close icon.

### 3.4 `SegmentedControl`

- **Track:** Wash, height 40dp (30dp small), radius 14dp (10dp small), 4dp inset (3dp small), width either full content width (Activity filter, Add sheet Expense/Income) or intrinsic with equal options (Columns | Calendar small, 158dp). Each option equal width; labels 13sp Medium (11.5sp small), single line, centred, padding 12dp horizontal; Muted when unselected, Paper on selected; **weight stays 500**.
- **Thumb:** Ink, radius 10dp (8dp small), height fills track minus inset; position animates over 200ms FastOutSlowIn (no overshoot) via offset; labels crossfade 160ms. `Role.Tab` + `selected` semantics on options; `select` haptic when the choice changes (not on re-tapping the current option).
- **Options:** 2–3 max; never truncate labels; if a third option's label is long, switch to chips or a dropdown sheet. Options are nouns/adjectives (`All`, `Expense`, `Income`, `Columns`, `Calendar`, `Expense`, `Income`), never verbs.

### 3.5 `LedgerToggle`

- 42×26dp pill, 3dp inset, 20dp Paper knob circle. OFF track `LineStrong`, knob left; ON track **Ink**, knob right; disabled 50% with Muted label. Knob animates 180ms; track colour crossfades 180ms; `toggle` haptic (TOGGLE_ON/OFF) on change; knob press scale 0.94 optional.
- Used in Settings (Autopay reminders, Haptics, App lock) and sheets (Reminder toggle, expense/income plan reminders, import options). The whole settings row's trailing area is the target; the row must be ≥ 48dp. Never use a checkbox or switch with another colour. Label is always visible to the left; the toggle never stands alone without a text label.

### 3.6 `StepArrows`, `MonthPickerPill`

- **`StepArrows`:** two 36dp Paper circles, radius 50%, 1dp Line border, 6dp gap, 17dp ChevronLeft/Right Ink icons; disabled direction at 55% opacity with Faint icon (no press). Used at the right of The Month and The Year top bars, and on Activity beside the month picker. The "next" arrow is disabled when the view is on the current month/year (arrows never navigate into the future; the month picker only lists current + months with payments per current behaviour). `tick` haptic (or `select`); contentDescriptions "Previous month"/"Next month", "Previous year"/"Next year".
- **`MonthPickerPill` (Activity):** 38dp pill, Paper fill, 1dp Line border, padding 14dp horizontal, label 14sp SemiBold Ink (`December 2026`), trailing 15dp Muted ChevronDown, gap 6dp. Tapping opens the existing Jump-to-month sheet (`MonthPickerSheet`) restyled as a Paper `LedgerSheet` with a month list: month name 15sp Medium, right meta "₹12,400 · 24 payments" 12.5 Muted, small Clay dot for the current month, selected row gets Ink tinted row/check; the active row has `selected` semantics. Hit target ≥ 48dp. The picker lists the current month plus past months with payments (keep existing logic).

---

## 4. Inputs

### 4.1 `TextField`

- Height 52dp (grow for dynamic type), radius 14dp, Wash fill, 1.25dp transparent border, 14dp horizontal padding, text 14.5sp Medium Ink, placeholder Muted 14sp (`Add a note`, `Search payments`). Optional leading 18dp icon (Muted), optional trailing 15dp clear/close icon button with 48dp target.
- **Focused:** background Paper, border 1.25dp Ink, caret Clay 2dp wide, label/helper stays. **Error:** background Paper, border 1.25dp Clay, text unchanged, helper below in 11.5sp ClayInk Medium (`Add an amount`, `Enter a merchant`), field gets error semantics; never rely on border colour alone. **Disabled:** Wash 55% fill, Faint value. **Read-only/date-like fields** use `MetaField` instead.
- Focus ring is the border itself (no outer glow). On error, focus returns to the field or the primary button remains disabled with a plain-language helper; primary is disabled until the form is valid (as today).
- Labels are not placed inside standard TextFields; use a separate `Label` above the field in forms, or `MetaField` for the compact two-line pattern. Helper text below: 11.5sp Muted, 5dp top; error helper replaces it in ClayInk.

### 4.2 `MetaField` (Paid to / When)

- Height 50dp in the Add sheet (56dp where there is room), radius 14dp, Wash fill, padding 0 14dp, two-line column vertically centred with 2dp gap: `fl` 8.5sp Plex Mono Medium caps +8% Muted (or `labelSmall` in pure Sans if Mono is too dense at small sizes; boards use Mono) + value row 13.5sp Medium Ink, single line, optional trailing 13dp Muted ChevronDown or a small icon.
- Whole field is one button with a ≥48dp target; contentDescription combines label + value ("Paid to, Swiggy"). Tapping `Paid to` opens the remembered-merchant editor/suggestions (suggestions strip appears below as chips or a small inline list; keep "remembered" caption in its reserved slot below the two fields so layout never jumps); tapping `When` opens the existing `WhenPickerSheet`. Focused state mirrors TextField (Paper fill + Ink border). Error state can show Clay border + inline helper if validation ever requires it.
- In the Add sheet, the two fields sit side by side (`1fr 1fr`, 10dp gap) under the label chips; below them the `RememberedCaption` row: 5dp Ink dot + 11.5sp Muted "Remembered · Swiggy is saved as Food" (reserved 15dp line; when nothing is remembered, the slot shows nothing or a quiet hint, never collapses in a way that shifts the keypad — reserve the height).

### 4.3 `NoteChip` / note line

- Centered under the amount: 38dp tall, radius 12dp, Wash fill, padding 0 14dp, optional 14dp Muted `Edit` pencil icon (or a plus when empty), gap 7dp, text 13.5sp Medium Ink (placeholder state: `+ Add a note` in Muted 13.5sp or ClayInk? Use Muted text with a ClayInk plus? Simpler: placeholder `+ Add a note` in Muted, plus glyph in Muted; caret when editing is Clay). The chip width wraps content, max 314dp, ellipsize after one line.
- Behaviour unchanged: tapping the note/placeholder opens the note editor inline/`NoteSheet` restyled; entering text focuses the note field and the block keypad gives way to the system keyboard; Done commits; empty note hides the chip and restores the placeholder. Note-first layout stays **directly under the amount** and above label chips (the order is part of the product's speed).

### 4.4 `AmountField` (in Add sheet)

- Centered 46sp `sheetAmount` (Plex SemiBold, −4% tracking, Ink; rupee 60%/500/72%), with a 2dp wide, 36dp tall Clay caret immediately after the digits (blinking only while editing). Zero state shows `₹0` with the amount in Muted (or current `AmountZero` equivalent; use Muted, not Faint) so the placeholder doesn't look like a real balance. No underline, no box, no currency spinner.
- Tapping the figure or caret switches the input mode to the system number keyboard **in place** (the block keypad hides and the number keyboard appears; the rest of the sheet stays put). Tapping outside/dismissing returns to block keypad mode. Block keypad `Money.applyKey` rules remain exactly as implemented (leading zeros, one decimal, max digits, long-press backspace clears to 0, `.` allowed with 2 decimal max? keep existing Money logic). Backspace/digits press effect: key cell fades 0.88 for 90ms, no ripple, `key` haptic. Amount text can shrink to 0.8× if > 7 digits; never wraps.

### 4.5 `Keypad`

- Layout: 3 columns × 4 rows (`1 2 3 / 4 5 6 / 7 8 9 / . 0 ⌫`), full inner width of the sheet body (350dp), keys 49dp tall (48dp in compact docs), each key centered: digits 24sp Plex Medium, tabular (`keypadDigit`); backspace 22dp `Backspace` icon Ink. No key fills/boxes. Hairline dividers inside each key: vertical 1dp `Line` at the right edge of columns 1–2, top 14dp/bottom 14dp inset; horizontal 1dp `Line` at the bottom of rows 1–3 across each cell (giving an EasyPay-like hairline grid when seen together). The keypad background is Paper (the sheet); in demos put it on a Paper card with 1dp Line border/18dp radius.
- Behaviour: press scale 0.96 + `key` haptic on down; long-press backspace clears amount with `settle` haptic and a tiny label change? Keep existing long-press clear. Keys disabled when editing the note or amount through the system keyboard (hidden). Accessible labels: "1", "2", … "decimal point", "backspace"; contentDescription "Clear amount" on backspace long-press action.

### 4.6 `SearchField` (Activity)

- 44dp height, radius 14dp, Wash fill, padding 0 13dp, gap 9dp, 18dp Muted Search icon, text 14sp Regular Ink, placeholder Muted "Search payments", optional trailing clear icon button (15dp Close in a 48dp target) once text is non-empty. Focused state: Paper fill + 1.25dp Ink border (same as TextField). Used only inside Activity when the search icon is tapped; the page title row becomes `[SearchField][Cancel link]` — search is closed by Cancel or system back; back first closes search, then navigates (existing behaviour). Results list reuses day-grouped rows; empty search state uses Quiet mark + "No matches." + "Try a merchant, a note, a label or an amount." and counts as zero state.

---

## 5. Navigation

### 5.1 `BottomBar` + `Fab`

```
┌────────────────────────────────────────────────┐  ← Paper, top corners 24dp, top hairline Line
│  ⌂ Home   ▣ Activity   ( + )   ⇄ Autopay   ⚙ Settings │  ← 66dp row
│                   ▔▔▔▔▔▔▔▔▔                    │  ← 4dp gesture pill, 15dp inset
└────────────────────────────────────────────────┘
```
- **Container:** Paper fill, top corners 24dp, 1dp top `Line` hairline, no shadow; height = 66dp row + 15dp inset for the 112×4dp gesture pill + 2dp; grid columns `1fr 1fr 62dp 1fr 1fr`, padding 0 6dp. Hosted at the bottom of the NavHost so it stays anchored on tab screens only.
- **Tab item:** 64dp tall touch area (width ≥ 58dp), column centered: 22dp `LedgerIcons` icon + 10.5sp/12 Medium label, 2dp gap, then 4dp Clay dot (2dp top margin). Active: icon + label Ink, dot Clay (opacity 1, scale-in via `PaperMotion.dotPop` spring); inactive: icon + label Muted, dot transparent. Label weight stays 500 in both states. Press dims via `tap` alpha + `select` haptic on activation. `Role.Tab`, `selected` semantics, contentDescription = label; re-tapping the active tab fires the existing scroll-to-top/search-close event (keep `TabReselect`).
- **FAB:** 46dp circle, Ink fill, 22dp Paper Plus icon (stroke 2.1 optical), centred in the 62dp middle column, sits on Paper with no shadow. Hit target 56dp. Press scale 0.94 fast, under-damped release (existing `fabPress`/`fabRelease`), `select` haptic; opens Add payment sheet. Semantics: "Add payment", Role.Button.
- **Tabs:** Home, Activity, `+`, Autopay, Settings (order fixed). No icon-only tabs. No badges/counts on tabs in v3.0. On tab switch, content fade-through 90/210ms; do not replay hero/chart entrance animations on return unless data/year changed (see Motion).
- **Pushed screens** (Month, Year, Receipt, Budgets, Categories, Rules, Recently deleted) **do not show the bar.** Use `PushedTopBar` and end with a 22dp safe area + gesture pill. Sheets/dialogs overlay the bar with scrim.

### 5.2 `PushedTopBar`, `StepArrows`, `MonthPickerPill`

Specified in §1.3 and §3.6. Key rules: 40dp back circle always top-left; title 22sp SemiBold; at most one trailing action cluster (stepper or single icon button); hit targets 48dp; contentDescriptions "Back", "Edit payment" (Receipt), etc.

### 5.3 `PageHeader`

Specified in §1.2. Tab screens only. No eyebrow, no subtitle, no date.

---

## 6. Overlays, feedback & quiet states

### 6.1 `LedgerSheet` (sheet frame used by all sheets & pickers)

- **Structure:** Material `Dialog` (not inline overlay) with scrim `Ink 46%` fading with drag progress; Paper panel anchored to the bottom; top corners 28dp; content column: `handle` 36×4dp LineStrong centred, 9dp top margin, 2dp bottom; header row `padding: 6dp 20dp 0` with 20sp/26 SemiBold title left and 36dp Wash `IconButton` close circle (15dp Close icon) right; body padding `0 20dp`; bottom padding 22dp + navigation inset. Full-height sheets (WhenPicker, MonthPicker, Export, Reminder) may scroll inside the body; the primary button, when present, is pinned above the bottom padding (full-width 54dp Ink). Add payment sheet has no pinned footer — its primary `Save payment` sits directly under the keypad with 6–10dp gap and scrolls with the content if the sheet is short on space.
- **Behaviour (unchanged, restyled):** spring rise on open; drag-to-dismiss from the handle with rubber-band (whole panel for picker/export/reminder sheets as currently implemented); dismiss commits at 28% of height or on fling; `threshold`/`handle`/`settle` haptics; predictive back that tracks the finger on Android 14+; scrim alpha follows progress; tapping scrim dismisses unless the sheet is mid-save. No ripple.
- **Content rules:** body controls follow the kit — `SegmentedControl` 40dp at top of the Add sheet; `TextField` / `MetaField` for inputs; `ChipPicker` for labels/cadences; `LedgerToggle` for switches; `PrimaryButton` for the single primary action; `SecondaryButton`/`Link` for alternatives; `ConfirmDialog` for destructive confirmations (not a sheet). Title is a verb phrase (`Add payment`, `Edit note`, `New merchant rule`).

### 6.2 `ConfirmDialog`

- Paper card, radius 22dp, padding `17dp 18dp 16dp`, 1dp ink-at-5% edge, shadow 24/60, max width 300dp (252dp in the kit specimen), centred; scrim Ink 46%. Title 17–20sp SemiBold (`Delete this payment?`, `Clear all recently deleted?`), 6dp gap, body 12.5–14sp/18–21 Muted ("Swiggy · ₹320 · Today. You can undo this for a few seconds after it goes."), 14dp gap, action row 8dp gap: `SecondaryButton` small 40dp "Cancel" (flex 1) + `DangerButton` small 40dp "Delete" (ClayInk fill, Paper text) for destructive confirmations, or Primary Ink + Secondary for positive confirmations. Scrim tap cancels; back cancels; opening fade/rise 6dp + scale 0.98→1 over 220ms; exit 160ms. Cancel is the default focus for TalkBack; the destructive button is never the first/auto-focused action.
- Every destructive action is either confirmed here or immediately undoable via snackbar; where existing behaviour has both (delete → confirm → Undo), keep both.

### 6.3 `SnackbarHost`

- Ink bar, radius 14dp, padding `11dp 13dp`, margin 12dp horizontal from screen edges (or bottom-anchored 12dp above the tab bar / gesture inset), min height 44dp (target 48dp), no shadow. Message 13.5sp/18 Medium Paper; optional action at right 13.5sp/18 SemiBold `OnInkAction #F2C9B8` (`Undo`, `Choose folder`, etc.), hit target ≥ 48dp with 12dp separation from message text. One snackbar at a time; new snackbar replaces the old; action is always Undo for reversible mutations. Duration: 2.5s without action; with an action keep visible long enough to act (4–5s) and pause while a screen-reader/TalkBack accessibility action is available; existing snackbar queue/Undo behaviour in `MainViewModel` stays. Motion 240ms rise/fade from 12dp; swipe-to-dismiss horizontally. Snackbar floats above the bar; in pushed screens or sheets, above bottom inset (or above the sheet's primary button if the sheet is open — implement as a Box overlay at the top of the screen content if needed; do not cover the primary action or the keypad). If snackbars currently show inside the sheet's scrim layer, keep them on top of the scrim at 12dp above the bottom inset.

### 6.4 `EmptyState` / `EmptyBlock`

- Centered column inside 20dp content padding, top spacing 34–38dp optional inside a zero screen; ledger mark (`Quiet` or context mark, 126×78dp on phone, visual) → 18–20dp gap → title 20sp/26 SemiBold (or `zeroTitle` 20–28; use 20sp for section-level empties, 28sp for full-screen `zeroTitle`? To keep consistent: **full-screen zero title 28sp / section zero title 20sp**; boards show the home zero line "A quiet start." at 28sp) → 8dp gap → body 14.5sp/22 Muted centered, max 2–3 lines, max width ~280dp → 16dp gap → optional `Link` (Ink 14–15sp SemiBold, e.g. `+ Add your first payment`, `+ Add an autopay`) or `PrimaryButton` if the empty state is the main action (e.g., zero budgets might offer a Primary "Set a budget" full width; keep it minimal).
- No italics, no caps, no lozenge ornament, no hairline rules. Copy stays Paper Ledger's ("A quiet start.", "A quiet month.", "A quiet year.", "Nothing planned yet.", "No matches.", "Nothing here yet." etc.). Every empty state offers the most relevant next step when one exists, and never blames the user. Do not show a zero-filled chart, a zero donut, or an empty table behind the mark.

### 6.5 `Tooltip` (chart tooltip; see also [04-analytics.md](04-analytics.md) §3.5)

- Ink, radius 10dp, padding `6dp 9dp 7dp`, no shadow; optional eyebrow in Plex Mono 500 9sp uppercase at 70% Paper ("MON · 14 DEC"), then value line 11.5sp/14 SemiBold Paper ("₹1,489 · 2 payments") with tabular digits; 9dp rotated Ink caret; 140ms fade+4dp rise; sits 10dp above the selected column, horizontally centred and clamped to the plot's inner bounds (shift the caret, not the tooltip, when clamped); flips below the bar when there is not enough room above. One tooltip at a time; dismissed by tapping elsewhere, selecting again clearing state, scrolling the card out, or after 4s. Hover-only tooltips do not exist (touch-first). Non-text/decoration: the chart's summary + selected state are announced for TalkBack; tooltip itself is `clearAndSetSemantics` or merged into the selected item's live region.

---

## 7. State cheat-sheet (condensed from board 04)

| Component | Default | Pressed | Focused / selected | Disabled | Motion & haptic |
|---|---|---|---|---|---|
| Primary button | Ink fill, Paper 15sp label, 54dp, r16 | scale 0.985, 8% lighter | — | Ink 12%, Muted label, no press | press spring; `confirm` on release |
| Secondary button | 1.25dp Ink outline on Linen | Wash flash behind outline, scale .985 | — | outline 30%, Muted label | scale .985; `confirm` |
| TextLink | Ink 13.5sp SemiBold (+chevron) | dim to .6 | — | Faint, no press | tap dim; `select` |
| InlinePill | 30dp Ink pill or ghost; 12sp SemiBold | scale 0.96, dim .88 | — | 50%, Muted | spring; `select` |
| Chip | Paper pill, Line border, 13sp Medium | scale 0.96, dim .88 | Ink fill, Paper text (weight stays 500) | 50%, Faint label | 160ms fade; `select` |
| Segment | Wash track, 40dp, Muted labels (500) | thumb dims .88 | Ink thumb, Paper label (500), r10 | track 50%, Faint, no thumb move | thumb 200ms no overshoot; `select` |
| IconButton | 40dp Paper circle or Wash, 18dp icon | scale 0.94, dim | — | 55% + Faint icon | spring; `select` |
| Toggle | OFF LineStrong track, knob left | knob scale .94 | ON Ink track, knob right | 50%, Muted label | 180ms knob; `toggle` |
| TextField | Wash fill, Muted placeholder, r14 | — | Paper fill, 1.25dp Ink border, Clay caret | Wash 55%, Faint value | border 120ms; `key` per char |
| MetaField | Wash fill, Mono caps label + 13.5sp value | dim .8 | Paper + Ink border when edited inline | Wash 55%, Faint | tap; `select`/`tick` |
| Keypad key | Paper + hairline, 24sp Medium | scale 0.96, fade .88 | — | hidden (not disabled) | spring; `key` on down |
| List row | Paper, 60dp min, tile + text + amount | 0.56 alpha while held (via `tap`) | — | optional 50% (paused rows use Muted, still tappable) | tap dim; `select` if navigates |
| Tab | 22dp icon + 10.5sp label Muted, no dot | dim .56 while held | Ink icon/label + 4dp Clay dot | — | dot pop spring; `select` |
| ToggleSheet handle | 36×4 LineStrong on Paper r28 | drag follows finger with rubber-band | — | — | `handle`/`threshold`/`settle`; predictive back |

---

## 8. Component acceptance checklist

- [ ] No v2 component listed as retired remains in UI code: no `Dateline`, `OrnamentRule` usage, `QuietLink`, `PushedTopRow`, `InkRule` section use, serif families/italic tokens, caps button labels, Clay selected chips, Clay toggles.
- [ ] Every button/chip/segment/tab label is sentence case, Plex Sans, weight 500 (chips/labels/tabs) or 600 (buttons/links), stable weight between states.
- [ ] Every interactive piece has a ≥48dp target inside a 4dp-grid layout; every icon-only action has a contentDescription; every chart and toggle has semantics.
- [ ] Every component's pressed/selected/focused/disabled state matches §7 and supports the system reduced-motion setting and Haptics off.
- [ ] No ripple: press feedback is scale/dim + haptic on all custom controls, and no Material default button/checkbox/switch/chip is used visually.
- [ ] Card usage: at most one layer of Paper inside Linen + one Wash well inside a card; no shadows except sheets/dialogs; no new colours outside the token table.
- [ ] Long content, long merchant names, 200% font scale and huge amounts (`₹99,99,999`) do not clip or push actions off-screen.
