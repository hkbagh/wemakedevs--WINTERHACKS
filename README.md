<p align="left">
  <img src="./documentation/banner.jpeg" alt="Late Pass — Running late? Know if you'll make it." width="460" />
</p>

# Late Pass — Fog-Mode Smart Travel Assistant

Created for **Winter Hacks** by [wemakedevs.org](https://wemakedevs.org) (`18.12.2026`).

Late Pass helps passengers on connecting train or bus journeys detect missed-connection risks early during winter fog or unexpected delays, inspect multi-vertex route corridors and risk factors, compare backup transport options, and generate a QR-verifiable digital delay report (**Late Pass**).

- **Live AWS Deployment (`dev`):** https://drf4dfwr4fgq3.cloudfront.net
- **System Walkthrough:** [How Late Pass Works](./documentation/how-it-works.md)

## Repository Structure

- [`apps/web/`](./apps/web/README.md) — React 19 + Vite 6 + TypeScript + Tailwind CSS v4 + shadcn/ui (Radix UI) + Leaflet corridor map frontend
- [`backend/`](./backend/README.md) — Java 21 + Spring Boot `4.2.1` REST API (Hexagonal Architecture, multi-factor `RiskEngine`, OSRM + `rail-corridors.json` geometry, RailCore Live API + Open-Meteo Weather/Geocoding, DynamoDB + SNS, HMAC-SHA256 verification)
- [`apps/monitor-lambda/`](./apps/monitor-lambda/README.md) — Python 3.12 AWS Lambda Event Function for scheduled EventBridge monitoring
- [`infra/`](./infra/README.md) — AWS CDK v2 Python stacks (environment-scoped DynamoDB, S3 + CloudFront OAC HTTPS, ECS Fargate ALB, Secrets Manager, Lambda, EventBridge Scheduler, SNS, CloudWatch alarms)
- [`packages/shared/`](./packages/shared/README.md) — Shared demo fixtures (`Sambalpur → Delhi → Jaipur`)
- [`scripts/`](./scripts/README.md) — DynamoDB table bootstrap, E2E smoke test, and CDK IAM Access Analyzer validator (`validate-cdk-iam.py`)
- [`.github/workflows/`](./.github/workflows/) — Keyless AWS OIDC CI/CD (`ci.yml` & `deploy.yml`)
- [`documentation/`](./documentation/README.md) — Diátaxis documentation hub (*How It Works*, tutorials, provider guides, risk/routing reference, API contract, data model, UI/UX plan, ADRs, CI/CD & AWS runbooks)

## Quick Start (Local)

1. **Configure Environment (`.env`):**
   Copy `.env.example` to `.env` (gitignored). Optionally set `RAILWAY_STATUS_LIVE_URL` / `RAILWAY_STATUS_API_KEY` (RailCore Live API) and `VITE_CARTO_API_KEY` in `apps/web/.env.local`.
2. **Start Backend (`backend/`):**
   ```bash
   cd backend && ./mvnw spring-boot:run
   ```
3. **Start Frontend (`apps/web/`):**
   ```bash
   cd apps/web && npm ci && npm run dev -- --port 5173
   ```
4. **Run Local AWS DynamoDB Stack (Docker):**
   ```bash
   docker compose -f docker-compose.aws-local.yml up --build
   ```
5. **Run Verification & Smoke Test:**
   ```bash
   cd backend && ./mvnw -B test
   cd ../apps/web && npm run typecheck && npm run build && npm audit --audit-level=high
   cd ../.. && python3 -m unittest discover -s apps/monitor-lambda/tests -v
   python3 -m unittest discover -s infra/tests -v
   ./scripts/verify-local-e2e.sh
   ```
