# Login Roles

**Status:** PASS  
**Owner:** CTO  
**Last updated:** 13 December 2026

## Steps

Owner, manager, and staff are separate roles. Billing writes are owner-scoped in the billing controllers. Expired sessions refresh from the refresh token; the auth-context test covers the 120-second leeway with real timers.

## Evidence

AuthFlowIntegrationTest; frontend auth-context.test.tsx (3 passed). Playwright signed in as owner, manager, and staff on all five projects. Account profile fields fail `getByLabel` on every project (#98).

## Linked issues

None
