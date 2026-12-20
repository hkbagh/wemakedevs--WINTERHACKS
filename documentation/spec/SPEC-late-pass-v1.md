# Spec: Late Pass — V1

**Status:** Implemented, Audited & Live-Deployed (`dev` live at https://drf4dfwr4fgq3.cloudfront.net via GitHub Actions OIDC + AWS CDK)  
**Source:** [Late_Pass_Project_Plan_Proposal.md](../Late_Pass_Project_Plan_Proposal.md)

## Objective

Help passengers travelling on 2-leg connecting train/bus journeys identify missed-connection risks early during fog or delays, review practical alternatives, generate a QR-verifiable **Late Pass** disruption report, and share updates via WhatsApp.

### Core Must-Have Capabilities (F01–F10)
- **F01:** Two-leg journey planner (`Origin → Transfer → Destination`, schedules, transfer buffer, and ranked `LocationCombobox` station/city autocomplete).
- **F02–F03:** Train status (RailCore Live API with demo fallback), Open-Meteo weather/visibility (`visibility`, `temperature_2m`, `relative_humidity_2m`, `weather_code`), and corridor route geometry (`OsrmRouteGeometryProvider` + `rail-corridors.json` + Leaflet `RouteMapCard`).
- **F04–F05:** Deterministic multi-factor connection `RiskEngine` and verdict-first dashboard showing transfer friction, weather/fog penalties, feed-drift buffers, `confidencePercent`, `riskScore`, and structured `factors[]`.
- **F06:** Controlled **Fog Simulation** toggle feeding simulated inputs through the same backend risk engine.
- **F07:** Alternative train/bus schedule suggestions from prepared JSON datasets (without false seat-availability claims).
- **F08–F09:** Digital Late Pass generation (unguessable ID, canonical integrity hash, downloadable PDF) + public QR verification webpage.
- **F10:** WhatsApp Click-to-Chat pre-filled update with verification link.

## Tech Stack

- **Frontend (`apps/web`):** React 19, Vite 6, TypeScript, Tailwind CSS v4, shadcn/ui (Radix UI primitives), Leaflet, React Router, Lucide React, `qrcode`, `jspdf` (`^4.2.1`).
- **Backend (`backend`):** Java 21, Spring Boot `4.2.1` (WebMVC, Validation, Springdoc OpenAPI `3.3.0` disabled in `aws`), AWS SDK v2 (`dynamodb`, `sns`, `url-connection-client`), Maven, JUnit 5.
- **Cloud & Background Jobs (`apps/monitor-lambda`, `infra`):** Environment-scoped Amazon DynamoDB (4 tables), CloudFront + S3 OAC, ECS Fargate ALB (circuit breaker + autoscaling), Secrets Manager, AWS Lambda (Python 3.12), Amazon EventBridge Scheduler, Amazon SNS, IAM, CloudWatch.
- **External APIs:** Open-Meteo forecast & India geocoding APIs, OSRM corridor routing (`rail-corridors.json` junction anchors + Bezier fallback), RailCore Live API (`https://ir.railcore.tech/v1/trains/{number}/live?date={date}`) with clearly labelled demo JSON dataset fallback.

## Commands

- **Frontend (`apps/web/`):** `npm run dev` | `npm run typecheck` | `npm run build` | `npm audit --audit-level=high`
- **Backend (`backend/`):** `./mvnw -B test` | `./mvnw -B package -DskipTests` | `./mvnw spring-boot:run`
- **Lambda & CDK Tests:** `python3 -m unittest discover -s apps/monitor-lambda/tests` | `python3 -m unittest discover -s infra/tests` | `cdk synth --strict -c env=dev|prod`
- **Local AWS DynamoDB Stack:** `docker compose -f docker-compose.aws-local.yml up --build`
- **End-to-End Smoke Test:** `BASE_URL=http://localhost:8080 ./scripts/verify-local-e2e.sh`

## Project Structure

- `documentation/` — Proposal, architecture, API contract, data model, specs, ADRs, CI/CD plan, testing & demo guide, tasks
- `apps/web/` — React + Vite + TypeScript frontend
- `backend/` — Spring Boot REST API (`domain`, `port`, `service`, `adapter`, `controller`, `config`, `dto`, `exception`)
- `apps/monitor-lambda/` — Python 3.12 scheduled monitoring Lambda
- `packages/shared/` — Shared JSON demo fixtures
- `infra/` — AWS CDK v2 Python stacks (`LatePassDataStack`, `LatePassComputeStack`)
- `scripts/` — DynamoDB table setup and E2E smoke test scripts

## Testing Strategy

1. **Risk Engine Unit Tests (JUnit 5):** Cover `Safe`, `Warning`, `High Risk`, `Missed`, `Unknown` (missing/stale data), and fog simulation recalculation.
2. **QR Verification Tests:** Verify valid pass, unknown ID (`Invalid`), tampered fields (`Integrity check failed`), simulation badge, and absence of PII in public payload.
3. **Notification Tests:** Verify alert on `Safe → High Risk`, suppression of duplicate alerts for unchanged state, recovery handling, and non-corrupting SNS failure handling.
4. **End-to-End Mobile QR Demo Check:** Confirm deployed public HTTPS verification URL opens cleanly when scanned from a separate mobile phone.

## Boundaries

- **Always:**
  - Validate all API inputs on the backend.
  - Display `source`, `sourceUpdatedAt`, `generatedAt`, and `simulation` status prominently.
  - Route fog simulation through the backend risk engine.
  - Clearly label reports as **Late Pass-generated** (never as official Indian Railways/IRCTC/college/employer certificates).
- **Ask First:**
  - Changing the core backend stack (e.g., Java/Spring Boot vs Node/FastAPI) or primary DB (DynamoDB vs PostgreSQL).
  - Adding paid/rate-limited third-party railway APIs or committing infrastructure stacks.
- **Never:**
  - Commit API keys, AWS credentials, or signing secrets to git or frontend bundles.
  - Expose passenger phone numbers/emails on `/verify/{passId}`.
  - Claim confirmed seat availability or automatic WhatsApp message delivery when using sample schedules / Click-to-Chat.

## Success Criteria

- Two-leg journey (`Sambalpur → Delhi → Jaipur` demo) runs end-to-end from journey creation through `Safe` → Fog Simulation ON → `High Risk` + alternatives → Late Pass PDF/QR → real phone QR scan verification → WhatsApp pre-filled link.
- Public verification endpoint distinguishes valid, invalid, tampered, simulated, and third-party sourced records.

## Out of Scope (Deferred to V2+)

- Official IRCTC / NTES railway certifications or live confirmed seat booking (requires formal authorization/partner APIs).
- ML-based delay prediction models.
- Complex multi-city / >2-leg route optimization.
- Full user account/authentication system (guest flow is sufficient for hackathon MVP).

## Resolved Decisions

1. Backend uses Java 21 + Spring Boot `4.2.1` in `backend/`; frontend uses React 19 + Vite 6 + TypeScript + Tailwind CSS v4 + shadcn/ui in `apps/web/`.
2. Persistence supports `memory` mode locally and `dynamodb` mode with environment-scoped tables (`LatePassJourneys-<env>`, `LatePassJourneyUpdates-<env>`, `LatePassPasses-<env>`, `LatePassNotificationState-<env>`) for AWS.
3. Public HTTPS hosting is defined in `infra/` via CloudFront + S3 OAC (frontend) + ECS Fargate ALB (`/api/*`, `/health`), with `MonitorLambda` running `backend_trigger` mode over HTTPS via `MONITOR_TRIGGER_SECRET_ARN`.
