# Login Roles

**Status:** PASS  
**Owner:** CTO  
**Last updated:** 14 December 2026

## Steps

Owner, manager, and staff are separate roles. Billing writes are owner-scoped in the billing controllers. Expired sessions refresh from the refresh token; the auth-context test covers the 120-second leeway with real timers.

## Evidence

AuthFlowIntegrationTest; frontend auth-context.test.tsx (3 passed). Playwright signed in as owner, manager, and staff on all five projects. Account profile fields fail `getByLabel` on every project (#98).

## Spanish (es)

The owner dashboard catalog (`nav.*`, `dashboard.*`) has an `es` string for every English key. Accents are stripped and one action stays in English: `Planificacion`, `Configuracion`, `Cerrar sesion`, `Metricas diarias`, `Proximas reservas`, `Acciones rapidas`, `Nuevo walk-in`. FAIL #116. FAQ, No-show, and Zoom match English on purpose.

## Linked issues

https://github.com/jbmaene1998/mesaro/issues/116
