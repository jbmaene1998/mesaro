# Agasari pre-launch test plan

**Date:** 13 December 2026  
**Product:** Agasari (repository and packages stay `mesaro`)  
**Deadline for this pass:** 18 December 2026  
**Environment:** local full stack and automated suites only. Staging is out of scope until after merges. No production or staging data. No Stripe secret keys.

## How to read a result

| Status | Meaning |
|--------|---------|
| PASS | Exercised and the observed behaviour matches the promise |
| FAIL | Exercised, or the code was inspected where a run cannot exist, and the promise is not met |
| BLOCKED | Could not be executed here (no inbox, no Stripe keys, no physical phone, staging left untouched) |
| NOT IMPLEMENTED | The product does not contain the behaviour. Reported as FAIL in the promise table |

## Suites

| Suite | Command | Notes |
|-------|---------|--------|
| Backend unit | `SESSION_STORE_TYPE=none ./mvnw -B test` | Surefire excludes `*IntegrationTest.java` |
| Backend integration | `SESSION_STORE_TYPE=none ./mvnw -B -Pdocker-tests verify` | Postgres `localhost:55432` database `mesaro`, user/password `mesaro`. Redis on `6379` if sessions are redis; CI and this pass set `SESSION_STORE_TYPE=none`. Test profile disables the process-wide rate limiter |
| Frontend unit | `npx vitest run` | Includes `auth-context.test.tsx` |
| Frontend types | `npx tsc -p tsconfig.json --noEmit --incremental false` | `tsc -b` fails with TS6310 because `tsconfig.node.json` is composite and the root sets `noEmit` |
| Frontend lint | `npm run lint` | ESLint 9 flat config is `frontend/eslint.config.js`. The 13 Dec run reported 16 errors and 0 warnings |
| Playwright | `npx playwright test` | `E2E_BASE_URL` or `PLAYWRIGHT_BASE_URL` targets a remote stack (staging later). Local default starts Vite on `127.0.0.1:3000`. Non-CI projects: Chromium, Firefox, WebKit, Pixel 7, iPhone 14. CI stays Chromium only |

Synthetic identities only: `*@example.com`, `+32000000000`, names such as `QA Guest`. Demo seed (`admin@demo.com` / `demo123`, slug `demo-restaurant`) is local fixture data, not a customer.

## Feature areas and edge cases

### 1. Owner signup and email verification

- Register at `/register`. Login before verification returns `EMAIL_NOT_VERIFIED`.
- Verify with the token from the email. Resend. Expired and reused tokens.
- Edge: duplicate email, invalid email, huge payload, accents and long names, double submit.
- **BLOCKED here:** real inbox delivery.

### 2. Login and roles

- Owner, manager, staff. Billing and restaurant settings are owner-only. Staff can seat, complete, no-show, cancel, switch tables. Manager adds shifts, staff, closures, reports.
- Expired access token refreshes. Logout denylists the access token. Wrong password. Unverified account.

### 3. Restaurant setup and go-live wizard

- `/onboarding`: restaurant (slug immutable), tables, shifts, rules, booking on, share link, optional staff.
- Banner must reach complete when booking is live, including a browser that never opened the share step (issue #95).

### 4. Opening hours, vacations, absences

- Shifts with last seating time and max covers. Closures hide dates from guest availability. Staff leave request and manager approval. Midnight-crossing shifts.

### 5. Tables, floor, timeline

- Tables, areas, combinations. Dashboard and `/timeline`. Timeline opens at the earliest service start, not midnight (issue #96). No live push: refresh shows new bookings.

### 6. Public booking and widget

- `/r/:slug` and `/embed/:slug`. Date, shift, party size, guest details, confirm. No guest account.
- Past dates, party size above the restaurant maximum, fully booked slot, double submit, XSS and SQL text stored as text, slow network.

### 7. Holds and concurrency

- Hold default about 3 minutes, then release. Two guests on one table: one hold wins. Overlapping confirms do not both become active reservations.

### 8. Confirm, cancel, modify

- Guest cancel uses confirmation code plus cancel token.
- Guests cannot modify or reschedule (FAQ). Staff change the booking in the app. Already tracked as #84 and #85. Do not refile.

### 9. Guest emails EN/NL/FR/ES

- Promise: confirmation with ICS in the restaurant language. Code today is English only (issue #90).
- Reminder job exists (about 2 hours before). Production switch is **[CONFIRM]**.
- **BLOCKED:** real delivery and spam-folder checks.

### 10. Reports

- Period summary and CSV. Marketing claims for daily/weekly/monthly covers, occupancy, and no-shows are **[CONFIRM]** against the actual summary.

### 11. Billing and VAT

- Owner checkout and portal. Trial is 14 days, set in `UserAccount` when `trialEndsAt` is null. Price story is €49.99 per restaurant per month.
- PAST_DUE grace is 7 days in `BillingService`.
- VAT, reverse charge, Spanish IVA, credit notes, and gapless invoice numbers are not in the code (issue #92). Do not add Stripe keys. Do not build Stripe Tax in this pass.

### 12. Outbox, retries, rate limit

- Outbox worker retries and dead-letters. GDPR must also clear guest data from outbox payloads (issue #94).
- Rate limit returns 429 and `Retry-After`. The test profile turns the limiter off so the suite does not exhaust the in-memory bucket. Unit tests still cover it.

### 13. Tenant isolation

- A staff member of restaurant A cannot read or cancel restaurant B. `X-Restaurant-Id` must match the path or query.

### 14. GDPR

- Guest PII on completed, no-show, and cancelled reservations is anonymised after 365 days.
- Owner export does not exist (issue #93).
- Account deletion is a separate soft-delete plus purge (default 7 days), not the 365-day guest rule.
- After erasure, grep logs and outbox for the synthetic email and phone.

### 15. Cookie consent

- Analytics events wait for consent. Google Fonts on marketing CSS do not (issue #91).

### 16. Time zones and DST

- Europe/Brussels and Europe/Madrid, last Sunday of March (spring forward) and last Sunday of October (fall back).
- America/New_York gap is covered by `DstBookingIntegrationTest` and `TimeServiceDstTest`.
- Midnight-crossing slots. Past dates. Minimum notice and maximum days ahead.

### 17. Browsers

- Desktop Chromium, Firefox, WebKit. Mobile emulation: Pixel 7 and iPhone 14 (WebKit).
- `docs/qa/manual-phone-checklist.md` is for the founder on a real phone against staging later. Do not run it against staging in this pass.
- UX and accessibility audit is PRs #79 and #80 and issues #82–#88. Do not repeat it and do not file duplicates.

### 18. Support promises

Every FAQ and onboarding-checklist promise maps to a row in the QA report. **[OPEN]** and **[CONFIRM]** items stay BLOCKED until the founder or counsel answers them.
