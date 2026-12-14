# Owner dashboard

Status: FAIL
Owner: CTO
Last updated: 2026-12-13

`/dashboard`.

Staff can see the day, add a walk-in, and open a booking. The active nav item was white on terracotta (**2.1 AA** 1.4.3), as were “New walk-in” and small badges. iPhone width stacks the page. iPad width fits the shell. The in-memory session can bounce back to login if a long audit navigates after the token lapses; that is an auth lifetime, not a layout bug. One mobile frame in the raw capture showed login for that reason and is not used as a dashboard screenshot.

Axe before: 1 serious contrast group, 5 nodes. After both fix sets, 0 serious/critical.

Empty and error states exist on the stats panels. Loading uses a status live region.

Screenshot: [dashboard](../screenshots/dashboard-desktop.png).
