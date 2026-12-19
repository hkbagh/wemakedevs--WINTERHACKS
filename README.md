# Late Pass — Fog-Mode Smart Travel Assistant

Created for **Winter Hacks** by [wemakedevs.org](https://wemakedevs.org) (`18.12.2026`).

Late Pass helps passengers on connecting train or bus journeys detect missed-connection risks early during winter fog or unexpected delays, compare next transport options, and generate a QR-verifiable digital delay report.

## Repository Structure

- [`apps/web/`](./apps/web/README.md) — React 19 + Vite + TypeScript + Tailwind CSS v4 frontend
- [`backend/`](./backend/README.md) — Java 21 + Spring Boot `4.2.1` REST API (Hexagonal Architecture, DynamoDB + SNS + Open-Meteo)
- [`apps/monitor-lambda/`](./apps/monitor-lambda/README.md) — Python 3.12 AWS Lambda Event Function for scheduled EventBridge monitoring
- [`infra/`](./infra/README.md) — AWS CDK v2 Python stacks (DynamoDB, S3 + CloudFront HTTPS, ECS Fargate ALB, Secrets Manager, Lambda, EventBridge Scheduler, SNS)
- [`packages/shared/`](./packages/shared/README.md) — Shared demo fixtures (`Sambalpur → Delhi → Jaipur`)
- [`scripts/`](./scripts/) — DynamoDB bootstrap and E2E smoke test scripts
- [`documentation/`](./documentation/README.md) — Architecture, API contract, data model, specs, ADRs, and [CI/CD pipeline plan](./documentation/cicd-pipeline-plan.md)

## Quick Start (Local)

1. **Start Backend (`backend/`):**
   ```bash
   cd backend && ./mvnw spring-boot:run
   ```
2. **Start Frontend (`apps/web/`):**
   ```bash
   cd apps/web && npm install && npm run dev
   ```
3. **Run Local AWS DynamoDB Stack (Docker):**
   ```bash
   docker compose -f docker-compose.aws-local.yml up --build
   ```
4. **Run Smoke Test:**
   ```bash
   ./scripts/verify-local-e2e.sh
   ```
