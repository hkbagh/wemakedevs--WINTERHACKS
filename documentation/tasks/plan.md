# Late Pass Full AWS Backend & Infrastructure Implementation Plan

> **For agentic workers:** Follow TDD (failing test first, minimal implementation, full verification) and Hexagonal Architecture (`domain` → `port` → `service` → `adapter` / `controller`). Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Implement the complete AWS-ready Late Pass backend API (`backend/`), scheduled EventBridge/Lambda monitor (`apps/monitor-lambda/`), shared contract fixtures (`packages/shared/`), and AWS CDK infrastructure (`infra/`) aligned with the V1 spec.

**Architecture:** `backend/` runs Java 21 + Spring Boot 4.2.1 using Hexagonal Architecture: pure domain models and `RiskEngine` sit at the center with zero framework coupling, driven by application services and `port` interfaces. Persistence and alerts swap cleanly via configuration (`app.storage.mode=memory|dynamodb`, `app.aws.sns.enabled=false|true`) across all four DynamoDB tables (`Journeys`, `JourneyUpdates`, `LatePasses`, `NotificationState`), while `apps/monitor-lambda/` runs as an EventBridge Scheduler Event Function invoking the backend monitor trigger (or direct DynamoDB/SNS fallback), and `infra/` defines the AWS CDK v2 Python stacks (`LatePassDataStack` + `LatePassComputeStack`).

**Tech Stack:** Java 21, Spring Boot `4.2.1`, AWS SDK v2 (`dynamodb`, `sns`, `url-connection-client`), Springdoc OpenAPI `3.3.0`, JUnit 5 + MockMvc, Python `3.12` (Lambda + CDK v2), Docker.

**Spec:** [SPEC-late-pass-v1.md](../spec/SPEC-late-pass-v1.md), [architecture.md](../architecture.md), [api-contract.md](../api-contract.md), [data-model.md](../data-model.md)

## Global Constraints

- Validate all HTTP inputs at controller boundaries using Jakarta Bean Validation and return unified `ApiError` JSON.
- Include `source`, `sourceUpdatedAt`, `generatedAt` (where applicable), and `simulation` on every travel, weather, risk, and Late Pass payload.
- Late Pass reports must explicitly include the non-official certificate disclaimer; never claim official Indian Railways, IRCTC, college, or employer certification.
- Fog simulation (`POST /api/simulation/fog`) must feed simulated inputs into the same backend `RiskEngine` rather than overriding UI status.
- Never leak passenger PII, stack traces, or signing/AWS secrets in public verification responses (`GET /api/passes/verify/{passId}`) or error payloads.
- Never commit secrets; `PASS_SIGNING_SECRET` must be set in `aws` profile and generated ephemerally in local dev if unset.
- IAM policies defined via CDK `grant*()` must follow least privilege; without `aws` CLI / Access Analyzer locally, mark any IAM artifacts as pending validation before deployment.

## Review Focus

1. **Stale or missing train status masquerading as Safe:** Missing `expectedDelayMinutes` or `dataUpdatedAt` older than `maxStatusAgeMinutes` (default `30`) must classify as `UNKNOWN`, never `SAFE`, regardless of remaining schedule gap.
2. **Early train falsely inflating transfer buffer:** Negative `expectedDelayMinutes` must clamp to `0` (`Math.max(0, delay)`) so an early leg never artificially widens the transfer margin.
3. **Client-spoofed delay or tampered pass payload:** `POST /api/passes` must source delay and attribution strictly from server-side `RiskAssessmentService`, and `GET /api/passes/verify/{passId}` must perform constant-time HMAC-SHA256 verification and detect tampering.
4. **Notification storm on unchanged scheduled checks:** Repeated scheduled checks with an unchanged risk status must record `SKIPPED` in `NotificationState` and suppress duplicate SNS publishes; SNS exceptions must log and record `FAILED` without corrupting journey data.
5. **External provider timeout or rate-limit flood:** Open-Meteo network timeouts/5xx responses must degrade gracefully with attributed fallback metadata rather than throwing 500s, and `RateLimitFilter` must bound tracked client entries so memory cannot grow without limit.

---

### Task 1: Maven Dependencies, Configuration & Shared Fixtures
**Files:**
- Modify: `backend/pom.xml`, `backend/src/main/resources/application.properties` (or replace with `application.yml` + `application-aws.yml`)
- Create: `backend/src/main/java/com/team_monk/backend/config/AppProperties.java`
- Create: `backend/src/main/resources/sample-data/{trains.json,alternatives.json,stations.json}`
- Create: `packages/shared/fixtures/sambalpur-delhi-jaipur.json`, `.env.example`

- [ ] Add AWS SDK v2 BOM + `dynamodb`, `sns`, `url-connection-client`, and `springdoc-openapi-starter-webmvc-ui` `3.3.0` to `backend/pom.xml`.
- [ ] Configure `application.yml` (local defaults: `app.storage.mode=memory`, `app.aws.sns.enabled=false`) and `application-aws.yml` (`app.storage.mode=dynamodb`, `app.aws.sns.enabled=true`).
- [ ] Verify existing `/health` tests still pass via `./mvnw test`.

---

### Task 2: Domain Core & Risk Engine (TDD)
**Files:**
- Create: `backend/src/main/java/com/team_monk/backend/domain/model/{TransportType,RiskStatus,VerificationStatus,DataFreshness,Leg,Journey,JourneyUpdate,LatePass,NotificationStateRecord,NotificationResult,Station,TrainScheduleSample,AlternativeOption}.java`
- Create: `backend/src/main/java/com/team_monk/backend/domain/risk/{RiskEngine,RiskInput,RiskResult}.java`
- Create: `backend/src/main/java/com/team_monk/backend/domain/util/{IdGenerator,PassSigner,TimeUtil}.java`
- Test: `backend/src/test/java/com/team_monk/backend/domain/risk/RiskEngineTest.java`

- [ ] Write failing `RiskEngineTest` covering `SAFE`, `WARNING`, `HIGH_RISK`, `MISSED`, `UNKNOWN` (missing), `UNKNOWN` (stale > 30m), negative delay clamping, and `Sambalpur -> Delhi -> Jaipur` (`+50m` delay on `45m` usable buffer => `-5m` `HIGH_RISK`).
- [ ] Run `./mvnw test` -> confirm RED.
- [ ] Implement domain models, `RiskEngine`, `IdGenerator`, `TimeUtil`, and `PassSigner` (HMAC-SHA256 + SHA-256 canonical verification).
- [ ] Run `./mvnw test` -> confirm GREEN.

---

### Task 3: Ports, In-Memory Adapters & External Data Providers (TDD)
**Files:**
- Create: `backend/src/main/java/com/team_monk/backend/port/{JourneyRepository,JourneyUpdateRepository,PassRepository,NotificationStateRepository,TrainStatusProvider,WeatherProvider,AlternativeCatalog,AlertNotifier}.java`
- Create: `backend/src/main/java/com/team_monk/backend/adapter/persistence/memory/{InMemoryJourneyRepository,InMemoryJourneyUpdateRepository,InMemoryPassRepository,InMemoryNotificationStateRepository}.java`
- Create: `backend/src/main/java/com/team_monk/backend/adapter/external/{JsonStationDirectory,SampleTrainStatusProvider,OpenMeteoWeatherProvider,JsonAlternativeCatalog}.java`
- Create: `backend/src/main/java/com/team_monk/backend/adapter/notification/LogAlertNotifier.java`
- Test: `backend/src/test/java/com/team_monk/backend/adapter/external/OpenMeteoWeatherProviderTest.java`

- [ ] Write failing tests verifying Open-Meteo parsing, fallback on HTTP timeout/5xx, sample train status + simulation delay lookup, and alternative route filtering/sorting without confirmed-seat claims.
- [ ] Implement ports, in-memory repositories, JSON loaders, and Open-Meteo `RestClient` adapter with explicit timeout and fallback attribution.
- [ ] Verify GREEN.

---

### Task 4: AWS DynamoDB & SNS Adapters + AWS Health Indicator (TDD)
**Files:**
- Create: `backend/src/main/java/com/team_monk/backend/config/{AwsConfig,DynamoTableInitializer}.java`
- Create: `backend/src/main/java/com/team_monk/backend/adapter/persistence/dynamo/{DynamoJourneyRepository,DynamoJourneyUpdateRepository,DynamoPassRepository,DynamoNotificationStateRepository,DynamoDbHealthIndicator}.java`
- Create: `backend/src/main/java/com/team_monk/backend/adapter/notification/SnsAlertNotifier.java`
- Test: `backend/src/test/java/com/team_monk/backend/adapter/persistence/dynamo/DynamoRepositoriesTest.java`
- Test: `backend/src/test/java/com/team_monk/backend/adapter/notification/SnsAlertNotifierTest.java`

- [ ] Write unit tests using mocked `DynamoDbClient` and `SnsClient` verifying all 4 tables (`Journeys`, `JourneyUpdates`, `LatePasses`, `NotificationState`) attribute mapping, query sort ordering, and SNS publish payload formatting.
- [ ] Implement AWS SDK v2 `DynamoDbClient` & `SnsClient` configuration (supporting `endpointOverride` for local DynamoDB/LocalStack), conditional repositories (`app.storage.mode=dynamodb`), `DynamoDbHealthIndicator`, and `SnsAlertNotifier`.
- [ ] Verify GREEN.

---

### Task 5: Application Services, Notification Deduplication & Monitoring (TDD)
**Files:**
- Create: `backend/src/main/java/com/team_monk/backend/service/{JourneyService,RiskAssessmentService,AlternativeService,SimulationService,PassService,NotificationService,MonitoringService}.java`
- Test: `backend/src/test/java/com/team_monk/backend/service/{NotificationServiceTest,PassServiceTest,MonitoringServiceTest}.java`

- [ ] Write failing tests for:
  - `NotificationService`: `SAFE -> HIGH_RISK` publishes once and saves `SENT`; `HIGH_RISK -> HIGH_RISK` records `SKIPPED` with zero extra publishes; SNS failure records `FAILED` without throwing.
  - `PassService`: server-computed delay/source, unguessable `LP-...` ID, `VERIFIED`, `INVALID`, `INTEGRITY_FAILED` on tampered field, zero PII in public DTO.
  - `MonitoringService`: re-evaluates journeys, records `JourneyUpdate`, triggers `NotificationService`.
- [ ] Implement services and verify GREEN.

---

### Task 6: REST Controllers, Validation, Security Hardening & E2E Flow Tests (TDD)
**Files:**
- Create: `backend/src/main/java/com/team_monk/backend/dto/LatePassDtos.java`
- Create: `backend/src/main/java/com/team_monk/backend/exception/{ApiError,ApiException,GlobalExceptionHandler}.java`
- Create: `backend/src/main/java/com/team_monk/backend/config/{WebConfig,SecurityHeadersFilter,RateLimitFilter,MonitorSecretGuard}.java`
- Create: `backend/src/main/java/com/team_monk/backend/controller/{JourneyController,DataController,SimulationController,PassController,MonitoringController}.java`
- Test: `backend/src/test/java/com/team_monk/backend/api/LatePassFlowTest.java`

- [ ] Write failing MockMvc flow tests exercising `POST /api/journeys` → `GET /api/journeys/{id}/risk` (`SAFE`) → `POST /api/simulation/fog` (`enabled=true` -> `HIGH_RISK`/`MISSED`) → `GET /api/journeys/{id}/alternatives` → `POST /api/passes` → `GET /api/passes/verify/{passId}` → `GET /api/journeys/{id}/history` → `POST /api/internal/monitor/run` (auth guard + run) + validation 400s + rate limiting.
- [ ] Implement controllers, validation, bounded `RateLimitFilter`, CORS allowlist, security headers filter, and `GlobalExceptionHandler`.
- [ ] Verify full Maven suite passes (`./mvnw test`).

---

### Task 7: AWS Lambda Scheduled Monitor, Containerization & AWS CDK Infrastructure
**Files:**
- Create: `backend/Dockerfile`, `backend/.dockerignore`
- Create: `apps/monitor-lambda/{handler.py,requirements.txt,tests/test_handler.py}`
- Create: `infra/{app.py,cdk.json,requirements.txt,stacks/__init__.py,stacks/data_stack.py,stacks/compute_stack.py,tests/test_stacks.py}`
- Create: `scripts/{create-dynamodb-tables.sh,verify-local-e2e.sh}`

- [ ] Implement `apps/monitor-lambda/handler.py` supporting `backend_trigger` (EventBridge -> Lambda -> `POST /api/internal/monitor/run`) and `direct_dynamodb` fallback, with full `python3 -m unittest` test coverage.
- [ ] Implement `backend/Dockerfile` (multi-stage Maven build + non-root runtime user + `/health` `HEALTHCHECK`).
- [ ] Implement AWS CDK v2 Python stacks (`LatePassDataStack` for 4 DynamoDB tables + `LatePassComputeStack` for SNS topic, ECR repo, `monitor-lambda` with SQS DLQ, EventBridge Scheduler, CloudWatch alarms, and CDK `grant*()` IAM permissions) + structural `unittest` tests.
- [ ] Run all backend JUnit 5 tests, package JAR (`./mvnw package`), and run Python unit tests (`apps/monitor-lambda` and `infra`) and confirm all pass.
