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
- [x] Upgrade to shadcn/ui (Radix UI + Tailwind v4), simplify UX (`documentation/ui-ux-plan.md`), split routes via `React.lazy`, add custom hooks (`AbortController`) & `jspdf ^4.2.1` (`0` npm audit vulns)
- [x] Wire RailCore Live API (`SampleTrainStatusProvider` + `.env` `spring.config.import`) and verify live local run (`localhost:8080` + `localhost:5173`)
- [x] Add CloudFront + S3 OAC HTTPS distribution, environment-scoped DynamoDB tables (`*-dev`/`*-prod`), `DeploymentCircuitBreaker`, autoscaling & local `docker-compose.aws-local.yml`
- [x] Document CI/CD pipeline (`documentation/cicd-pipeline-plan.md`) and AWS deployment runbook (`documentation/aws-deployment-plan.md`)
- [x] Configure `.github/workflows/` CI/CD files (`ci.yml`, `deploy.yml`)
- [x] Run `cdk synth --strict` (`dev` & `prod`) and validate all synthesized IAM policies via `aws accessanalyzer validate-policy` (`0` errors/security warnings)
- [x] Bootstrap AWS account (`cdk bootstrap aws://549786922431/ap-south-1`), configure `LatePassGitHubDeployRole` (OIDC), wire GitHub Actions CI/CD, and deploy `dev` stacks (`https://drf4dfwr4fgq3.cloudfront.net`)
- [ ] Optional: Add GitHub `prod` Environment required reviewers and promote `LatePassDataStack-prod` + `LatePassComputeStack-prod` via `workflow_dispatch` (`target_env: prod`)

## 5. Intelligent Routing, Multi-Factor Risk Engine & Diátaxis Documentation (`backend/`, `apps/web/`, `documentation/`)
- [x] Implement intelligent station/city lookup (`JsonStationDirectory`, `OpenMeteoGeocodingProvider`, `LocationSearchService`, `LocationCombobox`)
- [x] Implement multi-vertex route rendering (`OsrmRouteGeometryProvider`, `rail-corridors.json`, `RouteMapCard` with Carto Voyager tiles, corridor casings, waypoints & legend)
- [x] Upgrade `RiskEngine`, `RiskAssessmentService`, and `RiskSummaryCard` with transfer friction, weather/fog hazards, feed-drift buffers, `confidencePercent`, `riskScore`, and `factors[]`
- [x] Author full Diátaxis documentation suite including `documentation/how-it-works.md`, tutorials, provider how-to guides, and formula references
