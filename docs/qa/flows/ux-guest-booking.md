# Guest booking

Status: FAIL
Owner: CTO
Last updated: 2026-12-13

Public page `/r/:slug` and the same form at `/embed/:slug`.

Phone booking can be one screen plus a time list, which is the right shape for a one-minute task. It fails WCAG 1.4.3 on the terracotta button (white on `#c8553d` is 4.35:1, **2.1 AA**) and, before the non-colour fix, the party-size combobox had no accessible name (**2.1 AA** 4.1.2, axe `button-name`, critical). Slot errors and the empty result were not in a live region (**2.1 AA** 4.1.3).

The demo restaurant locale overwrote `?lang=`, so English, Dutch, and French requests rendered Spanish and `lang=es`. An explicit choice is now kept. French and Spanish strings still drop accents.

iPhone 14, Pixel 7, and 320px reflow without a horizontal scrollbar. 200% and 400% root font-size stayed inside the viewport.

Guest modify: **BLOCKED**. No route.

Screenshots: [booking desktop](../screenshots/public-booking-desktop.png), [iPhone 14](../screenshots/booking-iphone14.png).
