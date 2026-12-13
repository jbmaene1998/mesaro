# Signup Verification

**Status:** PASS  
**Owner:** CTO  
**Last updated:** 13 December 2026

## Steps

Register requires email verification before login (`AuthService.register` marks the account unverified; login throws `EmailNotVerifiedException`). Trial length is 14 days when `trialEndsAt` is null. Real inbox delivery was not run.

## Evidence

AuthFlowIntegrationTest (on the 13 Dec failsafe run). Email delivery BLOCKED.

## Linked issues

None. Inbox delivery was not exercised. Guest-email language is #90 and is a separate flow.
