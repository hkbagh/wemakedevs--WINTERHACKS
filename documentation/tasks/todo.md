# Task Checklist — Late Pass

Tracking discrete tasks mapped to [capability-map.md](../spec/capability-map.md) and [plan.md](./plan.md).

## 0. Alignment & Scaffolding
- [x] Confirm AWS stack (`backend/` Spring Boot 4.2.1 + Java 21, Python 3.12 Lambda, AWS CDK v2 Python)
- [x] Create `.env.example` and shared JSON fixtures in `packages/shared/fixtures/`
- [x] Configure `backend/` AWS SDK v2 (`dynamodb`, `sns`, `url-connection-client`) and Springdoc OpenAPI

## 1. Backend Core & Risk Engine (`backend/`)
- [x] Implement `journey-core`: `POST /api/journeys`, `GET /api/journeys/{id}`, `GET /api/journeys/{id}/history`
- [x] Implement `data-providers`: Open-Meteo `GET /api/weather` + railway sample/provider `GET /api/trains/{number}/status` + alternative JSON loader
- [x] Implement `risk-engine`: buffer calculation, `SAFE`/`WARNING`/`HIGH_RISK`/`MISSED`/`UNKNOWN` rules, staleness guard, `RiskEngineTest`
- [x] Implement `POST /api/simulation/fog` feeding simulated inputs through `RiskAssessmentService`

## 2. Late Pass, Hardening & Monitoring (`backend/`)
- [x] Implement `POST /api/passes` with random unguessable `passId` and constant-time HMAC-SHA256 verification
- [x] Implement `GET /api/passes/verify/{passId}` with bounded rate limiting, no-PII output, and integrity/simulation status flags
- [x] Implement `NotificationService` transition deduplication + `MonitoringService` + `POST /api/internal/monitor/run`
- [x] Add CORS allowlist, security headers filter, and unified `GlobalExceptionHandler`
- [x] Implement `/health` and `/api/health` with `DynamoDbHealthIndicator`

## 3. AWS Persistence, Lambda & CDK Infrastructure (`backend/`, `apps/monitor-lambda/`, `infra/`)
- [x] Implement DynamoDB adapters (`Journeys`, `JourneyUpdates`, `LatePasses`, `NotificationState`) + `SnsAlertNotifier` + unit tests
- [x] Implement `apps/monitor-lambda/handler.py` (`backend_trigger` + `direct_dynamodb`) + `unittest` suite
- [x] Create `backend/Dockerfile` (multi-stage non-root + `/health` check)
- [x] Define `LatePassDataStack` & `LatePassComputeStack` in `infra/` (CDK v2 Python) + scripts in `scripts/`

## 4. Frontend, UI/UX & Cloud Hosting (`apps/web/`, `infra/`)
- [x] Build React + Vite frontend under `apps/web/` (Planner, Risk Dashboard, Fog Toggle, Alternatives, PDF/QR Modal, WhatsApp Share, `/verify/:passId`)
- [x] Upgrade UI/UX (live transfer margin preview, `ConnectionTimeline`, fog severity presets, optional alert chime, recent journeys history, mobile cards, accessibility focus/keyboard polish)
- [x] Add CloudFront + S3 OAC HTTPS distribution & local `docker-compose.aws-local.yml`
- [x] Document CI/CD pipeline architecture and GitHub Actions + AWS OIDC setup steps (`documentation/cicd-pipeline-plan.md`)
- [ ] Configure `.github/workflows/` CI/CD files and AWS OIDC role per `documentation/cicd-pipeline-plan.md`
- [ ] Run `cdk synth --strict`, validate synthesized IAM policies with Access Analyzer, and deploy stacks to AWS
- [ ] Run live end-to-end demo rehearsal against deployed HTTPS endpoint and phone QR scan
