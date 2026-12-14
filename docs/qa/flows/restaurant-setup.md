# Restaurant Setup

**Status:** PASS  
**Owner:** CTO  
**Last updated:** 13 December 2026

## Steps

Go-live wizard steps are restaurant, tables, shifts, rules, booking, share, optional staff. The dashboard banner counted share as incomplete until this browser opened the share step, so a live restaurant showed 5/6. Share is now complete once online booking is on.

## Evidence

Code change in useOnboardingStatus.ts. Playwright: "Go live with Mesaro" passed on all five projects for the seeded owner. The "Step N of M" assertion failed because that line is in the page twice (strict mode), so the step itself is rendered.

## Linked issues

https://github.com/jbmaene1998/mesaro/issues/95
