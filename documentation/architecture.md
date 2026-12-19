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
    U[Passenger / Judge] --> FE[apps/web: React + Vite]
    FE --> API[apps/api: Spring Boot REST API]

    API --> RAIL[Railway Data Provider / Sample Fallback]
    API --> WX[Open-Meteo Weather API]
    API --> ALT[Alternative Service Dataset]
    API --> RISK[Connection Risk Engine]

    RISK --> DB[(Amazon DynamoDB)]
    API --> PASS[Late Pass Generator + Hash/Sign]
    PASS --> DB
    PASS --> QR[QR Code + jsPDF]

    QR --> VERIFY[Public Verification Page]
    VERIFY --> API

    EB[EventBridge Scheduler] --> L[apps/monitor-lambda: AWS Lambda]
    L --> RAIL
    L --> WX
    L --> RISK
    L --> DB
    L --> SNS[Amazon SNS Notifications]
    SNS --> USER[Passenger Email / SMS]

    FE --> WA[WhatsApp Click-to-Chat]
```

---

## 3. Repository Layout Mapping

| Directory | Role | Planned Stack |
|---|---|---|
| `apps/web/` | Passenger UI, journey planner, risk dashboard, fog simulation controls, PDF/QR preview, public `/verify/:passId` page | React, Vite, JS/TS, Tailwind CSS, Lucide React, QRCode, jsPDF |
| `apps/api/` | User-facing REST API, validation, risk engine, external data integration + fallback, pass generation & verification | Java 21, Spring Boot (Web, Validation, Springdoc OpenAPI), AWS SDK |
| `apps/monitor-lambda/` | Scheduled background monitoring & alert state-transition checks | AWS Lambda triggered by EventBridge Scheduler |
| `packages/shared/` | Shared API DTO examples, error codes, and prepared sample JSON datasets (trains, alternatives, demo scenarios) | JSON / OpenAPI / shared schema definitions |
| `infra/` | Infrastructure definitions for DynamoDB tables, EventBridge schedules, Lambda, SNS topics, and least-privilege IAM roles | AWS CDK / CloudFormation / Terraform (TBD) |
| `scripts/` | Local dev helpers, sample-data seeders, and demo verification scripts | Shell / CLI scripts |
| `documentation/` | Proposal, architecture, API contracts, data model, specs, ADRs, testing & demo guides, and task tracking | Markdown |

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
