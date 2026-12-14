# UX and accessibility

Status: FAIL
Owner: CTO
Last updated: 2026-12-13

The product in this repo is branded **Mesaro** (sand `#f6efe6`, terracotta `#c8553d`, dark green `#3E4A32`). This audit covers WCAG 2.2 AA, which includes every 2.1 AA criterion that EN 301 549 / the European Accessibility Act uses as its baseline. Failures are tagged **2.1 AA** or **2.2-only**.

Local run: Vite on port 3000, Spring Boot dev profile, Postgres seed only. No production or staging systems. Guest created for the confirmation page: `Sample Guest`, `sample.guest@demo.test`, `+10000000000`.

## Score

| Page | Axe serious/critical before | After non-colour fixes | After colour-usage fixes | Score before | Score after both fixes |
| --- | ---: | ---: | ---: | ---: | ---: |
| Landing | 0 (manual contrast fails) | 0 excluding contrast | 0 | 58 | 78 |
| Signup | 1 | 0 excluding contrast | 0 | 62 | 84 |
| Login | 1 | 0 excluding contrast | 0 | 64 | 86 |
| Onboarding | 1 | 0 excluding contrast | 0 | 60 | 80 |
| Owner dashboard | 1 (5 nodes) | 0 excluding contrast | 0 | 55 | 76 |
| Bookings | 1 (2 nodes) | 0 excluding contrast | 0 | 66 | 82 |
| Floor (tables) | 1 (4 nodes) | 0 excluding contrast | 0 | 58 | 80 |
| Timeline | 3 (9 nodes) | 0 excluding contrast | 0 | 42 | 74 |
| Settings | 3 (4 nodes) | 0 excluding contrast | 0 | 48 | 80 |
| Billing | 1 | 0 excluding contrast | 0 | 70 | 84 |
| Public booking | 2 (3 nodes) | 0 excluding contrast | 0 | 46 | 72 |
| Widget | 2 | 0 excluding contrast | 0 | 50 | 74 |
| Confirm hold | 1 (4 nodes) | 0 excluding contrast | 0 | 52 | 78 |
| Confirmation | 1 (2 nodes) | 0 excluding contrast | 0 | 48 | 70 |
| Cancel | 1 | 0 excluding contrast | 0 | 60 | 76 |
| Cancel, missing token | 1 (3 nodes) | 0 excluding contrast | 0 | 55 | 74 |
| Guest modify | no route | no route | no route | blocked | blocked |

Scores are 0–100 judgement scores, not Lighthouse. Axe “after” is the Chromium `@axe-core/playwright` run with tags `wcag2a`, `wcag2aa`, `wcag21a`, `wcag21aa`, `wcag22aa`. The non-colour suite disables `color-contrast` on purpose. The colour-usage suite does not. Both runs reported **0 serious or critical** violations on the rows above once their scope was applied. Landing’s before-count of 0 is an axe miss: small terracotta text and white-on-terracotta buttons fail 1.4.3 when measured directly (see contrast).

Lighthouse accessibility after the colour-usage change: landing 100, public booking 100, login 98 (heading-order only). Before that change the same pages scored 96, 96, and 94, all failing color-contrast.

Usability stays FAIL after the code fixes. Guests still cannot modify a booking, and the confirmation screen does not link to cancel.

## Contrast (verified)

Ratios use the WCAG 2 relative-luminance formula. The three brand hex values are unchanged.

| Pair | Ratio | Normal text 4.5:1 | Large text 3:1 | Tag |
| --- | ---: | --- | --- | --- |
| Dark green `#3E4A32` on cream `#f6efe6` | **8.25** | pass | pass | — |
| Terracotta `#c8553d` on cream | **3.82** | fail | pass | 2.1 AA 1.4.3 |
| White `#ffffff` on terracotta `#c8553d` | **4.35** | fail | pass | 2.1 AA 1.4.3 |
| White on token primary `hsl(10 54% 51%)` ≈ `#c6553f` | **4.40** | fail | pass | 2.1 AA 1.4.3 |
| White on terracotta-deep `#b94a33` | **5.13** | pass | pass | — |
| White on dark green | **9.42** | pass | pass | — |
| Cream on dark green | **8.25** | pass | pass | — |
| Olive-soft `#5c6658` on cream | **5.26** | pass | pass | — |
| Muted foreground on cream | **4.94** | pass | pass | — |
| Error red at 48% lightness on a tinted alert | **4.19** | fail | pass | 2.1 AA 1.4.3 |

Large text means at least 24px, or at least 18.67px and bold (700). `text-sm` (14px) and `font-semibold` (600) do not qualify. Terracotta is fine for icons (non-text contrast needs 3:1, and 3.82 passes 1.4.11) and for display type at 24px or larger, including the large price.

Places that failed before the colour-usage change:

- Default buttons, badges, and the active app nav: 14px white on terracotta (Sign In, Create account, Check Availability, Continue, New Reservation, Add Table).
- Marketing primary buttons: white on a terracotta gradient. The lighter stop `#d46a52` on cream is only 3.08:1, so white on that stop is worse than 4.35:1.
- Active marketing nav and `.mk-eyebrow` (11.5px): terracotta on cream, 3.82:1.
- Small brass links (`text-sm` / `text-lg`) on the home and pricing pages.
- Timeline legend and blocks: white on `blue-500` (3.68), `green-500` (2.28), `gray-400` (2.54), `red-500` (3.76).
- “Powered by” at `text-muted-foreground/80`: 3.33:1 (`#7c8573` on `#f4eee4`).
- Error copy `#d32222` on the tinted alert `#f2e4da`: 4.19:1.

Direction used in the colour PR, without changing the three hex values: dark green for buttons, links, small headings, and active nav; cream on those buttons; terracotta kept for the logo mark, icons, and large display type. Error red lightness moves from 48% to 42% so alerts clear 4.5:1. Timeline status chips use dark text on a light tint plus a border, with the status word visible.

## Findings

### Blocker

1. **Terracotta used for small text and for button labels.** 2.1 AA 1.4.3. The guest “Check availability” button, owner primary actions, and active nav are the paths a European customer must use. Fix is in the colour-usage PR: olive buttons with cream labels, olive links, terracotta only where the size qualifies or the mark is an icon. Brand hex values stay `#c8553d`, `#f6efe6`, `#3E4A32`.

### Major

2. **Timeline status was colour plus low-contrast white type.** 2.1 AA 1.4.1 and 1.4.3. Blocks showed guest name and party size, with status only in the fill colour and a hover tooltip. Floor cards already print Available / Occupied next to the dot, so the floor is better. The non-colour change prints the status word on the block and drops the invalid ARIA grid. The colour change replaces white-on-bright fills.
3. **Party size, settings fields, and the timeline date had no accessible name.** 2.1 AA 1.3.1 / 4.1.2. Party size was a paragraph beside a Radix select. Settings name, timezone, and locale were unlabeled. Fixed in the non-colour PR (`aria-labelledby`, `htmlFor` / `id`).
4. **Booking errors and results were not announced.** 2.1 AA 4.1.3. Slot errors, closed-day copy, confirm failures, and cancel success/failure had no `role="alert"` or `aria-live`. Confirm field errors were not tied with `aria-describedby`. Fixed in the non-colour PR. Login already tied its field errors.
5. **Explicit guest language was overwritten, so `lang` did not follow the visitor.** 2.1 AA 3.1.1. `html lang` does update from the i18n locale (login `?lang=` was en/nl/fr/es correctly). The booking page then forced the restaurant locale (`es-ES` on the demo seed), so `?lang=en|nl|fr` all became `lang=es` and Spanish copy. Fixed: an explicit URL or saved locale is kept; a first visit with no preference still follows the restaurant and the `lang` attribute follows that.
6. **No skip link, and focus rings were a 1px terracotta shadow.** 2.1 AA 2.4.1 and 2.4.7. Keyboard order itself was sane (logo, nav, language, actions) and Radix dialogs trap focus. Skip links and a 2px offset ring are in the non-colour PR. Ring colour moves to dark green in the colour PR.
7. **Confirmation does not lead to cancel or change.** After a successful hold confirm, the screen shows the code, date, party, and “Add to calendar”. Cancel exists only if the guest still has the session token or the email link. There is no modify route. FAQ states guests cannot reschedule. This is a dead end on the main guest journey.
8. **French and Spanish booking copy drops accents** (`Desole`, `ferme`, `creneau`, `Tamano`, `numero`). Dutch is in better shape. Staff-facing chrome is mostly English even when the locale switcher is NL/FR/ES.

### Minor

9. **Focus Not Obscured and target size.** 2.2-only 2.4.11 and 2.5.8. The analytics banner is `position: fixed` at the bottom and can cover the last focused control until it is dismissed. “Forgot password?” was 117×20px; the dialog close icon was 16px. Those two hit areas are now at least 24px. Most buttons are 36–44px tall. Native 13px checkboxes sit inside a label; 2.5.8 allows the user-agent size when the author has not restyled the control. 44px is a recommendation (2.5.5 is AAA), not an AA fail.
10. **Logo in the header.** The wordmark is an image with `alt="Mesaro"`, about 40–48px tall, on cream. It sits cleanly beside the nav. Decorative hero photos use `alt=""` and `aria-hidden`. No missing alt was found on informative images.
11. **Reflow and text resize.** At 320px CSS width, landing, login, booking, and dashboard did not grow a horizontal page scrollbar (`scrollWidth === clientWidth`). Root font-size 32px (200% text) and 64px (400% text) on the booking page also did not overflow the 1280px viewport, because type and spacing use `rem`. iPhone 14 (390×844), Pixel 7 (412×915), and iPad (820×1180) reflowed the guest form and the owner shell. The timeline remains a wide grid with a note to use the list on a phone.
12. **Reduced motion.** `Reveal`, GSAP text, and Lenis check `prefers-reduced-motion`. With the media feature set, the landing page had no running CSS animations.
13. **Colour blindness.** Floor status is a word plus a dot, so deuteranopia does not hide Available vs Occupied. Timeline blocks needed the status word added above. Emulated vision screenshots of the floor were taken; several later shots fell back to the login screen after the in-memory session expired, so those frames are not evidence.

## Journeys (Nielsen)

Scores are 1 (blocked) to 5 (clear). Friction is what a first-time user hits, not a functional defect list.

### Guest books on a phone

| Step | Score | Note |
| --- | ---: | --- |
| Open the public link | 4 | One card, date, party size, one button. Restaurant name is the heading. |
| Understand the language | 2 | Demo restaurant forces Spanish, including missing accents, unless the visitor already chose a language. Fixed for an explicit choice. |
| See times and pick one | 4 | Slots are buttons with an accessible name. Full slots say “Full”. |
| Confirm details | 3 | Hold timer and form are clear. White-on-terracotta button failed contrast before the colour change. |
| See the confirmation | 3 | Code, date, party, and calendar download are clear. No manage/cancel link on this screen. |
| Cancel | 3 | With the token, the cancel dialog names the code and offers “Keep”. Without the token, the error explains the email link. |
| Modify | 1 | No page. |

End-to-end is plausible inside a minute once the guest reads the language they expected. The missing modify path and the confirmation dead end keep the journey at FAIL.

### Owner, first day to first booking

| Step | Score | Note |
| --- | ---: | --- |
| Marketing | 4 | Offer, price, and “Start now” are obvious. Terracotta nav state failed contrast. |
| Create account | 4 | Short form, password hint, link to sign in. Button contrast failed. |
| Sign in | 4 | Errors are tied to fields. Unverified-email state exists. |
| Onboarding | 3 | Steps are numbered. Continue sits on a failing terracotta button. Demo owner lands mid-wizard because the restaurant already exists. |
| Share the booking link | 3 | Settings copies the link and iframe. Labels were missing until this change. |
| Receive a booking | 4 | It appears on the dashboard and the reservations list. |

### Staff on a tablet during service

| Step | Score | Note |
| --- | ---: | --- |
| Dashboard | 3 | Today’s list, walk-in, and seat/switch actions are visible. Active nav was low contrast. iPad width fits. |
| Floor | 4 | Table name, seats, and a status word. Not colour alone. |
| Timeline | 2 | Dense, colour-coded, and wider than an iPad portrait viewport. Status word is now in the block. Invalid grid semantics removed. |
| Change a booking | 3 | Staff can cancel, seat, complete, or switch table from the reservation. Guests cannot. |

## What was not tested

- VoiceOver on macOS/iOS and NVDA or TalkBack on a physical device. Orca was not available in this environment. The booking accessibility tree was read with Playwright (`ariaSnapshot`): banner, language combobox, main, date textbox “Fecha” or “Date”, party combobox, check-availability button, contentinfo, and the notification region. That is not a screen reader pass.
- A full Lighthouse run is recorded in `docs/qa/ux-a11y-audit.md` when the CLI completed. Axe is the violation source of truth above.
- 200% and 400% browser zoom on a physical display. Text-only resize was simulated by setting the root font-size to 32px and 64px, which is how `rem` type behaves when the user raises the default font size. Browser reflow was a 320px CSS viewport (the WCAG 1.4.10 400% zoom proxy of a 1280px page).
- High-contrast Windows mode, forced colours, and a real switch device.

## Screen reader checklist (still required)

Do this with VoiceOver (Safari, iPhone and Mac) or NVDA (Firefox, Windows). TalkBack on Android for the guest page.

1. Landing: skip link is the first Tab stop and moves focus to `main`. Headings follow without a skipped level that hides a section. Language switcher announces “Language” and the page `lang` changes with it.
2. Booking: date and party size names are announced. After “Check availability”, the result or the error is spoken without moving focus by hand (`polite` / `alert`). A full slot is disabled and named as full.
3. Confirm: each error is spoken with its field. Success announces “Reservation confirmed” and the code.
4. Cancel: the dialog name is the title, Escape or “Keep” returns focus, and success is announced.
5. Dashboard: the nav is a navigation landmark, the active item is current, and a status is not only a colour.
6. Timeline: each block announces guest, status, and party size. Arrow keys move between cells without a trap.
7. Turn on increased contrast and a larger text size and repeat the booking path.

## Fixes

- Non-colour PR: labels, 2px focus ring, skip link, live regions, field errors, `lang` honours an explicit locale, status text on timeline blocks, decorative SVG `aria-hidden`, axe spec that fails on serious or critical violations other than contrast.
- Colour PR, title starts with `[needs CEO review] colour`: where terracotta and white are used. The three brand hex values are not edited.
