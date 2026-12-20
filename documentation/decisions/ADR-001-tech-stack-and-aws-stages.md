# ADR-001: Layered Spring Boot + React Stack with Staged AWS Adoption

## Status
Accepted

## Date
2026-12-20

## Context
Late Pass requires:
- An interactive web UI with live multi-factor risk indicators, multi-vertex corridor maps, fog simulation presets, downloadable PDFs, QR rendering, and a public mobile-friendly verification page.
- A reliable REST API implementing deterministic multi-factor risk rules, input validation, data-source fallback, and HMAC integrity-checked pass persistence.
- Background scheduled monitoring, IAM least privilege, and cloud infrastructure deployed cleanly via AWS CDK and GitHub Actions OIDC.

## Decision
1. Use **React 19 + Vite 6 + TypeScript + Tailwind CSS v4 + shadcn/ui (Radix UI) + Leaflet** in `apps/web` for accessible UI, browser-side QR (`qrcode`) and PDF (`jsPDF`) generation, and **Amazon S3 + CloudFront OAC** static HTTPS hosting.
2. Use **Java 21 + Spring Boot `4.2.1`** in `backend/` with Hexagonal Architecture (`domain`, `port`, `service`, `adapter`, `controller`) running on **ECS Fargate + ALB** behind CloudFront (`/api/*`, `/health`).
3. Adopt **AWS services with local/cloud parity**:
   - **Local Development Mode:** `app.storage.mode=memory` with RailCore Live API / sample fallback, Open-Meteo weather + geocoding, and OSRM / curated corridor fallback.
   - **AWS Cloud Mode:** Environment-scoped Amazon DynamoDB (`LatePassJourneys-<env>`, `LatePassJourneyUpdates-<env>`, `LatePassPasses-<env>`, `LatePassNotificationState-<env>`), Secrets Manager (`PassSigningSecret`, `MonitorTriggerSecret`), EventBridge Scheduler + AWS Lambda (`apps/monitor-lambda`) for periodic monitoring, and Amazon SNS for state-transition alerts.

## Alternatives Considered

### All-Serverless Lambda API (API Gateway + Lambda for every endpoint)
- **Pros:** Single compute model in AWS.
- **Cons:** Higher cold-start friction for Java HTTP APIs and less cohesive local development ergonomics than a Spring Boot service.
- **Decision:** Keep Spring Boot on ECS Fargate for user-facing REST APIs and use Python AWS Lambda (`apps/monitor-lambda`) for scheduled EventBridge monitoring.

### Node.js / Express or FastAPI Backend
- **Pros:** Lightweight dynamic scripting.
- **Cons:** Java 21 + Spring Boot provides strict Bean Validation, Spring Boot profiles (`local`/`aws`), and rich unit/MockMvc test coverage.
- **Decision:** Standardize on Java 21 + Spring Boot `4.2.1`.

## Consequences
- **Positive:** Full demo flow (`journey → multi-factor risk → corridor map → fog simulation → alternatives → QR verification → WhatsApp`) runs identically in local `memory` mode and live AWS `dynamodb` mode.
- **Positive:** `apps/monitor-lambda` stays lightweight (`backend_trigger` HTTPS mode with paginated `direct_dynamodb` fallback) without duplicating core REST logic.
- **Trade-off:** Requires keeping DTO contracts aligned between `apps/web` (`src/types/api.ts`) and `backend/` (`LatePassDtos.java`) via [api-contract.md](../api-contract.md).
