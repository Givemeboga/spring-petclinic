# PetClinic UI design brief (milestone J3.5)

Status: **approved** (design system, Bootstrap Icons webjar, Atkinson Hyperlegible Next font).
Scope: Thymeleaf templates, SCSS, static resources and message files only. Controllers, routes, form
field names, model and flash attributes do not change.

## 1. Concept

A calm, trustworthy and warm desk tool for clinic receptionists who keep it open all day. Speed and
readability come before decoration: one clear primary action per screen, dense but airy tables,
large readable type, no ornament that does not carry information.

Principles:

- **Find, then act.** Every screen answers "where am I, what is this, what do I do next".
- **Quiet by default, loud on purpose.** Neutral surfaces; color is reserved for the primary action,
  the active navigation item, focus and status messages.
- **One system everywhere.** Same spacing, radius, color usage and component on every page; nothing is
  styled for a single page.
- **Accessible by construction.** WCAG 2.1 AA contrast, visible focus, semantic HTML, keyboard first.

Explicitly out: gradients, glass effects, glows, decorative blobs, hero banners, marketing copy,
fake stats, emoji icons, card-inside-card nesting, inline styles, magic numbers.

## 2. Design tokens

All tokens live in one SCSS partial (`src/main/scss/_tokens.scss`). They feed Bootstrap's SCSS
variables **before** Bootstrap is imported, and are also exposed as CSS custom properties
(`--pc-*`) on `:root` so that component SCSS reads from a single source.

### 2.1 Color

Backgrounds used for the ratios: **page** `#F7F5F2`, **surface** `#FFFFFF`, **muted surface**
`#EFEBE6`. Ratios computed with the WCAG 2.1 relative luminance formula.

| Token | Hex | Role | vs page | vs surface | vs muted |
|-------|-----|------|--------:|-----------:|---------:|
| `primary` | `#1F5E58` | Deep pine. Primary buttons, links, active nav, focus ring | 6.89 | 7.50 | 6.32 |
| `primary-hover` | `#174A45` | Hover/pressed state of primary | 9.18 | 9.99 | 8.42 |
| `primary-subtle` | `#E3EFED` | Tint behind the active nav item / selected page | — | — | — |
| `accent` | `#A84B24` | Terracotta. Brand mark and required marker only | 5.22 | 5.68 | 4.79 |
| `text` | `#1F2421` | Body text, headings | 14.48 | 15.76 | 13.28 |
| `text-muted` | `#5A5F5B` | Secondary text, table headers, hints | 5.99 | 6.52 | 5.49 |
| `border` | `#DDD7CF` | Decorative separators (table rows, card edges) — never the only cue | 1.31 | 1.43 | 1.20 |
| `border-strong` | `#857C72` | Input and secondary-button borders (UI component, needs ≥ 3:1) | 3.77 | 4.10 | 3.45 |
| `bg-page` | `#F7F5F2` | Warm off-white page background | — | — | — |
| `bg-surface` | `#FFFFFF` | Cards, tables, navbar, inputs | — | — | — |
| `bg-muted` | `#EFEBE6` | Table header row, empty states | — | — | — |
| `success` | `#2D6A3A` | Success messages | 5.97 | 6.49 | 5.47 |
| `warning` | `#8A5600` | Warnings | 5.66 | 6.16 | 5.19 |
| `danger` | `#B3261E` | Validation errors, destructive buttons | 6.01 | 6.54 | 5.51 |
| `info` | `#1F5A8A` | Neutral information | 6.68 | 7.27 | 6.13 |

Paired combinations:

| Foreground on background | Ratio | Use |
|--------------------------|------:|-----|
| `#FFFFFF` on `primary` | 7.50 | Primary button label |
| `#FFFFFF` on `primary-hover` | 9.99 | Primary button hover |
| `#FFFFFF` on `danger` | 6.54 | Danger button label |
| `primary` on `primary-subtle` `#E3EFED` | 6.37 | Active nav item |
| `success` on `#E6F0E7` | 5.56 | Success alert |
| `danger` on `#F9E7E5` | 5.48 | Error alert |
| `warning` on `#FBF0DC` | 5.45 | Warning alert |
| `info` on `#E4EEF6` | 6.18 | Info alert |

Every text pairing passes AA for body text (≥ 4.5:1); `border-strong` and the focus ring pass the
3:1 non-text contrast requirement. `border` (1.43:1) is decorative only: no information depends on it.

### 2.2 Typography

**One family: Atkinson Hyperlegible Next** (Braille Institute, SIL Open Font License 1.1), designed
for maximum character distinction (`I l 1`, `0 O`, `rn m`). For people reading names, phone numbers
and dates all day this matters more than personality. Fallback stack:
`"Atkinson Hyperlegible Next", system-ui, -apple-system, "Segoe UI", Roboto, sans-serif` — CJK,
Persian and Devanagari locales automatically fall back to the system fonts.

No second family is needed; dates and phone numbers use `font-variant-numeric: tabular-nums` so
columns line up (ignored gracefully if a fallback font lacks it).

Scale (root 16 px):

| Token | Size | Weight | Line height | Use |
|-------|------|-------:|------------:|-----|
| `display` | 1.75rem (28px); 1.5rem below 576px | 700 | 1.25 | Page title (`h1`) |
| `heading` | 1.25rem (20px) | 600 | 1.3 | Section title (`h2`) |
| `subheading` | 1.125rem (18px) | 600 | 1.35 | Card title (`h3`, e.g. a pet's name) |
| `body` | 1rem (16px) | 400 | 1.5 | Default text, inputs, table cells |
| `label` | 0.9375rem (15px) | 600 | 1.4 | Form labels, buttons |
| `small` | 0.875rem (14px) | 400 | 1.45 | Hints, meta text, pagination |
| `caption` | 0.8125rem (13px) | 600 | 1.4 | Table headers (sentence case, +0.02em tracking) |

Weights: 400 and 700 files, plus 600 if the variable font is used (one variable `woff2` file
preferred over three static files).

### 2.3 Spacing, radius, shadows, layout

- **Spacing** (4 px grid), mapped onto Bootstrap's `$spacers`:
  `1` 0.25rem · `2` 0.5rem · `3` 0.75rem · `4` 1rem · `5` 1.5rem · `6` 2rem · `7` 3rem.
  (Bootstrap's default `$spacers` map is replaced, so `p-4`, `mb-5` etc. follow this scale.)
- **Radius:** `sm` 4px (badges) · `base` 6px (buttons, inputs, alerts) · `lg` 8px (cards, tables).
- **Shadows:** only two levels. `sm` `0 1px 2px rgba(31,36,33,.06)` for cards and the navbar;
  `md` `0 4px 12px rgba(31,36,33,.10)` for the opened mobile menu. Nothing else casts a shadow.
- **Focus ring:** `0 0 0 3px` `primary` at 100% outside a 2px white gap (`outline` based, so it is
  never clipped) — visible on page, surface and primary buttons.
- **Layout:** content container max width 1140px, page gutter `4` on phones and `6` from 768px.
  Forms are constrained to 40rem so lines stay short.
- **Motion:** only 120 ms color/border transitions on hover/focus; disabled under
  `prefers-reduced-motion: reduce`.

### 2.4 Token mapping

| Token | SCSS variable | CSS custom property | Bootstrap variable(s) fed |
|-------|---------------|---------------------|---------------------------|
| primary | `$pc-primary` | `--pc-color-primary` | `$primary`, `$link-color`, `$focus-ring-color`, `$form-check-input-checked-bg-color` |
| primary-hover | `$pc-primary-hover` | `--pc-color-primary-hover` | `$link-hover-color` |
| accent | `$pc-accent` | `--pc-color-accent` | — (custom components only) |
| text | `$pc-text` | `--pc-color-text` | `$body-color`, `$headings-color` |
| text-muted | `$pc-text-muted` | `--pc-color-text-muted` | `$text-muted`, `$secondary-color`, `$form-text-color` |
| border | `$pc-border` | `--pc-color-border` | `$border-color`, `$table-border-color` |
| border-strong | `$pc-border-strong` | `--pc-color-border-strong` | `$input-border-color`, `$secondary` |
| bg-page | `$pc-bg-page` | `--pc-color-bg` | `$body-bg` |
| bg-surface | `$pc-bg-surface` | `--pc-color-surface` | `$card-bg`, `$input-bg`, `$table-bg` |
| bg-muted | `$pc-bg-muted` | `--pc-color-surface-muted` | `$table-head-bg` (custom), `$pagination-disabled-bg` |
| success / warning / danger / info | `$pc-success` … | `--pc-color-success` … | `$success`, `$warning`, `$danger`, `$info` (+ `$form-feedback-invalid-color`) |
| font family | `$pc-font-family` | `--pc-font-family` | `$font-family-base` |
| type scale | `$pc-font-size-*` | `--pc-font-size-*` | `$h1-font-size`…, `$font-size-sm`, `$btn-font-size` |
| spacing | `$pc-space-1`…`7` | `--pc-space-1`…`7` | `$spacers` |
| radius | `$pc-radius-sm/base/lg` | `--pc-radius-*` | `$border-radius-sm`, `$border-radius`, `$border-radius-lg` |
| shadows | `$pc-shadow-sm/md` | `--pc-shadow-*` | `$box-shadow-sm`, `$box-shadow` |

Technical note: the CSS is compiled by **libsass** (Maven profile `css`), so the SCSS uses `@import`
only (no `@use`/`math.div`), as Bootstrap 5.3 itself still supports.

## 3. Components (one style each)

| Component | Style |
|-----------|-------|
| **Navbar** | White surface, 1px bottom `border`, `sm` shadow. Left: brand mark (accent icon + "PetClinic" wordmark, links home). Items: Home, Find owners, Veterinarians, each icon + label. Active item: `primary` text on `primary-subtle` background with a 3px `primary` bottom indicator, plus `aria-current="page"`. The demo "Error" entry sits at the far right in `text-muted`, small, without emphasis. Below 992px it collapses behind a labelled toggle button (`aria-controls`, `aria-expanded`). |
| **Page header** | `h1` title, optional one-line muted lead, primary action aligned right on desktop, full width under the title on phones. One `h1` per page; sections use `h2`. |
| **Buttons** | Height 2.5rem, radius `base`, label weight 600. *Primary*: `primary` fill, white text. *Secondary*: white fill, `border-strong` border, `text` color. *Danger*: `danger` fill, white text (defined for future use; no destructive action exists today). *Link button*: text-only, `primary`, for low-priority actions such as "Edit pet". Icons optional, left of the label, never alone. |
| **Inputs** | Label above the field (never placeholder-only), `label` type. Required fields: terracotta `*` after the label (`aria-hidden`) plus `aria-required="true"` on the control and a one-line legend "Fields marked * are required" at the top of the form. Error: field border and message in `danger`, message directly under the field with an icon, linked via `aria-describedby`, `aria-invalid="true"`. Hint text in `text-muted` `small`. Server-side validation only (no browser `required`, so the existing messages stay authoritative). |
| **Select** | Same as inputs (Bootstrap `form-select`). |
| **Tables** | White surface, radius `lg`, 1px `border` outline, header row `bg-muted` + `caption` type in `text-muted`, `<th scope="col">`, row separators in `border`, hover tint on rows that contain a link. No zebra striping. Below 576px rows become stacked blocks (label from a `data-label` attribute filled with the same message key as the header) — no horizontal page scroll. |
| **Cards** | White surface, 1px `border`, radius `lg`, `sm` shadow, padding `5`. Used for: owner contact details, each pet, a form. Never nested; a pet card may contain a table, not another card. |
| **Empty states** | Inside the area that would hold the data: muted icon, one sentence that says what is missing, one action button. Example: *No owners found for "Zzyzx"* + *Add owner*. |
| **Flash messages** | Alert at the top of `main`, below the page header: subtle tinted background, left icon, text, dismiss button. `role="status"` / `aria-live="polite"` for success, `role="alert"` for errors. They stay until dismissed (the current 3-second auto-hide is removed: it is an inline script and too fast to read — WCAG 2.2.1). |
| **Pagination** | Shared fragment `fragments/pagination.html`: Bootstrap `.pagination` inside `<nav aria-label="…">` with Previous / numbered pages / Next, current page `primary` with `aria-current="page"`, disabled ends rendered as non-links, plus a "Page 2 of 3" status. The former First/Last icon links are dropped (two or three pages in practice); their keys stay in the files. |
| **Badges** | Neutral `bg-muted` + `text` color, radius `sm`, used for pet type and vet specialties. |
| **Footer** | One muted line with the application name. The Spring/VMware logos are removed. |

## 4. Icons and fonts

### Icons — Bootstrap Icons 1.13.1 (MIT)

- Proposal: replace Font Awesome 4.7 (2016, unmaintained) with **Bootstrap Icons**, the set made for
  Bootstrap, consistent 16px grid and stroke.
- Delivery: pinned webjar `org.webjars.npm:bootstrap-icons:1.13.1` in `pom.xml` (same pattern as
  Bootstrap), served by the application under `/webjars/bootstrap-icons/font/bootstrap-icons.min.css`
  with its `woff2` font. It is therefore covered by OWASP Dependency-Check and Trivy. **Requires your
  approval for the `pom.xml` change.**
- The `font-awesome` webjar dependency and `webjars-font-awesome.version` property are removed once no
  template uses them.
- Usage: about a dozen icons, always `aria-hidden="true"` next to visible text — never an icon alone:
  `house` (Home), `search` (Find owners), `heart-pulse` (Veterinarians), `bug` (Error demo),
  `person-plus` (Add owner), `pencil` (Edit), `plus-lg` (Add pet), `calendar-plus` (Add visit),
  `chevron-left` / `chevron-right` (pagination), `check-circle` / `exclamation-circle` (messages),
  `x-lg` (dismiss), `inbox` (empty state).

### Font — Atkinson Hyperlegible Next (SIL OFL 1.1)

- Self-hosted `woff2` in `src/main/resources/static/resources/fonts/` with `OFL.txt` committed next to
  it; `font-display: swap`; Latin + Latin-extended + Cyrillic glyphs.
- Source: the official Google Fonts repository (`github.com/googlefonts/atkinson-hyperlegible-next`).
  **Downloading the font files needs your go-ahead.**
- Removed: Montserrat and Varela Round (`.eot/.svg/.ttf/.woff`) and the Spring logo images
  (`spring-logo*.png`, `spring-logo.svg`); `pets.png` goes when the welcome and error pages are redone.
- Files: `fonts/atkinson-hyperlegible-next-variable.woff2` (variable, weights 200–800, 48 KB) and
  `fonts/atkinson-hyperlegible-next-OFL.txt`.
- Alternative if you prefer zero font files: a system stack
  (`system-ui, "Segoe UI", Roboto, sans-serif`) — fastest and licence-free, but less distinctive and
  renders differently per OS.

## 5. Per-screen intent

| Screen | Primary action | Obvious next step / notes |
|--------|----------------|---------------------------|
| **Welcome** | Search an owner by last name (inline search field on the page) | Three shortcuts: Find owners, Add owner, Veterinarians, each with one line of real UI copy. No hero, no image. |
| **Find owners** | *Find owner* (search form, field gets focus first) | Secondary *Add owner*. Empty field lists all owners. "Not found" renders as an empty state: *No owners found for "X"* + *Add owner*. |
| **Owners list** | *Add owner* (header) | Owner names link to their details; *Find owners* secondary in the header; pagination below ("Page 1 of 2", Previous / pages / Next). |
| **Owner details** | *Add pet* | Header: owner full name (`h1`, "First Last") with *Edit owner* secondary. Left: contact card (address, city, telephone). Right/below: one card per pet with name, type badge, birth date, its visits table (date `yyyy-MM-dd` + description, newest first as already ordered) and *Add visit* / *Edit pet* actions. Empty states for no pets / no visits. Flash message at the top. |
| **Owner form** | *Add owner* / *Update owner* (last in tab order) | *Cancel* returns to the owner (edit) or to Find owners (new). Inline errors under each field. |
| **Pet form** | *Add pet* / *Update pet* | Context line "Owner: First Last"; *Cancel* back to the owner. |
| **Visit form** | *Add visit* | Pet summary (name, type, birth date, owner) above the form, previous visits below; *Cancel* back to the owner. |
| **Veterinarians** | — (read-only reference list) | Table with specialties as badges, "none" in muted text; pagination. |
| **Error** | *Back to home* | Plain-language message based on the status; the exception message moves into a collapsed "Technical details" block (`<details>`), still present for demos. |

## 6. Template structure

- `fragments/layout.html` — skip link, header/navbar, `main`, footer. Pages pass their content as a
  `th:fragment="content"` block (`layout (~{::content}, 'owners')`) instead of their whole `<body>`,
  which removes the nested `<body>` the old layout produced.
- `fragments/inputField.html` / `selectField.html` — signature `(label, name, type|items, required)`;
  labels always come from message keys.
- `fragments/flash.html` — success / error flash messages (`message`, `error`).
- `fragments/pagination.html` — `pagination (path)`, links keep the existing `?page=N` URLs.

## 7. Responsive and accessibility rules

- Breakpoints checked: **375px**, **768px**, **1440px**. Navbar collapses below 992px; header actions
  stack below 576px; tables stack below 576px; owner details is two columns from 992px.
- `<html th:lang>` set from the current locale; skip link "Skip to main content"; landmarks
  `header`/`nav`/`main`/`footer`; headings in order; `button` for actions, `a` for navigation.
- Visible focus on every interactive element (see focus ring token); no `outline: none` without a
  replacement.
- Known limitation: Persian (`fa`) is right-to-left. Proper RTL needs Bootstrap's RTL build and
  `dir="rtl"`; proposed as a follow-up, not part of this milestone.

## 8. Internationalization

### New message keys

| Key | English value |
|-----|---------------|
| `appName` | PetClinic |
| `skipToContent` | Skip to main content |
| `nav.main` | Main navigation |
| `nav.toggle` | Show or hide navigation |
| `footer.text` | Spring PetClinic sample application |
| `welcome.lead` | Search for an owner or start a frequent task. |
| `welcome.shortcuts` | Frequent tasks |
| `welcome.findOwners` | Look up an owner, their pets and visit history. |
| `welcome.addOwner` | Register a new owner before adding their pets. |
| `welcome.vets` | See the clinic's veterinarians and their specialties. |
| `findOwners.lead` | Search by last name. Leave the field empty to list all owners. |
| `owners.notFound` | No owners found for "{0}" |
| `owners.notFound.hint` | Check the spelling, or register them as a new owner. |
| `newOwner` | New owner |
| `newPet` | New pet |
| `newVisit` | New visit |
| `addPet` | Add Pet |
| `updatePet` | Update Pet |
| `cancel` | Cancel |
| `requiredLegend` | Fields marked * are required |
| `contactDetails` | Contact details |
| `noPets` | No pets registered yet. |
| `noVisits` | No visits recorded yet. |
| `pagination` | Pagination |
| `pageOf` | Page {0} of {1} |
| `dismiss` | Dismiss |
| `error.details` | Technical details |
| `error.backHome` | Back to home |

Existing hard-coded labels found during the inspection will be moved to existing keys: the pet form
labels `'Name'`, `'Birth Date'`, `'Type'`, the visit form labels `'Date'`, `'Description'`, the
"Visit" heading and the *Add Pet* / *Update Pet* button texts.

### Translation status

- Translated: `de`, `es`, `pt`, `ru`, `tr`, `ja`, `ko` — **please have a native speaker on the team
  review them**.
- English placeholder (to be translated by the team): **`fa`, `hi`** — all new keys.
- `messages_en.properties` stays empty (the test uses `messages.properties` as the English fallback).

### Out of scope, noted for the team

- Flash messages ("New Owner Created", …) and Bean Validation messages ("must not be blank") are
  produced in English by Java code / Hibernate Validator; translating them means touching
  controllers, which this milestone does not do.
- Owners list pagination links (`/owners?page=N`) drop the `lastName` filter; fixing it means a route
  parameter change and is left to the owners of the controller.
- Persian (`fa`) right-to-left layout (Bootstrap RTL build + `dir="rtl"`) — proposed follow-up.
- `favicon.png` is still the Spring leaf; a PetClinic icon can replace it later.

## 9. Evidence

- `docs/evidence/ui/before/` — every screen at 1440px and 375px (768px included), captured from the
  seeded H2 demo data (fictitious owners and pets only).
- `docs/evidence/ui/after/` — same file names after the redesign.

Screen list and file names: `01-welcome`, `02-find-owners`, `03-find-owners-not-found`,
`04-owners-list`, `05-owner-details` (owner 6), `06-owner-form-errors`, `07-pet-form`,
`08-visit-form`, `09-vets`, `10-error` — suffixed `-1440`, `-375`, `-768`.

## 10. Changes outside the UI files

- `pom.xml`: `org.webjars.npm:font-awesome:4.7.0` replaced by
  `org.webjars.npm:bootstrap-icons:1.13.1` (approved).
- `CrashControllerIntegrationTests.triggerExceptionHtml`: the error page title is now the page `h1`
  instead of an `h2`; the assertion expects `<h1` / `</h1>` around "Something happened..." (approved,
  to be acknowledged by the owner of the tests in the pull request review). The smoke test script is
  unchanged.

## 11. Verification

| Check | Result |
|-------|--------|
| `./mvnw -B verify` (Docker running) | 95 unit + 7 integration tests green; format and nohttp checks pass |
| `I18nPropertiesSyncTest` | passes (same keys in every file, no hard-coded template text) |
| Smoke-test strings | `Betty Davis`, `Harold Davis` on `/owners?lastName=Davis`; `James Carter` on `/vets.html` |
| Keyboard | Tab order checked on all 9 screens at 1440px: skip link, navigation, page actions, fields, then primary button; every stop shows the focus ring (date inputs included). Mobile menu opens with Enter (`aria-expanded` updates). |
| Responsive | Every screen captured at 375, 768 and 1440px; tables stack on phones, no horizontal page scroll |
| Inline styles / scripts | none (`grep 'style="'` and `<script>` blocks in templates: 0) |
| External URLs in templates / SCSS | none besides the Thymeleaf XML namespace |
| `!important`, `<img>` without `alt`, `<th>` without `scope` | none |
