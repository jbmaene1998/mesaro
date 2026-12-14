# Mesaro UX and accessibility audit (detailed)

Status: FAIL
Owner: CTO
Last updated: 2026-12-13

Summary for the vault: [flows/UX-accessibility.md](flows/UX-accessibility.md).

Scope: WCAG 2.2 AA on the local dev stack (synthetic seed only). Functional behaviour was left to the other QA pass. Product UI name is Mesaro.

## How it was measured

- axe-core 4.14 via `@axe-core/playwright`, tags `wcag2a`, `wcag2aa`, `wcag21a`, `wcag21aa`, `wcag22aa`. Serious and critical only are gating. A rule is **2.2-only** when its tags include `wcag22*` and not `wcag2a` / `wcag2aa` / `wcag21*`. Everything axe reported in this run was **2.1 AA** (including 1.4.3 contrast and 1.3.1 / 4.1.2 names).
- Contrast math for the brand pairs is independent of axe. Landing reported 0 axe violations because gradient buttons and text on photos are often skipped. Direct measurement still fails those pairs.
- Keyboard: Tab from the top of landing and login. Focus ring computed style recorded.
- Accessibility tree: Playwright `ariaSnapshot` on the public booking page.
- Viewports: 1280×800, iPhone 14 390×844, Pixel 7 412×915, iPad 820×1180, 320×720 reflow.
- Text resize: `documentElement` font-size 32px and 64px (200% and 400% of a 16px root).
- `prefers-reduced-motion: reduce` on the landing page.
- Chromium vision deficiency emulation on the floor (protanopia, deuteranopia, tritanopia, achromatopsia). Later frames in that sequence showed the login page after the session dropped; those are discarded.

### Axe counts

Before any fix, serious/critical **violation groups** (node counts in parentheses):

| Page | Groups | Rules |
| --- | ---: | --- |
| Landing `/` | 0 | axe clean; manual 1.4.3 fails |
| Signup | 1 | color-contrast (1) |
| Login | 1 | color-contrast (1) |
| Onboarding | 1 | color-contrast (1) |
| Dashboard | 1 | color-contrast (5) |
| Bookings | 1 | color-contrast (2) |
| Floor | 1 | color-contrast (4) |
| Timeline | 3 | aria-required-children (1), color-contrast (7), label (1) |
| Settings | 3 | color-contrast (1), label (2), select-name (1) |
| Billing | 1 | color-contrast (1) |
| Public booking | 2 | button-name (1), color-contrast (2) |
| Widget | 2 | button-name (1), color-contrast (1) |
| Confirm | 1 | color-contrast (4) |
| Confirmation | 1 | color-contrast (2) |
| Cancel | 1 | color-contrast (1) |
| Cancel, missing token | 1 | color-contrast (3) |

**Before total:** 21 serious/critical groups, 43 nodes, plus the landing misses. No 2.2-only rule fired. Target-size (2.5.8, 2.2-only) did not fire; undersized controls were measured by hand.

**After non-colour fixes** (labels, focus, live regions, lang, timeline semantics), the same pages: **0** serious/critical with `color-contrast` disabled. Contrast groups remained until the colour-usage change.

**After colour-usage fixes** (buttons, links, nav, eyebrows, timeline chips, footer opacity, error red lightness): **0** serious/critical including contrast, on the same page list, Chromium.

## Contrast alternatives (on brand)

Keep `#c8553d`, `#f6efe6`, `#3E4A32`.

| Use | Before | After |
| --- | --- | --- |
| Primary button | White on `#c8553d` (4.35:1) | Cream `#f6efe6` on `#3E4A32` (8.25:1) |
| Link and active nav text | Terracotta 14px on cream (3.82:1) | Dark green on cream (8.25:1) |
| Eyebrow, 11.5px | Terracotta | Dark green on sand; cream on the dark hero |
| Large display (24px+) | Terracotta | Unchanged; 3.82:1 passes large text |
| Icons | Terracotta | Unchanged; 3.82:1 passes 1.4.11 |
| Status chips | White on blue/green/gray/red | Dark text on a light tint, plus a border and the status word |
| Error text on a tinted alert | 4.19:1 | Destructive lightness 48% → 42% (about 5.2:1 on that tint) |

## Page notes and screenshots

Screenshots are the before state unless noted.

### Landing

![Landing](screenshots/landing-desktop.png)

Header wordmark is intact. “Home” is terracotta at 14px (3.82:1). “Start now” is white on terracotta. Hero cream type sits on a dark scrim and was not an axe failure. No skip link before the fix. First Tab stop was the logo link, then nav, then language.

### Login and signup

![Login](screenshots/login-desktop.png)

![Focus](screenshots/login-focus-email.png)

Focus was a 1px ring. Labels and errors were already associated. “Forgot password?” was 20px tall (2.2-only 2.5.8). Signup placeholders are generic (`Alex Taylor`, `you@restaurant.com`), not real people.

![Signup](screenshots/signup-desktop.png)

### Guest booking

![Booking desktop](screenshots/public-booking-desktop.png)

![iPhone 14](screenshots/booking-iphone14.png)

The demo restaurant locale switched the page to Spanish and `lang=es` even when `?lang=en` was requested. Party size had no accessible name (`button-name`, critical). The primary button failed contrast. At 320px the page did not scroll sideways. Text at 200% root size stayed inside the viewport.

![320px](screenshots/reflow320-booking.png)

![200% text](screenshots/booking-text-200.png)

Widget is the same form without the restaurant header. Same button-name and contrast failures.

![Widget](screenshots/widget-desktop.png)

### Confirm, confirmation, cancel

![Confirm](screenshots/confirm-form.png)

Hold timer in `text-orange-600` was 3.30:1. Field errors were visible but not referenced by `aria-describedby`.

![Confirmation](screenshots/confirmation.png)

Clear code and calendar action. No link to cancel or change. Email is promised and is the only later path.

![Cancel](screenshots/cancel.png)

With a token, cancel is a named dialog. Missing token explains the email link, in low-contrast red on the tinted panel (4.19:1).

There is no `/modify` route. Status for guest modify: **BLOCKED**.

### Owner

![Onboarding](screenshots/onboarding-desktop.png)

![Dashboard](screenshots/dashboard-desktop.png)

![Floor](screenshots/floor-desktop.png)

Floor cards include a status word. Colour is redundant there, which is what 1.4.1 asks for.

![Timeline](screenshots/timeline-desktop.png)

The grid role did not contain only row children (`aria-required-children`, critical, 2.1 AA 1.3.1). The date input had no label. Blocks were colour-coded. iPad portrait does not fit the full grid; the page already points staff at the list on a phone.

![Settings](screenshots/settings-desktop.png)

Name, timezone, and locale failed `label` / `select-name`.

## Usability copy

| Locale | Issue |
| --- | --- |
| EN | Confirmation and cancel are plain. “You’ll receive a confirmation email shortly” does not say how to cancel. |
| NL | Booking strings are readable (`Kies een tijdslot`, `Groepsgrootte`). |
| FR | Accents stripped: `Desole`, `ferme`, `creneau`, `Verification`. Reads as unfinished. |
| ES | Accents stripped: `Tamano`, `numero`, `esta cerrado` without the accent. The demo restaurant forces this locale. |

Empty, loading, and error states exist on booking (closed day, no slots, hold failure) but several were silent to assistive tech until the live-region change.

## Keyboard, zoom, motion, touch

- No keyboard trap found on landing, login, or the booking form. Dialogs use Radix.
- Skip link added to marketing, auth, guest, widget, app shell, and onboarding.
- 320px reflow: no document-level horizontal overflow on landing, login, booking, or dashboard.
- 200% and 400% root font-size: booking page `scrollWidth` stayed equal to `clientWidth` at 1280px.
- Reduced motion: no CSS animation name left running on the sampled landing nodes. `Reveal` and the marketing motion helpers already read `prefers-reduced-motion`.
- Touch: dialog close and the password visibility control are at least 24×24 after the non-colour change. AA does not require 44px.

## Lighthouse

Headless Lighthouse accessibility, Chrome for Testing, local app after the non-colour fixes and before the colour-usage change (terracotta buttons still present). Authenticated pages were not scored: the session lives in memory, and Lighthouse opens a fresh browser that cannot reuse it.

| Page | Score | Failing audits |
| --- | ---: | --- |
| Landing | 96 | color-contrast |
| Login | 94 | color-contrast, heading-order |
| Signup | 94 | color-contrast, heading-order |
| Public booking | 96 | color-contrast |
| Widget | 96 | color-contrast |
| Cancel, missing token | 96 | color-contrast |

Heading order on login and signup is an h1 (Staff Console) followed by an h3 card title. Axe's WCAG tag set did not flag it. It is a minor. Changing CardTitle globally would restyle every card.

The colour-usage change clears color-contrast. A second headless pass on this branch scored landing 100, public booking 100, and login 98. Login's remaining audit is heading-order (h1 then h3), not contrast.

## Not tested

Real VoiceOver, NVDA, or TalkBack. Orca is not installed here. The checklist is in [flows/UX-accessibility.md](flows/UX-accessibility.md). No physical device. No Windows high-contrast / forced-colours mode.
