# Agasari QA report — 13 December 2026

**Product:** Agasari (codebase `mesaro`)  
**Owner:** CTO  
**Deadline:** 18 December 2026  
**Data:** synthetic only (`@example.com`, demo seed). No production or staging data. No Stripe keys added. Nothing was merged. `dev` and `main` were not pushed.

UX and accessibility were not repeated. Those findings stay in PRs #79 and #80 and issues #82–#88.

## What ran

| Suite | Result | Notes |
|-------|--------|--------|
| Backend integration (failsafe) | **241 tests, 2 failures, 0 errors** on `dev` at 22:31 UTC | Both failures are `AdminReservationLifecycleIntegrationTest`. After 23:00 minus the default 90 minutes, `now + 20 minutes` does not fit the shift. Fixture duration is now 15 minutes. The class was re-run and passed (2 tests, exit 0). The other 239 were not re-run after that one-line fixture change |
| Backend unit (surefire) | Passed (count hidden) | `./mvnw -q` hides the surefire summary. Failsafe only starts after surefire succeeds. The same tree earlier in the day, before the late-evening failure, was 196 unit tests, 0 failures |
| Frontend vitest | **23 files, 75 tests, 0 failures** | Includes the auth refresh test (real timers, about 1.6s) and the new timeline service-window tests |
| Frontend typecheck | Pass | `tsc -p tsconfig.json --noEmit`. `tsc -b` still fails TS6310 because `tsconfig.node.json` is composite and the root sets `noEmit` |
| Frontend ESLint | **Does not start** | ESLint 9 is installed (`eslint .`) and there is no `eslint.config.js` |
| Playwright Chromium / Firefox / WebKit / Pixel 7 / iPhone 14 | **Not run** | Projects are configured. Browsers were not launched against a local stack in this pass |
| Physical phone | **Not run** | Checklist is `docs/qa/manual-phone-checklist.md` for staging later |
| Real email, real Stripe, staging | **Not run** | |

Local Postgres is 16 on port 5432, forwarded to `localhost:55432`. Redis is on 6379. The test profile uses in-memory sessions (`SESSION_STORE_TYPE=none`) and turns the rate limiter off. Docker was not available; Testcontainers were not started. The tests talk to that local Postgres the same way CI talks to its service container.

## CI on the test-infra PR

PR #89 (`cursor/qa-test-infra-86b1`, merge commit `c27550c`) contains `dev` (#65) plus the two fixes that were not already on `dev`: the short confirmation code in `TenantIsolationTest`, and real timers in `auth-context.test.tsx`. Playwright 1.66.0 ships Ubuntu 26.04 browser builds, so the workflow stays on `ubuntu-latest`. No force push.

Checks on `c27550c` at 22:34 UTC:

| Check | Result |
|-------|--------|
| Frontend unit tests | Success (run 49172765566) |
| Backend tests | Failure (run 49172765535). Failsafe: 241 tests, 2 failures, 0 errors. Both are `AdminReservationLifecycleIntegrationTest` expecting 201 and getting 400. The run started at 22:31 UTC, so `now + 20 minutes` plus the 90-minute default duration crosses midnight. The other 239 passed. Postgres overlap and deadlock lines in the log are the concurrency tests asserting those conflicts |
| Playwright E2E | In progress (run 49172765625) when this was written |
| CodeQL Analyze (python, javascript-typescript, actions, java-kotlin) | Queued |

The 15-minute duration fixture that makes those two tests pass after 22:00 UTC is on this QA branch and is also committed to #89 after `c27550c`. It is the same failure reproduced locally. A new backend run starts when that commit is pushed.

## Bugs

| Issue | Severity | State |
|-------|----------|--------|
| #90 Guest emails are English only | P1 | Open. Not fixed |
| #91 Google Fonts load before consent | P2 | Open. Not fixed |
| #92 VAT, reverse charge, IVA, credit notes, invoice numbers | P1 | Open. Not implemented. Not built in this pass |
| #93 No owner data export | P2 | Open. Not implemented |
| #94 Outbox payloads keep guest PII after the 365-day job | P1 | Open. Not fixed |
| #95 Setup banner stuck at 5/6 | P2 | Fixed on this branch (share counts as done when booking is on) |
| #96 Timeline opens at midnight | P2 | Fixed on this branch (scroll to earliest service start) |
| #82–#88 | as filed | Left to the UX/accessibility PRs. Not duplicated |

## Flows

One page each under `docs/qa/flows/`. Status is the page header.

| Flow | Status |
|------|--------|
| signup-verification | PASS (inbox delivery not exercised) |
| login-roles | PASS |
| restaurant-setup | PASS |
| hours-closures | PASS |
| tables-floor | PASS |
| public-booking | PASS (browser not launched) |
| holds-concurrency | PASS |
| guest-cancel-modify | FAIL (#85 cancel link; modify matches the FAQ and is already #84) |
| guest-emails | FAIL (#90) |
| reports | PASS |
| billing | PASS (no live Stripe) |
| vat | FAIL, not implemented (#92) |
| outbox-retries | FAIL (#94) |
| rate-limit | PASS |
| tenant-isolation | PASS |
| gdpr-anonymisation | FAIL (#94) |
| owner-export | FAIL, not implemented (#93) |
| cookie-consent | FAIL (#91) |
| dst-timezones | PASS |

## Support promises

Source: the 13 December FAQ and onboarding checklist. **[OPEN]** and **[CONFIRM]** stay blocked until someone answers them. FAQ was not published.

| Promise | Test | Result |
|---------|------|--------|
| Product name Agasari, €49.99 per restaurant per month | Billing copy and `BillingService` | PASS on the price constant and copy. Live charge BLOCKED |
| 14-day trial, no card **[CONFIRM]** | `UserAccount` sets `trialEndsAt` to now + 14 days | PASS in code. Founder confirmation still open |
| Email verification before first sign-in | `AuthService` | PASS |
| Languages EN/NL/FR/ES | UI locales exist; emails do not | FAIL #90 for emails. UI locale switch not clicked this pass |
| Hold about 3 minutes | `HoldService` default | PASS |
| Guests cannot modify or reschedule | No guest modify API | PASS as a current limitation. #84 tracks the UX gap |
| Reminder about 2 hours before **[CONFIRM]** | Reminder job exists | BLOCKED on the production switch |
| Roles Owner / Manager / Staff | Auth and permissions | PASS |
| 3 restaurants = €149.97 | Quantity = restaurant count | PASS as arithmetic. Live invoice BLOCKED |
| Cancel anytime **[CONFIRM]** | Portal session exists | BLOCKED on founder wording |
| PAST_DUE full access 7 days, then guest booking blocked **[OPEN]** | `BillingService` grace | BLOCKED until dunning is decided. Code does implement 7 days |
| Refunds **[OPEN]** | No credit note | FAIL #92 |
| VAT **[OPEN]** | No tax on checkout | FAIL #92 |
| Guest PII anonymised after 365 days | `GdprRetentionService` | FAIL #94 (outbox left) |
| Account deletion is Level 3 | Purge service, not the 365-day job | PASS as a separate path. Founder approval not exercised |
| No live push | No websocket booking feed | PASS |
| No import, SMS, WhatsApp, waitlist, deposits, guest accounts, marketplace, phone support | Not in the product | PASS as absences |
| Demo seed admin / manager / staff, slug `demo-restaurant`, Europe/Brussels | `R__dev_seed_demo_data.sql` | PASS as a local seed. Not loaded against staging |

## VAT readings (CFO)

Both readings were checked in code only.

| Case | Result |
|------|--------|
| EU business, valid VAT number, €49.99, no VAT, invoice says reverse charge | NOT IMPLEMENTED #92 |
| Spanish customer, €49.99 excluding VAT, total €60.49 | NOT IMPLEMENTED #92 |
| Spanish customer, €49.99 including VAT | NOT IMPLEMENTED #92 |
| Failed renewal, cancellation, refund each produce an invoice or credit note | NOT IMPLEMENTED #92 |
| Invoice numbers with no gaps | NOT IMPLEMENTED #92 |

## What was not tested

- Chromium, Firefox, WebKit, Pixel 7, and iPhone 14 in Playwright (configured, not executed).
- A real phone. Use `docs/qa/manual-phone-checklist.md` on staging after merge.
- Real email delivery and spam placement.
- Stripe test mode with a key, Stripe Tax, and any live charge.
- Staging.
- A full log grep after a 365-day erasure on a long-running server.
- ESLint, because the flat config file is missing.
- Screenshots of every page. The accessibility audit already covered the UI in #79 and #80.

## Fixes on this branch

- Setup banner share step is complete when online booking is on (#95).
- Timeline scrolls to the earliest service start for the selected day (#96).
- Admin lifecycle fixture uses a 15-minute duration so a late UTC evening still fits the shift.
- Playwright reads `E2E_BASE_URL` (then `PLAYWRIGHT_BASE_URL`) and adds Pixel 7 and iPhone 14 projects outside CI.
