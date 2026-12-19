# Architecture — Late Pass

**Status:** Proposed (derived from [Late_Pass_Project_Plan_Proposal.md](./Late_Pass_Project_Plan_Proposal.md))  
**Date:** 2026-12-20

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

    API --> RAIL[Railway Data Provider / Sample Fallback]
    API --> WX[Open-Meteo Weather API]
    API --> ALT[Alternative Service Dataset]
    API --> RISK[Connection Risk Engine]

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
| `apps/web/` | Passenger UI, journey planner with live margin preview, risk dashboard + connection timeline, fog simulation presets, PDF/QR modal, public `/verify/:passId` | React 19, Vite 6, TypeScript, Tailwind CSS v4, Lucide React, `qrcode`, `jspdf` |
| `backend/` | Hexagonal Spring Boot REST API (`domain`, `port`, `service`, `adapter`, `controller`), validation, risk engine, Open-Meteo integration, pass generation & verification, `/health` | Java 21, Spring Boot `4.2.1`, Springdoc OpenAPI `3.3.0`, AWS SDK v2 (`dynamodb`, `sns`), Maven, JUnit 5 |
| `apps/monitor-lambda/` | Scheduled background monitoring Event Function invoking `/api/internal/monitor/run` (with direct DynamoDB/SNS fallback) | Python 3.12, AWS Lambda, EventBridge Scheduler |
| `packages/shared/` | Shared API demo fixtures (e.g., `sambalpur-delhi-jaipur.json`) | JSON |
| `infra/` | AWS CDK v2 Python stacks (`LatePassDataStack` + `LatePassComputeStack`) for DynamoDB, CloudFront + S3, ECS Fargate ALB, Secrets Manager, Lambda, EventBridge Scheduler, SNS, and CloudWatch alarms | Python 3.12, AWS CDK v2 |
| `scripts/` | DynamoDB table bootstrap (`create-dynamodb-tables.sh`) and end-to-end smoke test (`verify-local-e2e.sh`) | Bash |
| `documentation/` | Proposal, architecture, API contracts, data model, specs, ADRs, CI/CD plan, testing & demo guides, and task tracking | Markdown |

---

## 4. Connection Risk Engine Rules

The risk engine computes connection safety deterministically for a 2-leg journey (`Leg 1 → Transfer Station → Leg 2`):

```text
Usable Buffer    = Connecting Departure − Scheduled Arrival − Transfer Time
Remaining Buffer = Connecting Departure − Expected Arrival  − Transfer Time
                 = Usable Buffer − Expected Delay
```

### Prototype Thresholds (Configurable)

| Condition | Risk Status | Notes |
|---|---|---|
| Missing or stale critical status data | `Unknown` | Do not assume on-time arrival |
| Estimated arrival after connecting departure | `Missed` | Connection cannot be met under current estimate |
| `Remaining Buffer < 10 minutes` | `High Risk` | Includes negative buffer before departure cutoff |
| `10 minutes <= Remaining Buffer < 30 minutes` | `Warning` | Tight buffer or aging status data |
| `Remaining Buffer >= 30 minutes` | `Safe` | Sufficient buffer under current estimate |

> Note: These thresholds are prototype defaults and not universal railway safety guarantees.

---

## 5. Fog Simulation Flow

- **Simulation OFF:** Uses normal demonstration scenario or live provider data; records real source and freshness timestamps.
- **Simulation ON:** Overrides environmental/delay inputs (e.g., visibility `45 m`, sample delay `75 min`) with `simulation: true`, passes them through the **same** backend risk engine, recalculates buffer and status (`Safe` → `High Risk`), refreshes alternative service suggestions, and renders a visible **SIMULATION** badge.

---

## 6. Security, Privacy & Reliability Boundaries

- Validate all request payloads on the backend (`Spring Validation`).
- Keep third-party API keys and AWS credentials out of source code and frontend bundles; apply least-privilege IAM roles per component.
- Use unguessable random `passId` values and rate-limit `POST /api/passes` and `GET /api/passes/verify/{passId}`.
- Public verification pages must **never** expose passenger phone numbers, email addresses, or private contact metadata.
- Track `lastNotifiedRiskStatus` in `NotificationState` so background monitoring only triggers SNS alerts on meaningful state transitions (or configured reminders), never on every poll.
- Store a canonical SHA-256 integrity hash (and optional asymmetric signature) on pass creation and recompute/verify it on verification requests.
