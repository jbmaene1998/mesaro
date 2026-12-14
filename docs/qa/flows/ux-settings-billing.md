# Settings and billing

Status: FAIL
Owner: CTO
Last updated: 2026-12-13

`/settings`, `/settings/billing`, `/billing/success`, `/billing/cancel`.

Settings name, timezone, and language had visible labels that were not programmatic (**2.1 AA** 1.3.1 and 4.1.2: axe `label` critical and `select-name` critical). Booking-rule selects on the other tab had the same gap and are now associated. The active nav failed contrast.

Billing settings was contrast-only in axe. Success and cancel pages render without a Stripe round-trip. Their decorative SVGs had no text alternative; they are now `aria-hidden`.

Axe before: settings 3 groups (4 nodes), billing 1 contrast node. After both fix sets, 0 serious/critical.

Screenshot: [settings](../screenshots/settings-desktop.png).
