# Mesaro — docs

**Repo:** [jbmaene1998/mesaro](https://github.com/jbmaene1998/mesaro) (public) · `backend/` + `frontend/` + `docs/`

This index describes the repository on `dev`. Audits, flow snapshots, and [production-ready-plan.md](production-ready-plan.md) dated **2026-10-12** are that day's review. Playwright runs from `.github/workflows/e2e.yml`. The GitHub repository is public.

## Stack

| Layer | In the repo |
|-------|-------------|
| **API** | `backend/` — Spring Boot 3.5, Java 21, PostgreSQL 15, Flyway, Redis, Stripe Java SDK, Spring Security + JWT, Actuator |
| **Web** | `frontend/` — React 18, TypeScript, Vite, TanStack Query, Tailwind, Vitest, Playwright |
| **Ops** | Docker Compose and Caddy under `backend/`; GitHub Actions under `.github/workflows/` |

How to run locally: [../README.md](../README.md).

## What the code contains

Guest booking and embed, floor actions, tables and shifts, staff, planning, vacations, reports, and owner Stripe billing. Product decisions: [product-doctrine.md](product-doctrine.md). The marketing page shows a flat monthly price per restaurant. The amount charged is the Stripe Price ID configured for that environment.

The `dev` Spring profile is the default and loads a local demo seed. Do not run that profile on a public host. The `prod` profile skips the seed.

## CI

These workflows are active. They are not under `.github/ci-parked/`:

| Workflow | When |
|----------|------|
| [`.github/workflows/backend-ci.yml`](../.github/workflows/backend-ci.yml) | Push and pull request to `dev` and `main` |
| [`.github/workflows/frontend-ci.yml`](../.github/workflows/frontend-ci.yml) | Push and pull request to `dev` and `main` |
| [`.github/workflows/e2e.yml`](../.github/workflows/e2e.yml) | Push and pull request to `dev` and `main` (Playwright) |
| [`.github/workflows/deploy-staging.yml`](../.github/workflows/deploy-staging.yml) | Push to `dev` |
| [`.github/workflows/deploy-prod.yml`](../.github/workflows/deploy-prod.yml) | Push to `main` |
| [`.github/workflows/require-pull-request.yml`](../.github/workflows/require-pull-request.yml) | Push to `dev` and `main` |

`.github/ci-parked/` is empty. See [`.github/ci-parked/README.md`](../.github/ci-parked/README.md).

Whether a host, mailbox, or Stripe account is live sits outside this code layout.

## Doc index

| Document | What it is |
|----------|------------|
| [product-doctrine.md](product-doctrine.md) | Product vision |
| [technical-document.md](technical-document.md) | Stack, APIs, data, and ops inventory. Percentages in it are the 2026-10-12 snapshot |
| [flows.md](flows.md) · [backend/flows.md](backend/flows.md) · [frontend/flows.md](frontend/flows.md) | Journey maps from that review |
| [backend/audit.md](backend/audit.md) · [frontend/audit.md](frontend/audit.md) | 2026-10-12 reviews |
| [production-ready-plan.md](production-ready-plan.md) | Remediation plan from that review. The 2026-10-09 live section is historical |
| [engineering/branching-and-releases.md](engineering/branching-and-releases.md) | Branches, pull requests, releases |
| [local-prod-deploy.md](local-prod-deploy.md) · [deploy-hostinger-vps.md](deploy-hostinger-vps.md) · [deploy-staging-omen.md](deploy-staging-omen.md) · [monitoring.md](monitoring.md) | Runbooks |
| [../CONTRIBUTING.md](../CONTRIBUTING.md) | How to open a pull request |

## Repo note

Git root is this monorepo. Older `Mesaro-API/docs/*` audits are superseded.
