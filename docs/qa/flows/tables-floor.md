# Tables Floor

**Status:** PASS  
**Owner:** CTO  
**Last updated:** 13 December 2026

## Steps

Tables, combinations, and the floor timeline. The grid is 24 hours and previously opened at 00:00 because shifts were hard-coded empty. The page now loads active shifts for the selected weekday and scrolls to the earliest start.

## Evidence

serviceWindow.test.ts (3 passed). Playwright: the Timeline heading passed on all five projects. The date input has no accessible name, so `getByLabel(/date/)` failed on all five. That labelling gap is #88 and is addressed in open PR #79, which is not in this branch.

## Linked issues

https://github.com/jbmaene1998/mesaro/issues/96
