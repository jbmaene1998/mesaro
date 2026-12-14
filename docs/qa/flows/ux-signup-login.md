# Signup and login

Status: FAIL
Owner: CTO
Last updated: 2026-12-13

`/register` and `/login`.

Labels, `aria-invalid`, and `aria-describedby` were already present. Login errors use `role="alert"`. Unverified-email and resend are understandable.

Axe before: one serious `color-contrast` node on each page, the primary button (white on terracotta, 4.40:1 on the token, **2.1 AA** 1.4.3). Focus was a 1px ring (**2.1 AA** 2.4.7). “Forgot password?” was 20px tall (**2.2-only** 2.5.8). Both are adjusted in the non-colour PR; the button colour is the colour-usage PR.

`?lang=en|nl|fr|es` set `document.documentElement.lang` correctly on login.

No keyboard trap. Skip link was missing (**2.1 AA** 2.4.1) and is added.

Screenshots: [login](../screenshots/login-desktop.png), [focus](../screenshots/login-focus-email.png), [signup](../screenshots/signup-desktop.png).
