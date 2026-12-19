# Paper Ledger v3 — "Linen & Ink"

**Status: design proposal · 19 December 2026 · no production code changed yet.**
Baseline in the app today: the shipped editorial app on `main` (`ee4f416`). This folder is the rethink you asked for after pointing at the Dribbble shot [EasyPay: E-Wallet Digital Payment App](https://dribbble.com/shots/26807768-EasyPay-E-Wallet-Digital-Payment-App).

> A minimal rebuild: warm linen canvas, crisp white Paper surfaces, bold IBM Plex Sans instead of Newsreader + Inter, one clay signal, white cards with soft corners, and analytics that are columns, rings, ribbons, calendars and capsule bars rather than hairlines.

**Read the visual boards first** — every board is a self-contained HTML file (fonts are embedded, no network needed). Open any file in a browser:

| Board | File | What it shows |
|---|---|---|
| 01 | [Home & The Month](boards/01-home-month.html) | The direction on the two main money screens |
| 02 | [The Year & Analytics Kit](boards/02-year-analytics.html) | 12-month columns, daily tooltip state, spend calendar, split bar, ranked bars, chart rules |
| 03 | [Foundations](boards/03-foundations.html) | Type scale, full colour palette with contrast notes, radii, icons, ledger marks, motion, EasyPay translation |
| 04 | [UI Kit I — actions, selection, inputs](boards/04-ui-actions-inputs.html) | Buttons, quick-action rail, chips, pills, segmented control, toggles, fields, meta fields, keypad, state cheat-sheet |
| 05 | [UI Kit II — lists, navigation, feedback](boards/05-ui-lists-overlays.html) | List cards, tiles, bottom bar, pushed top bar, dialog, snackbar, callout, empty state, tooltip, sheet frame |
| 06 | [Activity & Add payment](boards/06-activity-add.html) | The logbook and the logging sheet in keypad mode |
| 07 | [Autopay, Receipt & Settings](boards/07-autopay-receipt-settings.html) | The supporting screens, including the ticket-style receipt |

The written specification lives next to the boards:

| Doc | Read it for |
|---|---|
| [01-principles.md](01-principles.md) | Why this direction, what EasyPay actually does, principles, voice and a noise budget |
| [02-foundations.md](02-foundations.md) | Exact colour, type, spacing, radius, elevation, icon, illustration, brand, motion, haptic and accessibility tokens |
| [03-components.md](03-components.md) | Every UI component: anatomy, sizes, states, motion, haptics and what it replaces |
| [04-analytics.md](04-analytics.md) | The data-viz system, every chart's exact spec, interactions, edge cases and domain mapping |
| [05-screens.md](05-screens.md) | Screen-by-screen layouts, copy, empty states, sheets, lock screen, widget and system surfaces |
| [06-implementation-plan.md](06-implementation-plan.md) | How this lands in the codebase, phased, with tests, acceptance checklist, risks and open questions |

---

## The direction in one page

### What was wrong with the last attempt

- **Typography felt weak.** Two voices (Newsreader serif + Inter) meant a literary serif doing money, titles and italic notes while Inter did everything else. The result read as "styled paper" more than a confident, modern money tool.
- **Analytics were just lines.** Daily spending, category shares, committed spending, month rows and merchants were all 2dp hairlines. They were tasteful but told no story at a glance.
- **Components were implicit.** Most "controls" were one-off pieces: text tabs, dotted underlines, a bespoke chip, a bespoke keypad. There was no kit to point at, extend or test consistently.

### What we take from the EasyPay shot

The shot is by NICKELFOX (interface: C Muthu Krishnan; motion: Akanksha Verma). It is a payments concept, not a ledger, so we borrow **how it looks and behaves**, not its flows:

- **Two-tone discipline:** linen `#F9EFE5` and pure black, with crisp near-white surfaces and cool greys. No gradients, no coloured cards.
- **Confident IBM Plex Sans headings:** big, bold, tight-tracked amounts and section titles; a 3-up solid black action bar; soft-rounded white cards.
- **Simple tactile components:** full-width black buttons, pill chips, a hairline 3×4 keypad on a white sheet, a receipt with a perforated fold and notches, line icons on a clean tab bar with one heavy black circle.
- **Personality held back:** the doodles live on the presentation board and in one promo card, not across the working UI.

### What Paper Ledger keeps

- Every feature and flow already shipped: local-only Room ledger, Home, Activity (+ search, jump-to-month), Add/Edit payment, The Month, The Year, Receipt, Autopay (cadences, paused, Done, Mark paid), Budgets, Savings target, Categories, Rules, insights, templates, Export CSV/JSON, CSV import, automatic backup, restore, Recently deleted, app lock, reminders, compact 2×2 widget, Quick Settings tile, shortcuts.
- `Long` paise everywhere, Indian grouping, single `:app` module, package `com.paperledger`, manual DI, offline with no `INTERNET` permission, no accounts, no cloud, no dark mode, no image generation.
- The warm, quiet voice: *"A quiet start."*, *"Committed & everyday"*, *"Who you paid"*, *"Sam · last month"*. Clay stays as the single warm accent, now used as a signal rather than as a series colour everywhere.

### What changes

| Area | Today (v2 editorial) | Proposal (v3 Linen & Ink) |
|---|---|---|
| Canvas & surfaces | Cream `#F6F4EF`, paper `#FCFAF6`, rules not cards | Linen `#F8EFE5`, Paper `#FFFDFA` cards with radius 22, Wash `#F2E7DB` wells; flat, no shadows |
| Accent | Terracotta `#A84C2E` on selected chips, toggles, links, bars | Clay `#B14E2C` is a signal: today, active tab dot, series 2, over/negative, danger. Selection and primary actions are **Ink** |
| Type | Newsreader serif + Inter, italic metas, tracked caps buttons | **IBM Plex Sans** 400/500/600 everywhere + **IBM Plex Mono** 400/500/600 for chart ticks and tiny data tags. Sentence-case buttons, tight display tracking, tabular digits by default |
| Type scale | Many ad-hoc serif sizes | One documented scale: 52 hero, 30 page title, 22/20 pushed/sheet, 17 section, 15 row, 12.5 meta, 11 label, 10.5 mono |
| Analytics | 2dp lines and hairlines | Daily columns with average + tooltip, spend calendar, 12-month columns, donut, share ribbon, allocation bar, split bar, pace meter, target meter, ranked capsule bars, stat strips/tiles — **no line charts** |
| Navigation | Text tabs + ink `+`; pushed screens keep the bar | Paper bar with icon + label tabs, Ink `+`; **pushed screens drop the bar** and use a 40dp back circle |
| Buttons | Ink, caps 11.5sp, radius 16 | Ink primary 54dp, radius 16, 15sp SemiBold sentence case; 1.25dp Ink outline secondary; Clay Ink danger |
| Inputs | Dotted underlines, bespoke keypad | Wash soft fields radius 14 with clear focus/error; two-line MetaFields; hairline keypad (EasyPay-style) on a Paper sheet |
| Icons | Custom Canvas glyphs | One 24dp line-icon set as vectors (1.75dp stroke, round caps), 20+ icons, labels always alongside |
| Illustration | Lozenge ornament + italic zero lines | Three restrained "ledger marks" (open ledger, padlock, saved receipt) in zero/lock/restore states only |

### Invariants the implementation must not break

- **Privacy:** no `INTERNET` permission, no accounts, no analytics SDK, no network calls. Everything stays on the device.
- **Data:** Room remains the source of truth; `Long` paise; schemas and migrations untouched. No schema change is required by this proposal.
- **Behaviour:** undo snackbars, predictive back, sheet drag physics, reminder scheduling, auto-backup honesty, app-lock grace and widget caching stay as shipped.
- **Budget tone:** budgets stay quiet meters and plain-language projections. Clay marks "over" as information, never as an alert, red badge or push notification.
- **Accessibility:** AA contrast for text, 48dp touch targets, spoken summaries for every chart, no colour-only meaning, haptics respect the in-app toggle and system settings.

---

## How we got here (reference notes)

- **Reference:** [EasyPay: E-Wallet Digital Payment App — NICKELFOX on Dribbble](https://dribbble.com/shots/26807768-EasyPay-E-Wallet-Digital-Payment-App). Five screens in the shot: Login, Home, Send Money keypad, Transfer Receipt, plus a motion piece. The designer's own notes name `#000000` black and `#F9EFE5` linen, **IBM Plex Sans Medium/Semibold** for headings, Roboto for body, and doodle illustrations as the minimal recipe.
- **What the reference actually uses inside the phones:** a cool `#F8F8F8` canvas, white cards (radius ≈ 8–10px in the shot, softer here at 22dp), a solid black 3-up action bar, a 4×2 service grid, one pastel promo card, a 3×4 keypad with hairline separators and black Send, and a white receipt card with a dashed fold and side notches.
- **Deliberate translations:** we warm the canvas to Linen and soften radii; we replace the payments-only "available balance" hero with the month's spending; we add our own Clay signal; we keep text labels in the tab bar; and we trade the shot's doodle wallpaper for three small line still-lifes used only when the screen has nothing to say.

## Decisions requested before implementation

1. **Direction:** approve "Linen & Ink" as the v3 visual direction.
2. **Fonts:** replace Newsreader + Inter with **IBM Plex Sans 400/500/600 + IBM Plex Mono 400/500/600** (six static TTFs, SIL OFL 1.1, about 1.15 MB; net smaller than today's twelve font files, ~5.1 MB).
3. **Clay's role:** confirm Clay should work as a *signal* (today, active dot, series 2, over/danger) rather than as the fill for every selected chip and toggle (v2 behaviour).
4. **Pushed screens:** confirm The Month, The Year, Receipt, Budgets, Categories, Rules and Recently deleted should drop the bottom bar and rely on the back circle (more room for charts, less clutter).
5. **Ledger marks:** confirm the three quiet line marks are welcome in empty/lock/saved states — no mascots, no promotional cards, no doodle wallpaper.
6. **Rollout:** after approval, implement in three milestones (foundations + Home/Activity/Add → Month/Year + analytics + remaining screens → system surfaces + polish + APK), or ask for a single all-at-once pass.

*No production code, fonts, resources or README claims were changed by this proposal. The boards and these documents are the deliverable; they are committed under `design/` for review.*
