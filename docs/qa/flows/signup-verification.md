# Signup Verification

**Status:** PASS  
**Owner:** CTO  
**Last updated:** 14 December 2026

## Steps

Register requires email verification before login (`AuthService.register` marks the account unverified; login throws `EmailNotVerifiedException`). Trial length is 14 days when `trialEndsAt` is null. Real inbox delivery was not run.

## Evidence

AuthFlowIntegrationTest (on the 13 Dec failsafe run). Email delivery BLOCKED.

## Spanish (es)

| Check | Result |
|-------|--------|
| Signup form strings | Present for every `register.*` key. Accents FAIL #116 (`Contrasena`, `Telefono`, `Minimo`, `sesion`, `verificacion`) |
| Verification email | FAIL #117. Subject `Verify your account`, English body, both Resend and SMTP. Welcome and password-reset mail on the same services are English too |

The verification gate itself still passes. Inbox delivery was not exercised. Guest reservation mail is #90.

## Linked issues

https://github.com/jbmaene1998/mesaro/issues/116
https://github.com/jbmaene1998/mesaro/issues/117
