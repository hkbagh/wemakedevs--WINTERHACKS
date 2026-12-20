# Architecture — Late Pass

**Status:** Implemented (V1 local, RailCore live integration, OSRM corridor maps + Carto/Leaflet, multi-factor `RiskEngine`, shadcn/ui frontend, and AWS CDK stacks synthesized & audited)  
**Date:** 2026-12-20

> For a step-by-step walkthrough of how every subsystem operates together in code, see [How Late Pass Works](./how-it-works.md).

## 1. System Overview

Late Pass is a travel-disruption assistant built to prevent missed train or bus connections during winter fog and unexpected service delays. It combines journey scheduling, third-party/sample railway status and weather data, a deterministic connection risk engine, alternative transport suggestions, and QR-verifiable digital delay reports (**Late Passes**).

### Key Design Principles
1. **Transparency & Attribution:** Every status, weather figure, and Late Pass must carry its data source, source update timestamp, generation timestamp, and a `simulation` flag. A Late Pass is an **application-generated report**, never an official Indian Railways, IRCTC, college, or employer certificate.
2. **Real Engine for Simulation:** Fog simulation (`SIMULATION` mode) must alter the input payload fed into the backend risk engine—never hardcode UI status colors without running the risk calculation.
3. **Conservative Staleness Handling:** Missing or stale railway updates must never be treated as "on time"; stale/missing critical inputs resolve to `Unknown` or an uncertainty warning.
4. **Staged Cloud Rollout:** Core journey, risk, fog simulation, alternatives, and QR verification workflows work first via the REST API and sample datasets, with AWS DynamoDB, EventBridge Scheduler, Lambda, and SNS wired in cleanly without duplicating core backend logic.

---

## 2. High-Level Architecture

```mermaid
flowchart TD
    U[Passenger / Judge] --> CF[CloudFront HTTPS + S3 OAC]
    CF --> FE[apps/web: React 19 + Vite + Tailwind v4]
    CF -->|/api/* & /health| API[backend: Spring Boot 4.2.1 on ECS Fargate]

    API --> RAIL[RailCore Live API / Sample Fallback]
    API --> WX[Open-Meteo Weather & Geocoding]
    API --> GEO[OSRM + Rail Corridor Geometry]
    API --> ALT[Alternative Service Dataset]
    API --> RISK[Multi-Factor Risk Engine]

    RISK --> DB[(Amazon DynamoDB: 4 Tables)]
    API --> PASS[Late Pass Generator + HMAC-SHA256]
    PASS --> DB
    FE --> QR[QR Code + jsPDF + WhatsApp]

    QR --> VERIFY[Public /verify/:passId Page]
    VERIFY --> CF

    EB[EventBridge Scheduler] --> L[apps/monitor-lambda: Python 3.12]
    L --> API
    L -. fallback .-> DB
    API --> SNS[Amazon SNS Notifications]
    L -. fallback .-> SNS
    SNS --> USER[Passenger Email / SMS]
```

---

## 3. Repository Layout Mapping

| Directory | Role | Stack |
|---|---|---|
| `apps/web/` | Verdict-first UI (`PlannerPage`, `DashboardPage`, `VerifyPage`, `LocationCombobox`, `RouteMapCard`, `RiskSummaryCard`, `PassModal`, `ConnectionTimeline`) | React 19, Vite 6, TypeScript, Tailwind CSS v4, shadcn/ui (Radix UI), Leaflet, Lucide React, `qrcode`, `jspdf ^4.2.1` |
| `backend/` | Hexagonal Spring Boot REST API (`domain`, `port`, `service`, `adapter`, `controller`), RailCore + Open-Meteo (Weather + Geocoding) + OSRM corridor geometry adapters, multi-factor `RiskEngine`, pass HMAC signing/verification, `/health` | Java 21, Spring Boot `4.2.1`, Springdoc OpenAPI `3.3.0` (disabled in `aws`), AWS SDK v2 (`dynamodb`, `sns`), Maven, JUnit 5 |
| `apps/monitor-lambda/` | Scheduled background monitoring Event Function (`backend_trigger` with cached `MONITOR_TRIGGER_SECRET_ARN` + paginated `direct_dynamodb` fallback) | Python 3.12, AWS Lambda, EventBridge Scheduler |
| `packages/shared/` | Shared API demo fixtures (e.g., `sambalpur-delhi-jaipur.json`) | JSON |
| `infra/` | AWS CDK v2 Python stacks (`LatePassDataStack-<env>` + `LatePassComputeStack-<env>`) for env-scoped DynamoDB, CloudFront + S3 OAC, ECS Fargate ALB (circuit breaker + autoscaling), Secrets Manager, Lambda, EventBridge Scheduler, SNS, and CloudWatch alarms | Python 3.12, AWS CDK v2 |
| `scripts/` | DynamoDB table bootstrap (`create-dynamodb-tables.sh`) and end-to-end smoke test (`verify-local-e2e.sh`) | Bash |
| `documentation/` | Proposal, architecture, UI/UX plan, API contracts, data model, specs, ADRs, CI/CD & AWS deployment plans, testing & demo guides, and task tracking | Markdown |

---

## 4. Connection Risk Engine Rules

The risk engine computes connection safety deterministically for a 2-leg journey (`Leg 1 → Transfer Station → Leg 2`), adjusting both transfer friction and weather/staleness delay propagation (full parameter reference in [reference-risk-and-routing.md](./reference-risk-and-routing.md)):

```text
Effective Transfer        = Transfer Time + Inter-Modal Penalty + Overnight Penalty + 3 min Boarding Cutoff
Total Estimated Delay     = Clamped Reported Delay + Weather/Fog Delay + Aging Feed-Drift Cushion
Effective Remaining Buffer= Scheduled Gap − Effective Transfer − Total Estimated Delay
```

### Prototype Thresholds (Configurable)

| Condition | Risk Status | Notes |
|---|---|---|
| Missing or stale critical status data (`age > 30 min`) | `Unknown` | Do not assume on-time arrival; returns penalized `confidencePercent` |
| Estimated arrival after connecting departure | `Missed` | Connection cannot be met under current delay + weather estimate |
| `Effective Remaining Buffer < 10 minutes` | `High Risk` | Tight margin after transfer complexity, fog, and feed drift |
| `10 minutes <= Effective Remaining Buffer < 30 minutes` | `Warning` | Tight buffer or aging telemetry |
| `Effective Remaining Buffer >= 30 minutes` | `Safe` | Sufficient net margin under current multi-factor estimate |

> Note: These thresholds are prototype defaults and not universal railway safety guarantees.

---

## 5. Fog Simulation Flow

- **Simulation OFF:** Uses normal demonstration scenario or live provider data; records real source and freshness timestamps.
- **Simulation ON:** Overrides environmental/delay inputs (e.g., visibility `45 m`, sample delay `75 min`) with `simulation: true`, passes them through the **same** backend risk engine, recalculates buffer and status (`Safe` → `High Risk`), refreshes alternative service suggestions, and renders a visible **SIMULATION** badge.

---

## 6. Security, Privacy & Reliability Boundaries

- Validate all request payloads on the backend (`Spring Validation`) and configure `server.forward-headers-strategy: native` in `aws` profile so `RateLimitFilter` keys on real client IPs behind CloudFront/ALB.
- Keep third-party API keys (`RAILWAY_STATUS_API_KEY`) and AWS credentials out of source code and frontend bundles; enforce `>= 32`-char `PASS_SIGNING_SECRET` and `>= 24`-char `MONITOR_TRIGGER_SECRET` in AWS mode, and apply least-privilege IAM roles per component.
- Use unguessable random `passId` values and rate-limit `POST /api/journeys`, `POST /api/passes`, `GET /api/passes/verify/{passId}`, and `POST /api/simulation/fog` with `Retry-After: 60`.
- Apply defensive HTTP security headers (`HSTS`, `X-Content-Type-Options`, `X-Frame-Options`, `Referrer-Policy`, `Permissions-Policy`, `Content-Security-Policy` on API responses, and CloudFront `ResponseHeadersPolicy.SECURITY_HEADERS` on the SPA).
- Public verification pages must **never** expose passenger phone numbers, email addresses, or private contact metadata.
- Track `lastNotifiedRiskStatus` in `NotificationState` so background monitoring only triggers SNS alerts on meaningful state transitions (or configured reminders), never on every poll.
- Store an HMAC-SHA256 integrity hash (`PassSigner`) on pass creation and verify it in constant time on verification requests.
