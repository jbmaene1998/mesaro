# Cookie Consent

**Status:** FAIL  
**Owner:** CTO  
**Last updated:** 13 December 2026

## Steps

Analytics capture waits for consent and for `VITE_ANALYTICS_API_ENABLED`. Marketing CSS requests Google Fonts before any choice.

## Evidence

marketing.css `@import` of fonts.googleapis.com. Browser network log not captured this pass.

## Linked issues

https://github.com/jbmaene1998/mesaro/issues/91
