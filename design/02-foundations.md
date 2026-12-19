# 02 · Foundations — tokens, type, colour, shape, motion

Everything visual in Linen & Ink reduces to the tokens in this document. Tokens are named in `camelCase` for the Compose `Ledger`/`Type`/`Shape`/`PaperMotion` objects; values are exact. The reference device is a 390dp-wide Pixel (1sp = 1dp at default font scale). Boards 01–03 draw these tokens at true size.

---

## 1. Colour

### 1.1 Core palette

| Token | Hex | Role | Notes |
|---|---|---|---|
| `Linen` | `#F8EFE5` | App canvas, page background, pushed-screen background | Warm ground borrowed from EasyPay's linen |
| `Paper` | `#FFFDFA` | Cards, sheets, bottom bar, pills, keypad, paper mark fill | Slightly warm white; always sits on Linen |
| `Wash` | `#F2E7DB` | Chart wells, field fills, segmented tracks, monogram tiles, Wash icon buttons | "Sunken" below Paper, above Linen |
| `Ink` | `#0C0C0D` | Primary text, primary buttons, selected chips, segmented thumb, active tab, FAB, rail, snackbar, tooltip, series 1 | Near-black; 17.2:1 on Linen, 19.3:1 on Paper |
| `InkSoft` | `#3E3A35` | Secondary strong text, pace tick, secondary chart labels | 9.9:1 on Linen |
| `Muted` | `#6A645C` | Meta, captions, inactive icons, labels, placeholders | 5.1:1 on Linen, 5.8:1 on Paper, 4.8:1 on Wash |
| `Faint` | `#958D83` | Decorative and disabled-only text/icons | 2.9:1 on Linen — never essential text |
| `Line` | `#E9DED0` | Hairline dividers, row separators, card edge, bar hairlines | Decorative; not a text colour |
| `LineStrong` | `#D8CAB9` | Chip borders, handles, inactive toggle track, dashed future cells, outlined tick marks | Decorative |
| `Track` | `#EDE2D5` | Bar/meter tracks, calendar empty cells, dot indicators | |
| `Clay` | `#B14E2C` | Signal + series 2: today bar, active tab dot, over-budget fill, series 2, target/ribbon segment 2, destructive labels on Paper | 4.6:1 on Linen, 5.2:1 on Paper; **not** for small text on Wash/ClaySoft |
| `ClayInk` | `#963D20` | Small Clay-family text (delta when up/bad, over-budget words, due-soon dates, destructive links), danger button fill, error text/border | 6.2:1 on Linen, 5.4:1 on ClaySoft; Paper on ClayInk = 6.9:1 |
| `ClaySoft` | `#F3DDD2` | Due-soon badge/pill fill, over-pace callout background | Body text on it uses ClayInk or Ink |
| `BarZero` | `#D9CCBC` | Chart 2dp tick for an elapsed day/month with zero spend | |
| `BarFuture` | `#EBE1D6` | Chart 2dp tick for a future day/month | |
| `AvgLine` | `#B7AA9B` | 1dp dashed average/budget reference line in plots | Decorative; 1.87:1 on Wash is fine for a non-text line |
| `Scrim` | `rgba(12,12,12,0.46)` | Modal sheet/dialog scrim over the current screen | Same token for both |
| `OnInkAction` | `#F2C9B8` | Snackbar action label on Ink (`Undo`) | 12.9:1 on Ink — the only "Clay tint on Ink" in the system |

### 1.2 Chart series ramp

Six series in fixed rank order. Never cycle or assign arbitrarily by category id; rank by the value being charted so series 1 is always the biggest slice.

| Slot | Token | Hex | Used for |
|---|---|---|---|
| Series 1 | `Ink` | `#0C0C0D` | Rank 1; first half of every two-part split/allocation ("Committed", "Kept", primary bar, all non-current columns) |
| Series 2 | `Clay` | `#B14E2C` | Rank 2; second half of splits/allocation ("Everyday", "Spent"); "today"/current column uses Clay regardless of rank |
| Series 3 | `Graphite` | `#4B4742` | Rank 3 |
| Series 4 | `Sand` | `#D3A57C` | Rank 4 |
| Series 5 | `Taupe` | `#91806F` | Rank 5 |
| Series 6 | `Oat` | `#C9B9A8` | Rank 6, and the merged "Other" tail segment |
| neutral | `Track` | `#EDE2D5` | Unfilled track, donut background ring, pill segments for "no data" |

Series 4–6 (Sand/Taupe/Oat) are fills only; never use them for text on Linen/Paper. If there are more than six categories, merge ranks 6+ into a final "Other" segment using Oat (details in [04-analytics.md](04-analytics.md) §4.4). Always pair colour with a label and a number.

### 1.3 Semantic mapping (the only allowed meanings)

| Meaning | Colour | Examples |
|---|---|---|
| Structure / action | Ink | Primary button, FAB, quick rail, selected chip, segmented thumb, active tab, keypad digits, link text, section titles |
| Live / now | Clay + Ink | Today's column/dot; active-tab 4dp dot; "● December" tag dot; caret in Add sheet |
| Over / bad / destructive | ClayInk or Clay | Over-budget fill (Clay), over-budget caption words (ClayInk), unfavorable delta arrow/percent (ClayInk), Delete link/button (ClayInk), due-soon date words (ClayInk), negative Kept (ClayInk) |
| Due soon / attention block | ClaySoft + ClayInk | `NEXT · IN 2 DAYS` badge, due pill, over-pace callout |
| Secondary chart series | Clay | "Spent" half of allocation; "Everyday" half of split; rank-2 category |
| Disabled | Ink at 12% fill / Muted label for buttons; 55% opacity for tracks/outline; Faint for non-essential text | Never keep the enabled color at reduced alpha if it still reads as "available" |
| Error | Clay border + ClayInk helper text | Field error, confirmation for blocking failures; same family as Clay, no separate red |

**Clay budget:** on a typical screen Clay-family fills should cover less than ~6% of pixels; usually it is a bar cap, a dot, a small badge, or one category segment. If a screen has more than two Clay surfaces, one of them is probably doing Ink's job.

### 1.4 Measured contrast (WCAG 2.x)

| Pair | Ratio | Verdict / use |
|---|---|---|
| Ink on Linen | 17.2:1 | AAA all text |
| Ink on Paper | 19.3:1 | AAA all text |
| Ink on Wash | 16.0:1 | AAA |
| InkSoft on Paper / Linen | 11.1 / 9.9 | AAA |
| Muted on Paper / Linen / Wash | 5.8 / 5.1 / 4.8 | AA normal text |
| Muted on ClaySoft | 4.5 (4.48) | Do **not** place muted copy on ClaySoft; use Ink or ClayInk |
| Clay on Linen / Paper / Wash | 4.6 / 5.2 / 4.3 | AA on Linen/Paper; not small text on Wash or ClaySoft |
| ClayInk on Linen / Paper / Wash / ClaySoft | 6.2 / 6.9 / 5.8 / 5.4 | AA all |
| Paper on Ink / Linen on Ink | 19.3 / 17.2 | AAA |
| Paper on ClayInk | 6.9:1 | AA (danger buttons) |
| Paper on Clay | 5.2:1 | Legible but avoided for text; Clay is a fill for bars/badges with Ink or ClayInk text |
| Ink on ClaySoft | 15.0:1 | AAA |
| `OnInkAction` on Ink | 12.9:1 | AAA (snackbar action) |
| Faint on Linen | 2.9:1 | Decorative / disabled only |
| Ink on calendar L3 `#D69470` | 7.8:1 | Calendar level 3 text is Ink, not Paper |
| Paper on calendar L4 Clay | 5.2:1 | Calendar level 4 text is Paper |

### 1.5 Rules

- **Light only.** No dark theme; the phone's system dark mode does not invert the ledger. That keeps the brand and avoids a second palette audit.
- **No gradients, no shadows on content, no glow, no glass, no coloured card stacks.** Only the sheet and dialog shadows exist (see §5.3).
- **No rainbow avatars.** Monogram tiles are always Wash with Ink initials. ClaySoft tiles appear only for attention states (overdue plan, callout icon), Ink tiles only for symbolic emphasis in documentation/empty marker spots, never as decorative identity colours.
- **Series colours are data.** Do not use Sand, Taupe, Oat, Graphite for UI chrome; they are reserved for charts and the ledger mark hairline.
- **Scrim is Ink at 46%** for both sheets and dialogs; never grey or black at other opacities.

---

## 2. Typography

### 2.1 The families

**IBM Plex Sans** — weights **400 Regular, 500 Medium, 600 SemiBold**.
**IBM Plex Mono** — weights **400 Regular, 500 Medium, 600 SemiBold**.

Why these, after Newsreader + Inter:

1. **It is the reference's own display voice.** The EasyPay shot's headings and balances are IBM Plex Sans Medium/SemiBold, and that is a large part of why its typography reads as modern and clean. Adopting it is the most direct, honest answer to "that looks good".
2. **One family covers the whole product.** Plex Sans has a real text cut and display-grade SemiBold; it replaces both roles Newsreader and Inter were splitting, eliminating the serif/sans voice clash and all the italic and caps mannerisms that came with it.
3. **Money figures are first-class.** Plex Sans digits are **tabular by default** (all ten digits are 600/1000 units; no `tnum` feature is needed), lining and unambiguous. The rupee sign `₹` (U+20B9) is in the family in every weight, including Mono, so no fallback font can ever mix in mid-amount.
4. **It is engineered, not trendy.** Plex's open, slightly humanist grotesque has generous apertures and distinct `1 / I / l` shapes; at 10–11sp caps and at 52sp SemiBold it holds together. It is not a one-season display face.
5. **Mono is only a measuring instrument.** Plex Mono shares Plex's skeleton, so a `10.5sp` chart tick looks like it belongs to the same design, while its fixed pitch makes days, percentages and tiny data tags feel precise. It is deliberately restricted so the UI never becomes a "developer terminal".
6. **Licensing and size are clean.** SIL Open Font License 1.1 (Copyright © 2017 IBM Corp., reserved font name "Plex"), static TTFs available, no variable-font dependency; six files total about **1.15 MB** versus today's twelve Newsreader + Inter files (~5.1 MB). That is a net reduction in APK resources.

Bundling plan (implemented only after approval):

- Add to `app/src/main/res/font/` (lowercase, static TTFs):
  `ibm_plex_sans_regular.ttf`, `ibm_plex_sans_medium.ttf`, `ibm_plex_sans_semibold.ttf`,
  `ibm_plex_mono_regular.ttf`, `ibm_plex_mono_medium.ttf`, `ibm_plex_mono_semibold.ttf`.
- Add the OFL text to `app/src/main/assets/licenses/OFL-IBMPlex.txt`.
- Remove the twelve `newsreader_*` / `inter_*` files and their two licence files once migration is done.
- Compose families:
  - `SansFamily` — Regular 400, Medium 500, SemiBold 600.
  - `MonoFamily` — Regular 400, Medium 500, SemiBold 600.
  - `SerifFamily` / `SerifDisplayFamily` are deleted; no italic font is bundled (nothing in the new system uses italic).
- Do not bundle Bold 700 or italics; if future product needs a 700, add it with a token review first.

### 2.2 Type scale

Sizes are `sp`; line heights `sp`; tracking is **em** so it stays proportional under font scaling (sp-equivalent at 1× shown in parentheses). "Tabular" applies to every token that renders money or chart data; Plex Sans digits are already tabular by default, so no font-feature setting is required.

| Token | Family · weight | Size / line | Tracking | Case | Use / examples |
|---|---|---|---|---|---|
| `heroAmount` | Sans 600 | 52 / 54 | −4.5% (−2.34) | as typed | Home, Month, Year hero: `₹12,400`. Rupee 60% size, weight 500, 72% opacity. Autopay overview uses 44/46 with the same style |
| `sheetAmount` | Sans 600 | 46 / 48 | −4.0% (−1.84) | as typed | Add payment amount `₹320` with caret |
| `receiptAmount` | Sans 600 | 46 / 48 | −4.0% | as typed | Ticket receipt hero amount |
| `pageTitle` | Sans 600 | 30 / 36 | −3.0% (−0.90) | sentence | Tab screens: Activity, Autopay, Settings |
| `pushedTitle` | Sans 600 | 22 / 28 | −2.0% (−0.44) | as typed | Pushed top bars (December, 2026, Receipt, Budgets, Categories, Rules, Recently deleted); also dialog titles at 19–22 |
| `sheetTitle` | Sans 600 | 20 / 26 | −2.0% (−0.40) | sentence | All bottom sheets and confirmation dialogs (`Add payment`, `Edit note`, `Delete this payment?` at 17–20) |
| `sectionTitle` | Sans 600 | 17 / 22 | −1.5% (−0.26) | sentence | Section heads: Day by day, Where it went, Money in and out, Who you paid, The year in numbers, Today, Upcoming, Active, Paused |
| `cardTitle` | Sans 600 | 15 / 20 | −1.0% (−0.15) | sentence | Headers inside Paper cards / chart cards: Day by day, Where it went, Money in and out, Who you paid |
| `rowTitle` | Sans 500 | 15 / 20 | −0.5% (−0.08) | sentence | List row names: Swiggy, Airtel Postpaid, Netflix |
| `body` | Sans 400 | 14.5 / 21 | 0 | sentence | Paragraphs, empty-state sentences, settings row summaries, readable copy |
| `bodyStrong` | Sans 500 | 14.5 / 21 | 0 | sentence | Inline emphasis (settings row labels) |
| `meta` | Sans 400 | 12.5 / 17 | 0 | sentence | Row meta (`Food · 8:42 PM`), summaries, helper captions, counts |
| `metaStrong` | Sans 500 | 12.5 / 17 | 0 | as typed | Inline strong meta (`₹199` in `₹199 · due in 2 days`, `₹2,600 left`) |
| `caption` | Sans 400 | 11.5 / 15 | 0 | sentence | Small notes: "Focused · Paper fill…", legend fine print, "Remembered" reserve area at 12.5, tags in docs |
| `label` | Sans 600 | 11 / 14 | +8.5% (+0.94) | UPPER | Micro labels: `SPENT THIS MONTH`, `MONTHLY BUDGET`, `RECEIVED`, `PLAN`, `SPENT IN DECEMBER` |
| `labelSmall` | Sans 600 | 10 / 13 | +8.0% (+0.80) | UPPER | Stat labels, meta-field labels in compact places, docs tags |
| `fieldLabel` | Mono 500 | 8.5 / 11 | +8.0% (+0.68) | UPPER | Floating labels inside MetaFields: `PAID TO`, `WHEN`. (In boards, rendered in Mono caps for precision.) |
| `mono` | Mono 500 | 10.5 / 14 | +2.0% (+0.21) | as typed | Chart ticks/labels (`avg ₹729 a day`, month initials), tiny data tags, `LOCAL ONLY`; **not** body, buttons, chips or names |
| `monoSmall` | Mono 500 | 9.5 / 12 | +1.5% | as typed | Tooltip eyebrow (`MON · 14 DEC`), x-axis foot labels, reference tags |
| `link` | Sans 600 | 13.5 / 18 | 0 | sentence | Text actions: `The month ›`, `Autopay ›`, `Edit payment`, `Always`, `View the whole year ›`, `+ Add an autopay`. Ink; ClayInk for destructive |
| `button` | Sans 600 | 15 / 20 | −0.5% | sentence | Primary/secondary/danger buttons: `Save payment`, `Edit payment`, `Add income`, `Unlock` |
| `buttonSmall` | Sans 600 | 13 / 17 | 0 | sentence | 40–44dp compact buttons (dialog buttons at 40dp, small buttons) |
| `pillLabel` | Sans 600 | 12 / 14 | 0 | sentence | 30dp inline pills (`Mark paid`, `Resume`, `Skip`); 26dp small variant 11/13 |
| `badgeLabel` | Sans 600 | 10.5 / 13 | +4.0% | UPPER | 22dp badges (`DUE IN 2 DAYS`, `PAUSED`, `PAID`); 11sp, 26dp for Autopay hero due badge (`NEXT · IN 2 DAYS`) |
| `chipLabel` | Sans 500 | 13 / 17 | 0 | sentence | 36dp chips (`Food`, `Transport`). Same weight selected or not |
| `chipLabelSmall` | Sans 500 | 12.5 / 16 | 0 | sentence | 32dp small chips (`+ Zomato · ₹800`, receipt label chips) |
| `segLabel` | Sans 500 | 13 / 17 | 0 | sentence | 40dp segmented options (`All`, `Expense`, `Income`). Small 30dp variant: 11.5/15 |
| `tabLabel` | Sans 500 | 10.5 / 13 | 0 | sentence | Bottom-bar tab labels (`Home`, `Activity`, `Autopay`, `Settings`). Weight stays 500 active or inactive |
| `keypadDigit` | Sans 500 | 24 / 28 | 0 | numeric | Keypad keys; digits tabular; keys 49dp tall in sheets |
| `amountRow` | Sans 600 | 15.5 / 20 | −1.0% (−0.16) | as typed | Right-aligned list amounts (`₹1,299`), 20sp stat cell, 19–22sp in stat strips |
| `statValue` | Sans 600 | 22 / 27 | −2.5% (−0.55) | as typed | Large inline stat values (split legend 18–20 in cards; 22 default) |
| `amountDisplay` | Sans 600 | 16 / 21 | −2.5% | as typed | Money in/out three-column values (`₹5,40,000`), stat-grid values (`₹18,836`), compact legibility at 350dp |
| `wordmark` | Sans 600 | 19 / 24 | −2.0% (−0.38) | as typed | `Paper Ledger` in Home header, with the 26dp brand mark |
| `brandInitial` | Sans 600 | 15 / 1 | −2.0% | as typed | The "P" in the brand mark; mark is 26×26dp radius 8, Ink fill, Linen glyph |

**Retired tokens:** every serif token (`wordmark` serif, `caption`, `dateline`, `italic`, `pageTitle` serif, `total`, `rowAmount` serif, `serifTitleSheet`, `statValue` serif, `zeroTitle`, `zeroLine`); caps `button` (old 11.5sp +1.25), old `micro`/`statKicker`/`kvKey`/`navTab` (replace with `badgeLabel`/`labelSmall`/`tabLabel`), old `tiny`/`tinyTight` (replace with `meta`/`mono`), old `ledeBold` (use inline SemiBold meta/body via copy overrides only where specified).

### 2.3 Hierarchy rules

- One `heroAmount` per screen. Never two numbers at 44sp or larger. Autopay's overview amount (44sp) is the only "second hero" and appears on its own screen.
- Screen titles: tab screens use **30sp** `pageTitle` once at the top; pushed screens use **22sp** `pushedTitle` in the top bar next to the back circle. Home has no page title — the wordmark row replaces it.
- Section heads are 17sp SemiBold on Linen with 22dp top spacing, 10dp bottom; inside cards, headers are 15sp SemiBold. No caps, no hairlines, no italic metas.
- Row hierarchy inside `ListCard`: 15sp Medium name (Ink) → 12.5sp Regular meta (Muted) → 15.5sp SemiBold amount (Ink, tabular, right). Amounts never bold beyond 600; names never bold beyond 600.
- **Sentence case everywhere** except micro labels (11sp/600/+8.5%), badges, and Mono data tags (`MON · 14 DEC` in tooltips, `LOCAL ONLY`). Buttons are never uppercase. No italic. No underlined links except explicit in-copy legal references.
- **No synthetic bold/italic.** Use real 500/600 cuts; never `fontStyle = Italic` without an italic font.

### 2.4 Numerals & the rupee sign

- Use `Money.formatAmount` / `Money.formatRupees` for all figures (Indian grouping, `₹` prefix, no decimals for whole rupees; only use decimals where a flow already accepts paise). Never hard-code `₹` or commas in UI strings.
- Plex Sans renders tabular, lining digits by default; do not set `fontFeatureSettings = "onum"` or `"tnum"` (already tabular). `tnum` in CSS boards is only an explicit guarantee.
- **Hero / sheet / receipt amounts:** rupee `₹` is `0.60em`, weight 500, opacity 0.72 (on Ink contexts it stays the same Ink colour at 72%). Implement with `buildAnnotatedString` + `SpanStyle(fontSize = 0.6 * size, fontWeight = FontWeight.Medium, letterSpacing = (-0.02).em)` inside `BigAmount`/`AnimatedBigAmount`.
- **Row and inline amounts:** full-size rupee sign at the same weight for legibility at 15–16sp; no opacity change. Examples: `₹199`, `₹1,299`, `₹2,765`.
- **Mono amounts:** allowed inside chart labels (`avg ₹729`, `avg ₹18,836`), never for main list amounts or totals.
- **Delta figures:** arrow icon 14dp + whole-percent number in the same line (e.g., `↓ 8%`), SemiBold 13sp, tabular; favourable (spend down) uses Ink, unfavourable (spend up) uses ClayInk. The word sentence stays Muted 13sp.
- **Overflow:** amounts must never clip or wrap. Provide a single-line `AmountText` helper that scales down only if required (minimum 0.72×) before ellipsis; test with `₹99,99,999` at 200% font scale. Row amounts may ellipsize from the left? No — shrink is preferred; if the row is too narrow at large font scale, allow the amount to move below the name rather than truncate digits.

### 2.5 Dynamic type

- Keep all text in `sp`. Support font scale up to at least 150% without clipping controls; at 200% expect scrolling and stacked row layouts. Fixed-height containers (buttons 54dp, chips 36dp, fields 52dp) should grow vertically (`heightIn(min = …)`) when text exceeds their line, not cut text. Charts and label positions stay in `dp`; chart text may cap at 1.3× (not below 1.0×) and every chart is backed by a spoken summary + text values.
- Do not use `autoSize` everywhere; only the hero/amount display may auto-shrink, and only for width overflow.

---

## 3. Spacing & layout

Base unit **4dp**. Allowed steps: `2, 4, 6, 8, 10, 12, 14, 16, 18, 20, 22, 24, 28, 32, 40, 48, 56, 64`.

| Context | Value |
|---|---|
| Screen horizontal margin | **20dp** (on 390dp reference; card content width 350dp; card inner width 314dp with 18dp padding) |
| Tab screen top | status bar inset + `marginTop 6dp`; page title 30sp; no dateline |
| Pushed top bar | status inset + `paddingTop 2dp`, min height 48dp; 40dp back circle, 12dp gap, 22sp title, trailing actions |
| Home header | mark 26dp + 9dp gap + 19sp wordmark; right meta `DEC 2026` (Mono 10.5, muted); 16dp to hero card |
| Card | radius 22dp, padding 18dp (compact cards 14–16dp), 1px ink-at-4.5% edge, 0 shadow |
| Chart well | Wash, radius 14dp, padding 12dp horizontal / 12dp top / 8dp bottom (+ plot + labels) |
| Gap between cards | 12dp inside one story (e.g., hero → rail → chart on Home), 14dp between kitchen panels, 22dp before section heads |
| Section head | 22dp top margin, 10dp bottom (18dp top for stat grids below a card) |
| List card | radius 22dp; row min height 60dp, padding `10dp 14dp`, tile 40dp, gap 12dp, divider inset `14 + 40 + 12 = 66dp` and 14dp right; no in-row start insets |
| Sheet | top radius 28dp; handle 36×4dp (LineStrong), 9dp top; header row `6dp 20dp 0`; body padding 20dp; bottom padding 22dp + gesture inset; primary button 54dp, 10dp above the bottom padding |
| Section group in Settings | 18dp above kicker, 7dp kicker to card; card padding via rows 57dp min height, 16dp horizontal |
| Sticky primary button | full width of form/sheet inner area; 10dp gap after last field; always above inset |
| Touch target | Every interactive visual, including 30dp pills, 36dp chips, 32dp step buttons, 4dp active dots and chart columns, is wrapped in a ≥48dp target (48dp min width and height; chart hit strips span the full plot height + labels). List rows are 60dp; toggles get row-level target |
| Bottom bar | Paper, top corners 24dp, top hairline Line; 66dp row + 15dp gesture inset (gesture bar 112×4dp) + 2dp; 5-column grid `1fr 1fr 62dp 1fr 1fr`; FAB 46dp |
| Pushed screens | bottom safe inset + 22dp; a `safebar` 22dp with the gesture indicator; no tab bar |
| Max text measure | body copy ≤ 34 characters per line where possible; boards cap at 314dp inside cards; no full-bleed paragraphs on wide screens (not a tablet layout in v3.0 — keep phone-first, centre content max 480dp if ever run on tablets) |

Horizontal padding inside phone: 20dp; Home "Again" chip scroller runs off the right edge (`margin-right: -20dp; padding-right: 20dp`) to signal scrollability. No inner cards inside list cards.

---

## 4. Shape, borders, elevation

### 4.1 Radius tokens

| Token | Value | Applied to |
|---|---|---|
| `Radius.pill` | 999dp (50%) | Chips, inline pills, badges, tags, bar caps, donut segments (round caps not used; segments are butt with 3dp gaps), circular buttons, FAB, active track capsule, progress fills |
| `Radius.sheet` | 28dp top corners | Bottom sheets (all sheets, including pickers) |
| `Radius.ticket` | 24dp | Receipt ticket card, bottom bar top corners, locked/zero State demo tiles |
| `Radius.card` | 22dp | All Paper cards and card-like containers (summary, chart, list group, hero) |
| `Radius.rail` | 20dp | Ink quick-action rail |
| `Radius.button` | 16dp | Primary/secondary/danger buttons, 54dp and 44dp small |
| `Radius.field` | 14dp | Text fields, meta fields, search field, segmented track, small buttons 44dp, chart wells, monogram tiles 40dp, snackbar 14dp, empty tiles 18dp (use 18 for tiles) |
| `Radius.thumb` | 10dp | Segmented thumb (14dp track with 4dp inset → 10dp thumb; 10dp track/3dp inset/8dp thumb for small), tooltips, calendar cells, badge? (badges are pills), small tiles 12dp (36dp tiles), 26dp icons |
| `Radius.small` | 12dp | 36dp small monogram tiles, note chip (38dp high → 12dp), 38dp month picker (pill 999 actually), keypad demo container 18dp etc. |
| `Radius.note` | 12dp | Note chip |
| `Radius.tooltip` | 10dp | Chart tooltip, insight pins |
| `Radius.zero` | 0 (rectangles) | Bars (bar caps are pill), chart wells use 14dp |

### 4.2 Borders

| Border | Token | Width | Notes |
|---|---|---|---|
| Card edge | Ink at 4.5% | 1dp | Optional; keeps Paper crisp on Linen without a visible outline. Never use Line as a card border on Linen — it disappears |
| List/card internal divider | `Line` `#E9DED0` | 1dp | Inset per component |
| Chip / month pill / Paper icon button | `Line` `#E9DED0` | 1dp | Unselected chips are Paper fill + Line border |
| Outline button | `Ink` | 1.25dp | Drawn with `Modifier.border(1.25.dp, Ink, shape)` |
| Focused field | `Ink` | 1.25dp | Replace transparent border; field background goes Paper |
| Error field | `Clay` `#B14E2C` | 1.25dp | Helper text in ClayInk below; message names the fix |
| Dashed future calendar cell | `LineStrong` | 1dp dashed | Not interactive |
| Selected chip | — | none (Ink fill) | Same geometry as unselected so no layout shift |
| Toggle track | — | none | LineStrong when off, Ink when on |
| Ticket fold | `LineStrong` | 1.5dp dashed | Left/right 22dp notches cut with Linen circles |

### 4.3 Elevation / shadows

| Level | Specification | Used by |
|---|---|---|
| 0 Flat | No shadow. Separation by Paper-on-Linen, Ink fill, or Wash. | Cards, lists, charts, bars, buttons, chips, rail, keypad, fields, bottom bar, top bar, snackbar, callout, badges, tooltips |
| Sheet | Scrim Ink 46% over content; Paper panel with soft top shadow `0 -10dp 30dp -18dp rgba(12,12,12,0.28)` (equivalent; tune visually). Drag handle, 28dp top radius | Every `LedgerSheet` |
| Dialog | Scrim Ink 46%; Paper card radius 22dp, shadow `0 22dp 44dp -20dp rgba(40,25,12,0.35)` (24/60 in design language) | `ConfirmDialog`; other small dialogs (WhenPicker/MonthPicker are sheets, not dialogs) |
| Docs frames | Phone frames on board backgrounds carry a soft warm shadow | Design boards only — never production |

No coloured shadows, no elevation on cards, no elevation on the FAB or bottom bar (the FAB sits flat on Paper), no blur/glass.

---

## 5. Iconography

- **Grid:** 24×24dp viewBox; shape corners ~2dp radius; **stroke 1.75dp**, round caps and round joins; no fills except dots/keyholes (e.g., ellipsis, toggle indicator, battery, signal). Optical balance, not mathematical centring.
- **Sizes:** 20dp default in lists/headers/buttons; 18dp inline inside buttons/fields; 22dp in bottom bar and quick rail; 16–17dp in pills/links/stepper; 14–15dp in captions/chevrons/deltas; 12dp close on removable chips.
- **Colour:** icons inherit text colour (`Ink`, `Muted`, `Paper` on Ink, `ClayInk` for destructive/due). No multi-colour icons, no brand icons inside tiles (use initials in `MonogramTile`).
- **Implementation:** a single `LedgerIcons` object returning Compose `ImageVector`s (or vector drawables in `res/drawable/` referenced via `painterResource`); do not add `material-icons-extended` (huge) and do not use an icon font. Minimum set (24 vectors, matching the sprite in the boards):

| Icon | Name | Used by |
|---|---|---|
| house | `Home` | Bottom bar |
| receipt-list | `Activity` | Bottom bar |
| repeat arrows | `Repeat` / `Autopay` | Bottom bar, quick rail, Again label |
| sliders | `Settings` | Bottom bar |
| plus | `Plus` | FAB, header add, `+ Add label` |
| arrow-down-left | `Income` | Quick rail Add income, secondary button |
| arrow-down-right / arrow-up-right | `TrendDown` / `TrendUp` | Comparison deltas |
| search | `Search` | Activity header/search field |
| chevron-left/right/down | `Chevron*` | Back circle, stepper, links, month pill, MetaField trailing |
| close | `Close` | Sheet header, removable chips, clear field |
| check | `Check` | Rules legend, success mark |
| calendar / clock | `Calendar` / `Clock` | Meta examples, When picker (optional inside fields; icon buttons use calendar) |
| edit (pencil) | `Edit` | Receipt top action, note chip, Edit payment link |
| copy | `Duplicate` | Receipt action |
| trash | `Delete` | Destructive actions, Manage mode |
| backspace | `Backspace` | Keypad |
| more | `More` | Manage menus |
| lock | `Lock` | App lock row / Locked mark contexts |
| bell | `Bell` | Reminders |
| play / pause | `Play` / `Pause` | Paused plan, Resume |
| arrow-up-tray / arrow-down-tray | `Export` / `Import` | Settings data rows (if accompanied; text labels suffice) |

Not in the base set: store, wallet, bank, credit card, QR, send, top-up, withdraw — they belong to payments apps, not a ledger. If a future feature genuinely needs one, draw it at 1.75dp on the same grid and add it to `LedgerIcons` with a documented use.

- **Semantics:** decorative icons next to visible text use `contentDescription = null`. Icon-only buttons (search, close, back circle, stepper arrows, edit on receipt) must carry a content description and role; target ≥ 48dp (visual circle 40dp, 36dp compact, padded hit area).
- **No icons as section-head decoration**; section heads are type-only. Bottom bar tabs always show labels; quick rail always shows labels.

---

## 6. Ledger marks (spot illustrations)

A tiny family of "desk still-life" line drawings. They give the minimal UI one warm, human moment without adding visual noise to populated screens.

| Mark | Description / anatomy | Appears in |
|---|---|---|
| **Quiet** (open ledger) | An open ledger book seen from above/front, two Paper-filled pages with three warm-grey ruled lines each, a Clay ribbon hanging from the spine, a small stack of two coins at right, a small Clay plus sparkle + Ink dot above. Stroke 1.9dp Ink, round joins/caps; ground hairline `LineStrong`; no other fills. | Empty states: Home first run, empty Activity/search, quiet month/year, no budgets/plans/rules, Trash empty, no CSV rows. 126×78dp on phone empty tiles (96×72dp nominal), 150dp on larger zero layouts |
| **Locked** (padlock) | A simple rounded padlock with a keyhole dot, sitting on a hairline ground, with a small ruled ledger peeking behind its right side and a Clay ribbon tab; same stroke and palette. | Lock screen above "Locked." (128×84dp) and, optionally, Settings → App lock disabled explanation |
| **Saved** (receipt with check) | A Paper receipt with a zig-zag or torn bottom, two ruled lines, a Clay check mark in a circle; same stroke. | Brief restore/backup success state and "Backup saved" confirmation inside Export/Backup sheet; never in a toast alone |

Rules:

- **Zero/lock/saved states only.** Never inside a populated Home, Month, Year or list. No mascots, no characters, no faces, no promo art, no doodle wallpaper, no animated GIFs/Lotties.
- **One mark per state.** Never combine Quiet + Locked. No confetti, no sparkle loops. A mark may fade/rise in over 240–320ms once when the state appears; it does not loop or bob.
- **Copy stays Paper Ledger's own.** The mark accompanies the existing sentence-case title and one muted sentence, e.g., "A quiet start." / "Add your first payment and the month begins to take shape." / Ink link "+ Add your first payment". No italic, no all-caps.
- **Do not ship stock illustrations.** The three marks are drawn as Compose `ImageVector`/vector drawables from the board paths (or a single SVG → VectorDrawable conversion in implementation). If a fourth state truly needs a mark, it must use the same 1.9dp line + Clay accent + one Paper fill rule.
- **Do not use them as empty backgrounds inside charts.** Zero-data charts are replaced by the mark + copy, never an empty grid.

---

## 7. Brand surfaces

### 7.1 App mark & wordmark

- **Mark:** 26×26dp Ink rounded square, radius 8dp, with a Paper "P" set in Plex Sans SemiBold 15sp (baseline nudged +1dp optically). On Ink surfaces it inverts (Paper square + Ink P) or uses Paper glyph as appropriate. The mark appears in the Home header, the compact widget, the Lock screen context and documentation. It does not appear on every pushed top bar (those use a back circle + title).
- **Wordmark:** `Paper Ledger` in Plex Sans SemiBold 19sp / 24, −2% tracking, Ink, 9dp right of the mark. On Home the right side of the header carries `DEC 2026` in Plex Mono 10.5sp Muted (+6% tracking, uppercase) — a static period tag, not a button. On other tab screens the 30sp page title replaces the wordmark row; Settings shows `LOCAL ONLY` in Mono at right.
- **No ampersand/diamond/dot logo** and no serif P. The existing serif-P launcher icon is replaced with a Plex-derived P for consistency.

### 7.2 Launcher icon

- Keep the adaptive icon's successful idea — **ink ground, light P** — but redraw the P in Plex Sans SemiBold on the same adaptive safe-zone geometry as `ic_launcher_foreground.xml`. Background `@color/icon_bg` stays Ink (`#0C0C0D`); foreground P uses Linen `#F8EFE5` (slightly warmer than the old cream). Keep the `<monochrome>` layer so Pixel themed icons tint the P correctly.
- Visual check: 108dp viewport; P occupies roughly 38–42% of the visible circle; optical centre; corner/edge test with circle, squircle and rounded-square masks.
- Do not add gradients or a background pattern.

### 7.3 Splash (Android 12+)

- `values-v31/themes.xml`: window splash background **Linen `#F8EFE5`**; animated icon = the app mark (Ink rounded square + Paper P) or simply an Ink P vector if the splash mask crops a square poorly. At launch the screen should feel like the Home canvas appearing, not a white flash.
- Pre-31 window background stays `@color/paper_bg` = Linen. Update `colors.xml` `paper_bg` to `#F8EFE5`, `icon_bg` to `#0C0C0D`; legacy colors can remain only while old drawables reference them.

### 7.4 System surfaces (detailed in [05-screens.md](05-screens.md) §11)

- **2×2 widget:** Paper background, Ink Plex text, Clay today dot; `+ Add` pill in Ink with Paper text; brand mark + `Paper Ledger` + month label in Mono. Use `@font/ibm_plex_sans_semibold` in XML where RemoteViews supports it; if a launcher ignores embedded fonts, fall back to `sans-serif-medium` with the same sizes/colors (documented risk in plan).
- **Quick Settings tile & notification small icon:** Ink on Linen/white, updated `ic_stat_ledger` and `ic_shortcut_ledger` to the new rounded-square P (single-colour for notification).
- **Launcher shortcuts / notification actions:** labels stay sentence-case (`Add payment`, `Autopay`, `The Month`); icons tinted Ink; channels unchanged.
- **Lock screen:** Linen background, brand mark + "Paper Ledger" at top, the Locked ledger mark, 30sp "Locked." title, muted explanation, full-width Ink `Unlock` button; no ledger content composed; `FLAG_SECURE` remains when app lock is on.

---

## 8. Motion

Keep the existing `PaperMotion` values wherever they already feel right; this table is the full motion contract. All animated properties must be read in the draw phase/layer (`graphicsLayer`, Canvas `Animatable` values) so animations never recompose whole screens. If the system animator scale is 0 (reduce motion), snap to the end state and keep haptics/state changes.

| Token | Spec | Applied to |
|---|---|---|
| `pagePush` | 320ms, FastOutSlowIn; enter content slides 28% of width, outgoing under-parallax 28%, fade to 0.82; predictive back pop is linear 320ms | Pushed routes (Month, Year, Receipt, Budgets, Categories, Rules, Recently deleted) |
| `tabFade` | 90ms out / 210ms in fade-through | Switching Home / Activity / Autopay / Settings |
| `chartGrow` | 600ms FastOutSlowIn from baseline, 14ms stagger per column; donut 720ms clockwise sweep with 60ms per-segment delay; ribbon/split/allocation expand 560ms; meters sweep 560ms from 0 | First appearance of a chart; also replay when the data set identity changes (new month/year) |
| `chartMorph` | 320ms FastOutSlowIn; retarget cleanly from current drawn values | Live data change while the chart stays on screen (payment added/deleted) |
| `chartSelect` | 180ms alpha/colour/center crossfade; tooltip 140ms fade + 4dp rise | Column/segment/calendar selection, tooltip |
| `segThumb` | 200ms, FastOutSlowIn, no overshoot | SegmentedControl thumb; label colour 160ms |
| `chipColor` | 160ms colour crossfade fill/border/label | Chips, pills |
| `pressScale` | Chip 0.96, pill 0.96, icon 0.94; Button 0.985; FAB 0.94 press / spring release; spring stiffness/damping as existing `PaperMotion.pressScale`/`fabPress`/`fabRelease` | Press feedback; no ripple anywhere |
| `fabSettle` | Tab-dot pop uses existing `PaperMotion.dotPop` spring; active tab dot scales in; no bounce on labels | Bottom bar |
| `sheetRise` | Spring rise (existing spec); drag from handle with rubber-band; dismiss at 28% distance or fling; scrim fades with progress; predictive back tracks the finger on Android 14+ | All `LedgerSheet`s, pickers |
| `dialogRise` | 220ms fade scrim + 6dp rise/scale 0.98→1; exit 160ms | ConfirmDialog, small dialogs |
| `snackbar` | 240ms rise/fade from 12dp above its anchor; stays 2.5s (4–5s when it contains Undo); swipe to dismiss | SnackbarHost |
| `stateCrossfade` | 220–320ms; mark fades/rises 240–320ms once | Empty ↔ populated, disabled ↔ enabled, Locked ↔ Unlocked |
| `entrance` | Existing `Modifier.entrance(offsetY = 6dp, 340ms)` for hero/cards on first composition only; never replay on tab return unless content re-enters | Tab screens |

**Never:** looping animations, parallax on scroll, shimmer skeletons, confetti, bouncy springs on content, animated gradients, pulse/breathing buttons, cursor blink except the actual text caret in an active field, animation longer than 720ms for any chart entrance.

---

## 9. Haptics

The existing `Haptics` vocabulary and `PlatformHaptics` mapping (Android `View` constants, no `VIBRATE` permission) stay. The new components use the same words:

| Haptic | Feel / platform constant | Fired by |
|---|---|---|
| `key` | `KEYBOARD_TAP` | Keypad digit, decimal, backspace press; MetaField text keys |
| `tick` | `SEGMENT_TICK` / `CLOCK_TICK` | Stepper arrows, month jump, MetaField value tap, chart segment/column selection, calendar day selection, tooltip open |
| `select` | `SEGMENT_TICK`/`SEGMENT_FREQUENT_TICK` | Tab switch, chip pick, segment change, donut legend highlight, filter pill |
| `step` | `CLOCK_TICK` | Day/month/year step, keypad long-press clear confirm? (use `settle`) |
| `confirm` | `CONFIRM` | Primary button, `Save payment`, `Mark paid`, `Unlock`, restoring/deleting confirmed |
| `reject` | `REJECT` | Invalid form submit (disabled primary does nothing; error field focus triggers `reject` when user tries to save) |
| `toggle` | `TOGGLE_ON` / `TOGGLE_OFF` | Toggle, sheet switches |
| `threshold` | `GESTURE_THRESHOLD_ACTIVATE` | Sheet drag passes dismiss threshold |
| `handle` | `TEXT_HANDLE_MOVE` | Sheet drag while handle held |
| `settle` | `GESTURE_END` | Sheet settles open/closed; snackbar action; chart selection cleared |
| `longPress` | `LONG_PRESS` | Keypad backspace long-press clear, row long-press menus |

If the user's Haptics setting is off, system touch feedback is still honoured as today; never add haptics to passive events (chart entrance, empty state, lock screen show) — only to direct manipulation/selection/confirmation.

---

## 10. Accessibility checklist (foundations)

- **Text contrast:** all essential text uses Ink/InkSoft/Muted on Linen/Paper/Wash, or ClayInk on Linen/Paper/Wash/ClaySoft, or Paper/Linen on Ink/ClayInk. Faint is decorative/disabled only. Do not put Muted on ClaySoft.
- **Non-text contrast:** controls have visible boundaries: secondary button 1.25dp Ink outline; fields Wash fill on Paper/Linen plus focus border; chips Paper fill + Line border + Ink label; toggle state uses Ink vs LineStrong plus knob position; calendar cells always show day numbers and are explained by legend + tooltip; chart bars differ by position/labels as well as color.
- **Colour independence:** every chart and state carries text: amounts, percents, counts, legends, tooltips; deltas have arrows + words; active tab has a dot + Ink label, not only colour; selected chip has fill + label colour.
- **Touch targets:** ≥ 48×48dp for anything interactive, including 30dp pills, 36dp chips, stepper buttons, icon buttons, chart columns/cells/segments, snackbar action, legend rows and "Just this once"/"Always" links. Use padding/hit-slop rather than making visual objects huge; adjacent targets keep ≥ 8dp separation.
- **Semantics:** icon-only buttons have contentDescriptions; `Role.Tab` + `selected` on segments/tabs; chart containers carry a single summary sentence and expose actions per data point; list rows have combined onClick labels; toggles announce state; disabled controls are marked disabled, not merely faded.
- **Large text:** reflow rather than clip. Primary buttons and chips may grow height; amounts shrink only after layout; row trailing amount can drop below the name; keyboard layout remains usable because the keypad is fixed-size digits and the sheet can scroll.
- **Motion sensitivity:** respect system animation scale; essential info never depends on an animation completing; charts draw their final state immediately when animations are off.
- **One-handed use:** primary buttons and keypad at the bottom of sheets; tab bar and FAB within the bottom third; back circle top-left (standard), plus Android predictive back/gesture navigation.
- **Sound:** none (app has no sound effects; this redesign adds none). Haptics are optional and independent.
- **Touch exploration:** TalkBack must be able to read every value in a chart without tapping columns; tooltips are supplementary, never the only place an amount exists (hero/stat/legend text repeats totals and leaders).
