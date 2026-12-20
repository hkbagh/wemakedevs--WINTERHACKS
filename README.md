# Late Pass — Fog-Mode Smart Travel Assistant

Created for **Winter Hacks** by [wemakedevs.org](https://wemakedevs.org) (`18.12.2026`).

Late Pass helps passengers on connecting train or bus journeys detect missed-connection risks early during winter fog or unexpected delays, compare next transport options, and generate a QR-verifiable digital delay report.

## Repository Structure

- [`apps/web/`](./apps/web/README.md) — React 19 + Vite 6 + TypeScript + Tailwind CSS v4 + shadcn/ui (Radix UI) frontend
- [`backend/`](./backend/README.md) — Java 21 + Spring Boot `4.2.1` REST API (Hexagonal Architecture, RailCore Live API + Open-Meteo + DynamoDB + SNS)
- [`apps/monitor-lambda/`](./apps/monitor-lambda/README.md) — Python 3.12 AWS Lambda Event Function for scheduled EventBridge monitoring
- [`infra/`](./infra/README.md) — AWS CDK v2 Python stacks (environment-scoped DynamoDB, S3 + CloudFront HTTPS, ECS Fargate ALB, Secrets Manager, Lambda, EventBridge Scheduler, SNS, CloudWatch alarms)
- [`packages/shared/`](./packages/shared/README.md) — Shared demo fixtures (`Sambalpur → Delhi → Jaipur`)
- [`scripts/`](./scripts/README.md) — DynamoDB bootstrap and E2E smoke test scripts
- [`documentation/`](./documentation/README.md) — Architecture, UI/UX plan, API contract, data model, specs, ADRs, CI/CD plan, and AWS deployment plan

## Quick Start (Local)

1. **Configure Environment (`.env`):**
   Copy `.env.example` to `.env` (gitignored) and optionally set `RAILWAY_STATUS_LIVE_URL` and `RAILWAY_STATUS_API_KEY` (e.g., RailCore Live API).
2. **Start Backend (`backend/`):**
   ```bash
   cd backend && ./mvnw spring-boot:run
   ```
3. **Start Frontend (`apps/web/`):**
   ```bash
   cd apps/web && npm ci && npm run dev
   ```
4. **Run Local AWS DynamoDB Stack (Docker):**
   ```bash
   docker compose -f docker-compose.aws-local.yml up --build
   ```
5. **Run Verification & Smoke Test:**
   ```bash
   cd backend && ./mvnw -B test
   cd ../apps/web && npm run typecheck && npm run build && npm audit --audit-level=high
   cd ../.. && ./scripts/verify-local-e2e.sh
   ```
