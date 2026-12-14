# Agasari

Reservation software for independent restaurants and small groups: guest booking and an embeddable widget, floor operations, tables and hours, staff, planning, vacations, and reports.

The marketing site shows a flat monthly price per restaurant. Stripe charges the Price ID configured for that environment.

| Layer | Stack |
|-------|--------|
| **Backend** | Spring Boot 3.5 · Java 21 · PostgreSQL 15 · Flyway · Redis · Stripe |
| **Frontend** | React 18 · TypeScript · Vite · TanStack Query · Tailwind · Vitest · Playwright |
| **Docs** | [docs/README.md](docs/README.md) |
| **Repo** | [github.com/jbmaene1998/mesaro](https://github.com/jbmaene1998/mesaro) (public) |

## Repository layout

```
backend/     Spring Boot API
frontend/    React SPA and marketing site
docs/        Product and engineering documentation
scripts/     Utility scripts
.github/     Workflows, PR templates, CODEOWNERS
run-*.ps1    Windows helpers for local infra, dev, and tests
```

Active GitHub Actions live in `.github/workflows/`: backend tests, frontend unit tests, Playwright, staging deploy, production deploy, and a check that pushes to `dev` and `main` arrive through a pull request. `.github/ci-parked/` no longer holds those workflows.

## Run locally

You need JDK 21, Node.js 20, and Docker.

On Windows, from the repo root:

```powershell
.\run-infra.ps1      # Postgres, Redis, Elasticsearch, Kibana
.\run-dev.ps1        # API http://localhost:8080 and frontend http://localhost:3000
```

`run-dev.ps1` starts that infra, then the API and the Vite dev server. The API defaults to the `dev` Spring profile. That profile runs the Flyway demo seed. Do not run the `dev` profile on a public host.

The same processes without the PowerShell helpers:

```bash
cd backend
docker compose -f docker-compose.infra.yml up -d postgres-dev redis-dev
SPRING_PROFILES_ACTIVE=dev \
  SESSION_STORE_TYPE=none \
  APP_LOG_ELASTIC_ENABLED=false \
  ELASTICSEARCH_HEALTH_ENABLED=false \
  ./mvnw spring-boot:run
```

```bash
cd frontend
npm ci
npm run dev
```

The API listens on port 8080. The Vite dev server listens on port 3000 and calls `http://localhost:8080/api` unless `VITE_API_URL` is set. Database defaults for the compose file are in `backend/.env.dev.example` and `backend/docker-compose.infra.yml`. Copy `frontend/.env.example` when you need a non-default API URL. A production build refuses a missing or localhost `VITE_API_URL`.

A production-shaped run on your machine is [docs/local-prod-deploy.md](docs/local-prod-deploy.md) (`.\run-prod-local.ps1`). It uses the `prod` profile, which skips the demo seed.

## Documentation

Start at [docs/README.md](docs/README.md). Product decisions defer to [docs/product-doctrine.md](docs/product-doctrine.md).

Notes dated 2026-10-12 in the audits and the production-ready plan are a snapshot from that review.

## Contributing

Read [CONTRIBUTING.md](CONTRIBUTING.md).

- Branch from `dev`
- Open a pull request into `dev` (promote with a pull request from `dev` into `main`)
- Squash-merge only
- Conventional Commits

## Security

Report vulnerabilities privately — see [SECURITY.md](SECURITY.md). Do not open public issues for security bugs. Example env files contain placeholders. Live keys belong in GitHub Environments, not in git.

## License

Proprietary — all rights reserved unless a `LICENSE` file is added later.
