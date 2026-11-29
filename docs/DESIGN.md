# PetClinic UI design brief

Milestone J3.5, second iteration: **"Friendly front desk"**. It replaces the first, calm direction
(Atkinson only, pine and terracotta, top navbar) after feedback asking for more personality.

Scope:

- Thymeleaf templates, SCSS, static resources and message files.
- One small, approved, read-only Java change that feeds the home page (§10).

Routes, form field names, model and flash attributes do not change.

## 1. Concept

A clinic tool with a smile. PetClinic is used all day by receptionists and vets. It should feel like
walking into a good neighbourhood practice: warm, tidy and a little bit charming, and never childish.

Principles:

- **Personality in the details, not the chrome.** The layout is quiet and businesslike. The charm
  lives in small, intentional places:
  - the pet icons;
  - one illustration per empty or error state;
  - friendly microcopy;
  - the soft display face.
- **Color means something.** Each pastel is tied to a meaning, and the same pet type or specialty has
  the same color everywhere:
  - a pet type: cat is peach, dog is butter, bird is sky, hamster is lilac, lizard is mint, snake is
    rose;
  - a vet specialty;
  - a statistic.
- **Real data only.** The home page shows live counts and the latest visits from the database.
  Nothing on it is a mock-up.
- **One system everywhere.** The same tokens, radius, components and tone are used on every page.
- **Accessible by construction.** WCAG 2.1 AA contrast, a visible focus ring, semantic HTML and a
  keyboard-first approach.

Explicitly out:

- gradients, glassmorphism, glows and decorative blobs;
- emoji used as icons, oversized mascots and confetti;
- fake numbers and generic grids of KPI cards;
- card-inside-card nesting, inline styles and inline scripts.

## 2. Design tokens

All tokens are in `src/main/scss/_tokens.scss`. They feed Bootstrap's SCSS variables before Bootstrap
is imported (`_bootstrap-variables.scss`). They are also exposed on `:root` as `--pc-*` custom
properties (`_root.scss`).

No layer file (`_base`, `_layout`, `_components`, `_pages`) holds a raw size, color, radius,
offset or duration: each goes through a `--pc-*` property. Component sizes are tokens too, so they
can be found and tuned in one place:

- control heights (`sm`, `xs`, `search`);
- icon steps (`sm` 1rem · `md` 1.375 · `lg` 1.625 · `xl` 1.75rem, `inline` 1.25em);
- illustration widths (`xs` 7.5rem · `sm` 8.5 · `md` 11rem);
- text measures (`sm` 28rem · `md` 34 · `lg` 38rem);
- bar and timeline marks;
- motion offsets (`lift-sm` -1px, `lift-md` -2px, `nudge` 3px, `wiggle` -10deg).

### 2.1 Color

Contrast ratios use these backgrounds:

| Background | Hex |
|------------|-----|
| page (oat) | `#FBF7F2` |
| surface | `#FFFFFF` |
| sidebar / muted surface | `#F4EDE3` |

| Token | Hex | Role | vs page | vs surface | vs sidebar |
|-------|-----|------|--------:|-----------:|-----------:|
| `ink` / `text` | `#2B2622` | Body text, headings, illustration lines | 14.03 | 14.97 | 12.88 |
| `text-muted` | `#685F57` | Secondary text, table headers, hints | 5.85 | 6.24 | 5.37 |
| `primary` (fern) | `#21675B` | Primary buttons, links, active nav, focus ring | 6.24 | 6.65 | 5.73 |
| `primary-hover` | `#1A5249` | Hover / pressed primary | 8.39 | 8.95 | 7.70 |
| `accent` (apricot) | `#E58A63` | Brand paw tile and illustration details only, never text | — | — | — |
| `accent-ink` | `#A3472C` | Required `*` marker | 5.63 | 6.01 | 5.17 |
| `border` | `#E8DFD3` | Decorative separators only | — | — | — |
| `border-strong` | `#8C8076` | Input, tile and secondary-button borders (needs ≥ 3:1) | 3.60 | 3.84 | 3.31 |
| `success` / `warning` / `danger` / `info` | `#2E6B3C` / `#875500` / `#B02A21` / `#2A5D8C` | Status | 5.99 / 5.91 / 6.15 / 6.47 | 6.39 / 6.31 / 6.56 / 6.90 | 5.50 / 5.43 / 5.65 / 5.94 |

White on `primary` is 6.65:1, and white on `primary-hover` is 8.95:1.

**Pastels.** Each pastel is a fill plus an "ink" used for the icon and text on top of it. Every ink is
at least 4.5:1 on its pastel and on white.

| Tone | Fill | Ink | Ink on fill | Meaning |
|------|------|-----|------------:|---------|
| peach | `#FBE4D8` | `#9C4529` | 5.21 | cat · owners statistic |
| butter | `#F8EDC6` | `#7A5710` | 5.60 | dog · pets statistic |
| sky | `#DEEBF7` | `#2C5C8A` | 5.77 | bird · radiology · vets statistic |
| lilac | `#EAE3F6` | `#5D4893` | 5.98 | hamster · other specialties |
| mint | `#DDF0E6` | `#2B6A4E` | 5.40 | lizard · dentistry · visits statistic |
| rose | `#F9DFE5` | `#983A54` | 5.45 | snake · surgery |
| sand | `#F1EAE0` | `#685F57` | 5.23 | unknown pet type · general practice |

Owner and vet avatars pick one of the six tones from their id, so a person keeps the same color
everywhere.

### 2.2 Typography

Two families, both self-hosted under the SIL Open Font License:

- **Fraunces** (variable, `SOFT` axis at 100, `WONK` off) is the display face. It is used for page
  and section titles, numbers, the brand and the owner initials. It is a soft, slightly storybook
  serif: warm without being cute. One latin `woff2` file of 131 KB.
  - Non-latin locales (ru, ja, ko, fa, hi) fall back to Georgia / the system serif for headings.
- **Atkinson Hyperlegible Next** (variable, 48 KB) is used for everything else. It was designed for
  character distinction (`I l 1`, `0 O`), which matters for names, phone numbers and dates.

| Token | Size | Face / weight | Use |
|-------|------|---------------|-----|
| `display-lg` | 2.25rem (1.625rem < 576px) | Fraunces 620 | Home greeting |
| `display` | 2rem (1.625rem < 576px) | Fraunces 620 | Page title `h1` |
| `heading` | 1.375rem | Fraunces 620 | Section / card title `h2` |
| `subheading` | 1.125rem | Atkinson 700 | `h3` |
| `body` | 1rem | Atkinson 400 | Text, inputs, table cells |
| `label` | 0.9375rem | Atkinson 600 | Labels, buttons |
| `small` | 0.875rem | Atkinson 400 | Meta text, hints |
| `caption` | 0.8125rem | Atkinson 700, uppercase, +0.04em | Table headers, eyebrows |

Dates, phone numbers and counts use `tabular-nums`.

### 2.3 Shape, spacing, motion

- **Spacing:** a 4 px grid that replaces Bootstrap's `$spacers`: `1` 0.25rem · `2` 0.5 · `3` 0.75 ·
  `4` 1 · `5` 1.5 · `6` 2 · `7` 3rem.
- **Radius:**
  - `sm` 8px: chips' inner parts;
  - `base` 12px: inputs, tiles, nav items, the brand mark;
  - `md` 14px: large icon chips;
  - `lg` 18px: cards, tables;
  - pill: buttons, search field, chips, pagination.
- **Shadows:** two levels.
  - `sm` is a near-invisible lift for surfaces at rest.
  - `md` is used for hover on clickable surfaces.
- **Focus ring:** a 3px `primary` outline with a 2px offset on every interactive element. The search
  field draws it around the whole pill, and the pet type tiles draw it on the visible tile.
- **Motion:**
  - 140 ms color and border transitions;
  - a 2px lift on hoverable cards and the primary button;
  - the chevron of quick actions slides 3px;
  - the brand paw tilts on hover.
  - All movement is wrapped in `prefers-reduced-motion: no-preference`.

## 3. Layout

- **Sidebar (≥ 992px).** A 16rem column in the warm sidebar tone. Top to bottom:
  - the brand: apricot paw tile and "PetClinic" in Fraunces;
  - navigation: Home, Owners, Veterinarians. The active item is a white pill with a 3px fern edge
    and `aria-current="page"`;
  - the primary *Add Owner* button;
  - at the bottom, the napping-cat illustration with "Shh, patients are napping.";
  - the quiet *Error* demo link.

  The panel is sticky, so the navigation stays visible on long pages.
- **Below 992px.** A sticky top bar shows the brand and a round menu button. The same sidebar markup
  opens as a Bootstrap off-canvas drawer (`offcanvas-lg`), so there is one navigation in the HTML,
  not two. The drawer is a focus-trapped dialog with a close button.
- **Content.** Maximum width 72rem; gutters are 1rem on phones and 2rem from 768px.

## 4. Components

| Component | Style |
|-----------|-------|
| **Buttons** | Pill shape, 2.75rem tall. *Primary*: fern fill, white label. *Secondary*: white with a `border-strong` outline. *Link*: text only. `btn-sm` (2.25rem) is used inside pet cards. Icons always sit next to a label. |
| **Inputs** | 12px radius, `border-strong` outline that darkens on hover, label above. Required fields have an `accent-ink` `*` plus `aria-required`. Errors use the `danger` border with a message and icon under the field (`aria-invalid`, `aria-describedby`). |
| **Search** | A single pill: search icon, borderless field and the attached primary button. The button keeps only its arrow below 576px (the label stays for screen readers). |
| **Pet type picker** | Radio tiles (`fieldset` + `legend`) with the pet icon. The checked tile takes its type's pastel and ink. Same field name (`type`) and values as the old `<select>`. Server-side validation is unchanged. |
| **Cards** | White, 18px radius, `sm` shadow, 1.5rem padding, title in Fraunces. Never nested. |
| **Tables** | Inside a rounded card. Uppercase caption headers on the sidebar tone. Below 576px rows stack into labelled blocks; the name row becomes the block's title. |
| **Chips** | Pill on a tone (pet type with its icon, specialty). |
| **Avatars** | Initials on a tone; the owner profile uses the large Fraunces version. |
| **Icon chips** | 2.5 / 3rem rounded squares on a tone, used for statistics, quick actions, form titles and pet cards. |
| **Timeline** | A pet's visits as a vertical line with dots in the pet's ink, date then description. |
| **Empty states** | Small illustration, one friendly sentence, one action. Dashed border when it replaces content; a quiet filled variant inside cards. |
| **Flash messages, pagination** | Same behavior as before, restyled: pill page links and a "Page X of Y" status. |

## 5. Icons and illustrations

- **Bootstrap Icons 1.13.1** (webjar, MIT) for interface icons.
- **Pet icons:** a hand-drawn SVG sprite at `static/resources/images/pets.svg`.
  - Seven 24px symbols: `paw` (filled, the brand), `cat`, `dog`, `bird`, `hamster`, `lizard`, `snake`.
  - Drawn with 1.75px round strokes and colored with `currentColor`.
  - `fragments/pet.html` picks the symbol from the pet type name. Unknown types get the paw.
- **Illustrations:** five small SVGs in `static/resources/images/illustrations/`, all decorative
  (`alt=""`). They share one line style: 2.5–3px ink strokes on a single pastel fill with a soft
  ground shadow.

| File | Where |
|------|-------|
| `friends.svg` (dog and cat) | Home greeting, 768px and up |
| `napping-cat.svg` | Sidebar foot, "no visits yet" on home |
| `paw-trail.svg` (paw prints to a magnifier) | Owner search: not found |
| `empty-bed.svg` | Owner without pets |
| `yarn.svg` (tangled yarn ball) | Error page |

## 6. Screens

| Screen | Intent |
|--------|--------|
| **Home** | See the dashboard section below. |
| **Find owners** | Pill search with *Browse all owners* below it. Not found shows the paw-trail illustration, "We sniffed around, but found no owner named "X".", and *Add owner*. |
| **Owners list** | Avatar and name, address, city, phone, and the pets as chips with their type icon; pill pagination. |
| **Owner details** | Profile header (large avatar, name, city, pet count) with *Edit* / *Add new pet*. A contact card with icons. One card per pet: pastel type tile, name, type chip, birth date, actions, and a visit timeline. "No visits yet, a clean bill of health so far." |
| **Owner form** | Icon-chip title, short lead, first/last name and city/phone side by side from 576px. |
| **Pet form** | "A new companion for <owner>", name, the pet-type tiles, birth date. |
| **Visit form** | Form on the left; on the right a pet summary card with its timeline. |
| **Veterinarians** | Avatar and name, specialties as colored chips. No specialty reads "General practice". |
| **Error** | Yarn illustration, "Something happened..." (`h1`, unchanged for the test), "We got a little tangled up on our side.", the status message, *Find owners* / *Back to home*, and collapsed technical details. |

**Home (dashboard)**, top to bottom:

1. A localized date, a greeting that follows the time of day (morning / afternoon / evening), and a
   one-line lead. Both use the clinic's time zone (`petclinic.time-zone`, default `Africa/Tunis`),
   not the server clock, which is UTC in the container.
2. The owner search; the dog-and-cat illustration sits on the right.
3. "At a glance": one card split into four cells. Owners, pets, recorded visits and veterinarians are
   live counts from the database.
4. *Latest visits*: the five most recent, with the pet type tile, the pet, a link to the owner, the
   description and the date.
5. *Quick actions*: add owner, browse owners, veterinarians.
6. *Patients by type*: a labelled bar per pet type, using `<meter>`.

## 7. Template structure

| File | Contents |
|------|----------|
| `fragments/layout.html` | Skip link, top bar, sidebar / drawer, `main`, footer. The `brand` and `menuItem` fragments are defined once and reused. |
| `fragments/pet.html` | `icon (type)`, `chip (type)`, `tile (type, size)` |
| `fragments/person.html` | `avatar (first, last, id, size)` |
| `fragments/petTypeField.html` | `choices (label, name, items)`: the radio tile picker |
| `fragments/inputField.html`, `flash.html`, `pagination.html` | As before |

`fragments/selectField.html` is no longer used and has been removed.

## 8. Responsive and accessibility

- **Responsive.** Checked at 375, 768 and 1440px.
  - The sidebar becomes a drawer below 992px.
  - The glance card is a 2×2 grid below 992px.
  - Tables and header actions stack below 576px.
  - There is no horizontal page scroll.
- **Semantics:**
  - `lang` follows the locale; skip link to `main`;
  - landmarks: top bar `header`, `nav`, `main`, `footer`;
  - one `h1` per page; the glance section has a visually hidden `h2`;
  - lists for the visit feed, the timeline and chips;
  - `fieldset` / `legend` for the type picker.
- **Decorative elements stay out of the accessibility tree.** Icons and illustrations are
  `aria-hidden` or `alt=""`. Every meaning they carry is also written as text: type names, counts
  and dates.
- **Keyboard.** Tab order on every page: skip link, brand, navigation, *Add Owner*, Error demo, page
  actions, fields, primary button. The drawer opens with Enter and moves focus into the panel.
- **Contrast.** All text pairings pass AA (tables above).

## 9. Internationalization

All visible text comes from message keys. The keys are present in every `messages_*.properties`
file; `messages_en.properties` stays intentionally empty.

New keys:

- Navigation and layout: `nav.close`, `sidebar.nap`
- Home greeting and search: `greeting.morning`, `greeting.afternoon`, `greeting.evening`,
  `welcome.searchLabel`, `welcome.searchPlaceholder`
- At a glance: `glance.title`, `glance.owners`, `glance.pets`, `glance.visits`, `glance.vets`
- Home sections: `recentVisits`, `recentVisits.empty`, `quickActions`, `browseOwners`,
  `speciesTitle`, `species.empty`
- Owners and pets: `owners.lead`, `petCount` (a `choice` pattern), `pet.born`, `newOwner.lead`,
  `newPet.lead`
- Vets and error page: `vets.lead`, `vets.general`, `error.lead`

Reworded for the new tone: `welcome.lead`, `welcome.findOwners`, `welcome.addOwner`,
`welcome.vets`, `findOwners.lead`, `owners.notFound`, `noPets`, `noVisits`.

Removed (unused): `welcome.shortcuts`.

Translation status:

- Written for `de`, `es`, `pt`, `ru`, `tr`, `ja`, `ko`. **A native speaker should review them.**
- English placeholder for `fa` and `hi`, as in the first iteration.
- Out of scope, as before: Java-side flash and validation messages, Persian RTL, the favicon.

## 10. Changes outside the UI files

Approved:

- **Home page data (read-only).** No route, form or existing model attribute changes.
  - `OwnerRepository`: `countPets()`, `countVisits()`, `countPetsByType()` and
    `findRecentVisits(Pageable)` (JPQL). Two read-only records were added, `PetTypeCount` and
    `RecentVisit`.
  - `VetRepository`: `count()`.
  - `WelcomeController` adds `ownerCount`, `petCount`, `visitCount`, `vetCount`, `petsByType`,
    `recentVisits` and `now` to the model. `now` is the current time in the clinic time zone.
  - `application.properties`: `petclinic.time-zone=Africa/Tunis`.
- `WelcomeControllerTests`: the repositories are mocked. Three tests cover the overview attributes,
  an empty clinic and the clinic time zone.
- `HomeDashboardIT` (MySQL, Testcontainers): it compares the counts, patients by type and latest
  visits with plain SQL on the same database, checks them against the seeded data, and checks the
  rendered home page.
- `CrashControllerIntegrationTests`: its test context scans only the `system` package and has no
  database. Since the home controller now needs the repositories, the test declares two `@MockitoBean`
  fields (`OwnerRepository`, `VetRepository`). The assertions are unchanged.
- **Fonts.** `fonts/fraunces-variable.woff2` and `fonts/fraunces-OFL.txt`. The licence text is kept
  verbatim; its `http://scripts.sil.org/OFL` URL is listed in `src/checkstyle/nohttp-allowlist.lines`.

From the first iteration, unchanged: the Bootstrap Icons webjar in `pom.xml`, and the `h1` assertion
in `CrashControllerIntegrationTests`.

## 11. Evidence

`docs/evidence/ui/before/` holds the original screens. `docs/evidence/ui/after/` holds this
iteration, with the same file names:

- `01-welcome`
- `02-find-owners`
- `03-find-owners-not-found`
- `04-owners-list`
- `05-owner-details`
- `06-owner-form-errors`
- `07-pet-form`
- `08-visit-form`
- `09-vets`
- `10-error`

Each name is suffixed `-1440`, `-375` and `-768`.

## 12. Verification

| Check | Result |
|-------|--------|
| `./mvnw -B verify` (Docker running) | 98 unit + 10 integration tests green (incl. `HomeDashboardIT` on MySQL); Spring Java Format and nohttp checks pass |
| `I18nPropertiesSyncTest` | passes: same keys in every file, no hard-coded template text |
| Smoke-test strings | `Betty Davis` and `Harold Davis` on `/owners?lastName=Davis`; `James Carter` on `/vets.html` |
| Keyboard | Every stop shows the focus ring. The search field shows it on the pill (`:focus-within`). The drawer opens with Enter. |
| Static checks | No inline styles, no `<script>` blocks, no external URLs, no `!important`; every `<img>` has `alt` |
