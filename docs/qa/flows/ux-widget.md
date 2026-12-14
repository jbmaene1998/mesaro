# Booking widget

Status: FAIL
Owner: CTO
Last updated: 2026-12-13

`/embed/:slug`.

Same guest form as the public page, in a narrower frame. Axe before: `button-name` critical on the party-size trigger and `color-contrast` serious on the button (**2.1 AA**). Language `lang` followed the forced restaurant locale. Both are covered by the guest-booking fixes.

The frame reflows at 320px. Touch targets on the primary button are above 24px; the 44px recommendation is met on the default button height at phone width and is 36px from the `md` breakpoint up, which still passes **2.2-only** 2.5.8.

Screenshot: [widget](../screenshots/widget-desktop.png).
