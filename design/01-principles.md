# 01 · Principles — why "Linen & Ink"

This document is the argument behind the boards. Read it if you want to know *why* the proposal looks the way it does and what rules should settle future design arguments.

---

## 1. The brief, in the user's words

> "Design of this https://dribbble.com/shots/26807768-EasyPay-E-Wallet-Digital-Payment-App looks good. Can you make me more design docs on that with regards to this? I want minimal aesthetic better font and typography current ones not good. The analytics is just lines now I want better. I want UI components."

Three complaints about the shipped v2 editorial app, three things to fix:

| Complaint | What it means in practice | Where this proposal answers it |
|---|---|---|
| "Minimal aesthetic" | Less ornamental voice, fewer competing accents, cleaner surfaces, black doing the structural work, colour only as a signal | [02-foundations.md](02-foundations.md) colour, shape and elevation; boards 01–03 |
| "Better font and typography — current ones not good" | Retire the serif + Inter pairing and the italic/caps mannerisms; use one confident, modern, well-drawn family with a proper scale and real tabular figures | [02-foundations.md](02-foundations.md) §2; [03-components.md](03-components.md) text atoms; board 03 |
| "Analytics is just lines now, I want better" | Replace every 2dp share bar / pulse / hairline with a deliberate chart vocabulary that is still minimal | [04-analytics.md](04-analytics.md); boards 01–02 |
| "I want UI components" | A named, specified, stateful kit that covers every control on every screen, including sheets, overlays and system surfaces | [03-components.md](03-components.md); boards 03–05; [05-screens.md](05-screens.md) |

And a reminder of what the project already got right and should not lose: it is a private, offline, local-only ledger with a warm voice and careful behaviours (Undo, predictive back, honest failures, quiet budgets). This is a **visual and component-system redesign**, not a product reset.

---

## 2. What the EasyPay shot actually does

Reference: **EasyPay: E-Wallet Digital Payment App**, NICKELFOX on Dribbble, shot `26807768`. The presentation board shows a login screen, a home screen, a send-money screen with a keypad, a transfer receipt and a short motion loop.

### 2.1 What is in the shot

**The board around the phones**

- Linen `#F9EFE5` ground with a faint, hand-drawn doodle pattern (receipts, coins, cards, lightbulbs).
- Black line illustrations of people; a pink accent on the word "AND" in the closing board.
- Brand colours called out as Linen `#F9EFE5` and Black `#000000`; base greys `#7F8790`, `#8F92A1`, `#F8F8F8`.
- Type sheet: **IBM Plex Sans Medium / Semibold** as the display and heading face; Roboto Regular / Medium as the body face.

**Inside the four screens**

| Screen | What is visible |
|---|---|
| Login | Centred logo + illustration, "Easy Online Payment" in bold Plex, short grey sub-copy, solid black rounded `Login` button over an outlined `Sign Up` button, both full width. |
| Home | Near-white `#F8F8F8` canvas. Small logo + "EasyPay" wordmark left. Greeting + available balance on one row (amount 22px SemiBold). A **solid black 3-up action bar** (Top Up / Send / Withdraw) with white line icons and tiny labels, radius ≈ 8px. A white 4×2 **service grid** (Internet, Water, Electricity, TV Cable, Vehicle, Rent Bill, Invest, More) with black line icons, tiny pastel fills and 11px labels. A pink promo card with a doodle. Bold section title "Recent Transaction" with "See All" at right; a white row card with a circular avatar tile, name, muted date and right-aligned tabular amount. Bottom bar: white, five line icons, the centre one a solid black 40px circle (QR); active Home icon has a small dot beneath; icons only, no labels. |
| Send Money | Linen top half with a circular illustrated avatar, recipient name + masked number. White bottom half with a large bold amount, a hairline rule, then a **3×4 keypad**: hairline separators, no key boxes, digits 24px+, bold, dotted decimal, backspace icon. A wide solid-black `Send` button at the bottom. |
| Transfer Receipt | Title row with back chevron + bold title; a white ticket card with illustration, "Transfer Success" (bold Plex), grey description, huge amount, a **dashed fold rule with side notches**, small label "Recipient", a soft grey recipient tile, solid black `Done` button, then a plain underlined text link "Transfer more money". |

**What repeats across every screen**

1. **Two tones and white do almost everything.** Linen, black, near-white, grey. Colour is reserved for a doodle or a single promo card.
2. **Heavy black is a structural material**, not an accent: the action bar, every primary button, the selected bottom-bar centre, the page title. One or two big black blocks per screen anchor the eye.
3. **Contrast comes from weight and scale, not ornament.** Bold 20–28px Plex titles, 22–40px SemiBold amounts, 10–12px grey labels. No italics, no letter-spaced all-caps, no serif.
4. **Shapes are soft but flat.** Rounded buttons, pills, rounded cards. No gradients, no glass, no big drop shadows on content, no coloured card stacks.
5. **Generous horizontal margins** (≈ 20px on a 390px phone), with tight, orderly lists inside.
6. **Controls look like what they are.** Black button = the action; outlined button = the alternative; keypad keys are type on hairlines, not boxes.
7. **Doodles stay out of the way.** The illustrated people live on the presentation board and in one promo card; the working UI uses simple line icons.

### 2.2 What we take, and what we deliberately leave

| EasyPay cue | In Paper Ledger v3 | Left behind, and why |
|---|---|---|
| Linen + black, white cards | Linen `#F8EFE5` canvas, Paper `#FFFDFA` cards, Ink `#0C0C0D` buttons, bars and headline type | Doodle wallpaper, pink promo card, pastel service tiles. A ledger for real money stays calm; a promo card would be noise and would invent a feature that does not exist. |
| IBM Plex Sans headings | **Plex Sans everywhere** (400/500/600) + **Plex Mono only for chart ticks and tiny data tags**. Tight display tracking, sentence-case buttons. | Roboto as a second family, and all-caps buttons/serif italics from v2. One family + one data face is more coherent and easier to tune. |
| Solid black action bar | **Quick-action rail** on Home with three real actions: Add payment, Add income, Autopay. | Wrapper actions we do not have (Top Up, Withdraw, Send). Every pixel of the rail must trigger a real flow. |
| Pill buttons & rounded cards | Ink primary `Save payment` (54dp, radius 16), 1.25dp Ink outline secondary, Clay Ink danger, 22dp Paper cards and 14dp Wash wells. | The hard 8px corners of the shot, and heavy shadows. Softer radii match the Paper Ledger warmth without becoming bubbly. |
| Hairline keypad on white | **Hairline 3×4 keypad** on a Paper Add-payment sheet (digits 24sp Medium, 49dp rows, no boxes, long-press backspace clears). | A custom keypad only for the name "Send Money". Our sheet also keeps block/system keyboard switching and the note-first flow. |
| Receipt ticket with dashed fold and notches | **Ticket-style Receipt**: Paper card, radius 24, dashed fold with 22dp notches cut to Linen. | A full-bleed success illustration. Receipts are records, not celebrations; the Quiet ledger mark only appears in zero/lock/saved moments. |
| Icon-only bottom bar with a heavy centre circle | **Paper tab bar** with icon + label tabs, a 4dp Clay dot on the active tab and an Ink 46dp `+`. | Icon-only navigation. Four destinations need names; the shot's QR icon would be an ambiguous action in a ledger. Pushed screens drop the bar entirely. |
| Hand-drawn illustrations | Three restrained **ledger marks**: open ledger with clay ribbon, padlock, saved receipt. Used only when the screen has nothing else to say. | Mascots, promo art, decorative doodles in populated UI. |
| Dashed utility lists and thin bars | White grouped lists, 40dp tiles, 8dp capsule bars, donut, share ribbon, columns, calendar, pace meter. | "Analytics" as hairlines (also v2's weakness). |

### 2.3 What was wrong with v2 (named honestly)

- **Two typographic voices doing overlapping jobs.** Newsreader serif carried page titles, every amount, italic captions, section metas and zero-state lines; Inter carried labels, buttons, names and metadata. Italics and letter-spaced caps were constantly signalling "editorial". On a small screen it read as decoration laid over a utility app.
- **"Rules, not cards" flattened everything.** Without surfaces, the month's spend, today's list, upcoming bills and a chart all sat as equal-weight lines on one cream field. Hierarchy relied on tiny spacing and font switches.
- **Accent and selection were conflated.** Terracotta filled selected chips, toggles, active tabs, share bars and budget over-runs. When one colour means "selected", "warning", "today" and "top category" at once, it stops meaning anything.
- **Analytics stayed at the wireframe stage.** Bars were 2dp hairlines, so you could see "some share" but not shape, pace, distribution or comparison. There was no donut, no calendar, no multi-series chart, no tooltip.
- **Masthead polish was not the problem; the system underneath was.** Adding a double rule and italic metas made v2 more consistent with itself, but it could not make the typography feel modern or make a 2dp line behave like a chart.

---

## 3. The ten principles of Linen & Ink

Each principle is a decision rule. When two designs conflict, the higher principle wins.

### 1. One number leads.

Every money screen has a single hero amount in 52sp Plex SemiBold, Ink, tabular (`₹12,400`). Everything else is smaller than the hero. The rupee sign drops to 60% size and Medium weight at 72% opacity so the digits stay the subject. No second number competes at the same scale.

*Failure mode:* a promotional badge, a second card with an equal-sized amount, or an illustration larger than the number.

### 2. Ink does the work; Clay is a signal.

Black is not just text colour. It is the primary button, the quick-action rail, the selected chip, the segmented thumb, the active bottom tab, the FAB, the keypad digits, series 1 in every chart. **Clay (`#B14E2C`) is reserved** for:

- today's column / "current" bar, and the active tab's 4dp dot;
- series 2 in charts (second category, "spent" side of an allocation, "everyday" side of a split);
- over-budget / negative / "bad" delta, and destructive emphasis (Delete link or Clay Ink danger button);
- the 2dp text caret in the Add sheet;
- the ribbon inside the Quiet ledger mark.

Clay is never a full-screen background, never a gradient, never a large card fill, and never a second text colour for ordinary links (links are Ink SemiBold). Small Clay text uses **Clay Ink** (`#963D20`) because Clay on Linen is only 4.6:1 and on Clay Soft 4.0:1; Paper text is never set on Clay (5.2:1 is borderline and looks chalky).

*Failure mode:* selected chips turning Clay, toggles turning Clay, or three different accent hues appearing on one screen.

### 3. Linen canvas, Paper surfaces, Wash wells.

- **Linen `#F8EFE5`** is the page. It is warm but quiet; all content floats on it.
- **Paper `#FFFDFA`** holds grouped meaning: the hero summary, a chart, a day's payments, an upcoming list, a sheet, the bottom bar. Cards are **flat**: radius 22dp, padding 18dp, a 1px ink-at-4.5% edge, no shadow.
- **Wash `#F2E7DB`** is a sunken well for data you interact with or fill in: chart plots, field fills, segmented tracks, monogram tiles, and Wash icon-button variants.
- **Ink `#0C0C0D`** is the only dark surface, and it is used as a block: quick-action rail, FAB, snackbar, tooltip, primary buttons.

A card is allowed only when it groups things the user thinks of together ("today's payments", "this chart and its controls", "this month's budget"). Decorative cards, cards inside cards (except the chart well), and stacked coloured cards are not allowed. A screen should read as **two to four Paper groups on Linen**, not a wall of tiles.

### 4. Type is the brand.

- **IBM Plex Sans** (400/500/600) is the voice of everything: values, names, labels, buttons, captions. **IBM Plex Mono** (400/500/600) is allowed only for chart ticks, axis labels, tiny data tags and the optional "LOCAL ONLY" mark. Mono is a measuring instrument, not a costume: it must not appear in body copy, buttons, chips or table names.
- **Sentence case** for buttons, chip labels, links, section titles and row names. Capitals only for micro labels (`SPENT THIS MONTH`, `MONTHLY BUDGET`, `PLAN`, 11sp/600/+8.5%) and never for whole sentences or button text.
- **No italic, no serif, no underlined inline "editorial" links.** Links are plain 13.5sp SemiBold Ink type with an optional chevron — no underline, no italic.
- **Numbers are tabular by default.** IBM Plex Sans digits are 600/1000 units each; do not enable `onum`. Row amounts are right-aligned and 600 weight. Rupee sign rules are in [02-foundations.md](02-foundations.md) §2.4.
- **Tighter as it grows.** Display tracking tightens with size: 52sp at −4.5%, 30sp at −3%, 22sp at −2%, 17sp at −1.5%, 15sp at −0.5%; body and meta sit at 0. Caps tracking is +8.5–9% at 10–11sp.
- **One scale.** If a size is not in the token table, it does not ship. Do not invent a 13sp title or a 16sp chip because "it looked better".

### 5. Every chart answers a question.

Charts are not decoration and lines are not a default. We use **columns, rings, stacked ribbons, capsule bars, calendars and meters**. No line charts, no area charts, no gradient fills, no 3D, no pie-with-3D. At most one dashed reference line per plot (average or pace), never a grid of horizontal lines. Every chart states its numbers in text, is tappable, and has a spoken summary. The full system is in [04-analytics.md](04-analytics.md).

*Failure mode:* a chart that needs a legend the size of a paragraph, a sparkline with no scale or label, a gauge with no number, or a chart placed where a number would be clearer.

### 6. Black marks the choice; nothing moves.

A picked chip, segment, tab or option is carried by **Ink fill, Paper label, and the sliding thumb**, never by a bolder font weight. Chips stay 500 weight whether selected or not; segment labels stay 500; tab labels stay 500. Pressing gives a small spring (chip 0.96, button 0.985, FAB 0.94), not a bounce. The segment thumb glides 200ms without overshoot. Selection has a `select` haptic; stepping and chart picking use `tick`.

### 7. One primary action per view.

The primary action is a full-width Ink button, 54dp tall, radius 16, 15sp SemiBold sentence case (`Save payment`, `Edit payment`, `Unlock`), pinned at the bottom of sheets and forms. Alternatives are a 1.25dp Ink outline (`Cancel`, `Add income`) or an Ink text link. Inline, low-commitment actions are 30dp Ink pills (`Mark paid`). Destructive actions fill with **Clay Ink** and Paper text, or appear as a Clay Ink text link, and always confirm or offer Undo.

On tab screens the one floating primary is the centre `+` FAB in the Paper bar; the Home quick-action rail gives one-tap Add payment, Add income and Autopay without duplicating weight anywhere else.

### 8. Soft shapes, flat light.

Radii are a small closed set: **pill 999** (chips, pills, badges, tags, bars, circles), **card 22** (surfaces), **sheet 28** (top corners), **button 16**, **field/tile/segment 14**, **thumbnail 12**, **tooltip 10**. Depth comes from tone, not light: Linen → Paper → Ink. The only shadows in the product are the bottom sheet's soft top shadow, a dialog's 24/60 shadow, and the docs' phone frames (not production). No coloured shadows, no glass, no gradients.

### 9. Quiet personality.

Three **ledger marks** — single-weight ink line still-lifes with one Clay accent (a ribbon, a flag) — live in the places where the app would otherwise show an empty void: zero states, the lock screen, and the brief saved/restored state. They replace the lozenge ornament and the italic empty-state lines. Everywhere else the personality comes from type, the small brand mark (Ink rounded square + Paper "P"), copy like *"A quiet start."*, and the one warm Clay signal. No mascots, no promo cards, no doodle wallpaper, no confetti, no celebratory animations.

### 10. Local, private, honest.

The visual system serves a ledger you own. No badge counts, no streaks, no "you haven't logged in 3 days" nag. Budget over-runs are a single Clay Ink clause in a plain sentence ("₹7,600 over budget"), not a red banner or alarm. Automatic backup failures say the truth ("Couldn't save a backup · last saved yesterday") in the same calm callout style. App lock hides the ledger before it composes; the lock screen is Linen, type and one mark. Nothing in this proposal adds a permission, an SDK, a network call, or a data field.

---

## 4. Voice & copy in the new skin

The existing Paper Ledger voice is already right: short, warm, concrete, never cute about money. The redesign changes **typesetting**, not tone.

| Where | v2 | v3 | Why |
|---|---|---|---|
| Primary buttons | `SAVE PAYMENT`, `MARK AS PAID` | `Save payment`, `Mark paid` | Sentence case reads faster and matches the reference's `Login`, `Send`, `Done` |
| Pills | `MARK PAID` in 9sp caps | `Mark paid` 12sp SemiBold, or `Due in 2 days` badge in caps 10.5sp | Pills are verbs or short states; caps are only for tiny labels/badges |
| Section headers | `WHERE IT WENT` caps + hairline + italic meta | `Where it went` 17sp SemiBold + quiet meta/link at right | Headings carry hierarchy; no rule, no caps, no italics |
| Hero label | `SPENT THIS MONTH` + italic month dateline | `SPENT THIS MONTH` 11sp caps left, `● December` quiet tag right | Keeps one micro label; the month becomes a tag with the clay "live" dot |
| Comparison | `↓ 8% less than November` (italic caption + tabular arrow) | `↓ 8% less than November` in 13sp Plex, percent SemiBold | Same words, modern type; up/bad changes percent to Clay Ink |
| Links | `The whole year ›`, `+ Add a note` in serif italic with clay underline | Ink 13.5sp SemiBold with chevron; note prompt in 14sp Muted/Clay Ink | Links are actions, not annotations |
| Empty state | Lozenge ornament + 28sp serif "A quiet start." + italic line | 96×72 ledger mark + 20sp SemiBold "A quiet start." + 14.5sp muted sentence + Ink link | Same voice, clearer hierarchy |
| Dateline | Italic month/year beside titles | Folded into labels/meta; Settings shows `LOCAL ONLY` in Mono | One less mannerism to translate |
| Settings row summaries | `₹15,000 a month` small grey | Same words, 12.5sp muted under 14.5sp Medium label | Tags and notes read like statements, not prose |

**Micro-label vocabulary (the only caps in the app):** `SPENT THIS MONTH`, `SPENT IN DECEMBER`, `SPENT IN 2026`, `MONTHLY BUDGET`, `A MONTH ON AVERAGE`, `PAID TO`, `WHEN`, `PLAN`, `EXPERIENCE`, `YOUR DATA`, `LABEL`, `RECEIVED`, `SPENT`, `KEPT`, `LOCAL ONLY`, badge states `DUE IN 2 DAYS`, `PAUSED`, `PAID`. Everything else is sentence case.

Copy that must not change: *"A quiet start."*, *"A quiet month."*, *"A quiet year."*, *"Nothing planned yet."*, *"Committed & everyday"*, *"Who you paid"*, *"Money in and out"*, *"Where it went"*, *"The year in numbers"* (new heading for the six stats; replaces the bare six-cell table), *"Kept"* formulas (*"Of every ₹100 that came in, ₹58 stayed."*), *"Sam · last month"*, *"Just this once"*, *"Always"*, *"Remembered"*.

---

## 5. Reference-to-system checklist

If a future screen is proposed, it should pass these questions:

1. **Does one number lead?** If there are two equally loud amounts, one is wrong.
2. **Is anything coloured that is not a signal or a series?** Move it to Ink/Paper/Wash/Linen.
3. **Is every area either Linen, a flat Paper group, a Wash well, or an intentional Ink block?** No decorative cards.
4. **Is the type from the scale, sentence case, Plex Sans/Mono only?** No serif, no italics, no caps buttons, no off-scale sizes.
5. **Is the chart a columns/ring/ribbon/capsule/meter/calendar, with its numbers written, with a reference line at most, and with a tap state?** If it is a line chart, redo it.
6. **Does selection use Ink fill/thumb and stable weight?** Pressing should feel alive, never bouncy.
7. **Is there one primary action, and does it use Ink, outline, Clay Ink or a link appropriately?**
8. **Does anything look like a game, an ad, a bank, or a growth hack?** Remove it. The app is a quiet ledger.
9. **Does it still work with 200% font scale, one hand, TalkBack off, haptics off, and no network?**
10. **Does it stay local, honest and undoable?** Every destructive/important action confirms or offers Undo, and no feature claims more than it does.

---

## 6. Success criteria for the redesign

When implemented, the direction succeeds if:

- **Typography:** a reviewer can point at any screen and name the level of every text (hero, title, section, row, meta, label, mono); no Newsreader, no Inter, no italic captions, no all-caps buttons remain in shipped UI.
- **Minimalism:** at least 80% of each screen's pixels are Linen, Paper or Wash; Ink is concentrated in one or two blocks; Clay covers a small fraction and only where something is live/over/second-series/series-2.
- **Analytics:** Home, The Month and The Year show real charts (columns with average, donut, share ribbon, split/allocation bars, pace meter, target meter, capsule rows, stat grid, calendar toggle) with tooltips/drill-downs, and no line charts.
- **Components:** every control comes from the kit; every kit component has specified default/pressed/selected/focus/disabled states and a haptic/motion rule.
- **Craft:** AA contrast everywhere text is essential; 48dp touch targets; charts have spoken summaries and text values; 31 existing unit tests pass plus new pure tests for the chart helpers; release APK remains about 3 MB or smaller; no permissions or privacy regressions; no new dependencies beyond bundled fonts.
- **Tone:** the app still feels like *Paper Ledger* — warm, quiet, private, a little literary in its copy — not a bank, not a crypto dashboard, not a productivity template.
