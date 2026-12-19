# Implementation Plan — Late Pass

**Target Timeline:** 1.5–2 Day Hackathon Prototype  
**Source:** [Late_Pass_Project_Plan_Proposal.md](../Late_Pass_Project_Plan_Proposal.md) (Sections 18, 19, 23)

## Phase 0: Alignment & Setup
- Confirm stack open questions in [SPEC-late-pass-v1.md](../spec/SPEC-late-pass-v1.md) (Java 21/Spring Boot vs alternative, TS vs JS, Day-1 storage, deployment hosts).
- Freeze shared JSON fixtures and API DTO shapes in `packages/shared/` matching [api-contract.md](../api-contract.md).

## Phase 1: Day 1 — Core Application (`journey-core`, `data-providers`, `risk-engine`, base `web-client`)
1. **Scaffold Apps & Configs:** Initialize `apps/web` (React + Vite + Tailwind) and `apps/api` (Spring Boot + Maven + Validation + OpenAPI), plus `.env.example` and `.gitignore`.
2. **Core Journey & Data Providers:** Implement `POST /api/journeys`, `GET /api/journeys/{id}`, sample railway dataset fallback (`Sambalpur → Delhi → Jaipur`), and Open-Meteo `GET /api/weather` proxy with `source` & `sourceUpdatedAt`.
3. **Connection Risk Engine:** Implement buffer math, threshold status mapping (`Safe`, `Warning`, `High Risk`, `Missed`, `Unknown`), staleness handling, and unit tests.
4. **Core UI Screens:** Build Journey Planner and Risk Dashboard displaying buffer breakdown, source attribution, and freshness timestamps.

**Checkpoint 1:** User can enter a 2-leg journey and view calculated connection risk with clear data attribution.

## Phase 2: Day 2 — WOW Features & AWS Integration (`late-pass-verification`, full `web-client`, `scheduled-monitoring`)
1. **Fog Simulation & Alternatives:** Implement `POST /api/simulation/fog` feeding simulated inputs through the backend risk engine, plus `GET /api/journeys/{id}/alternatives` using prepared JSON schedules.
2. **Late Pass & QR Verification:** Implement `POST /api/passes` (unguessable ID + SHA-256 canonical integrity hash) and `GET /api/passes/verify/{passId}`, browser QR + jsPDF certificate download, and public `/verify/:passId` route.
3. **WhatsApp Click-to-Chat:** Add one-click pre-filled `wa.me` share flow on Late Pass preview.
4. **AWS Persistence & Background Monitoring (Staged):**
   - Connect Amazon DynamoDB (`Journeys`, `JourneyUpdates`, `LatePasses`, `NotificationState`).
   - Deploy `apps/monitor-lambda` + EventBridge Scheduler + SNS state-transition notifications (`infra/`).
5. **Public HTTPS Deployment & End-to-End Rehearsal:** Deploy frontend and backend over HTTPS and test live mobile phone QR scan before presentation.

**Checkpoint 2:** Complete stage demo flow (`Safe` → Fog ON → `High Risk` + alternatives → Late Pass PDF/QR → phone scan verify → WhatsApp share) succeeds reliably.

## Priority Fallback Order (If Time Becomes Limited)
Build strictly in this order; a rock-solid sample-data demo beats an incomplete live API integration:
1. Journey input (`F01`)
2. Connection risk calculator (`F04`, `F05`)
3. Fog simulation (`F06`)
4. Alternative services display (`F07`)
5. Late Pass generation & PDF (`F08`)
6. Public QR verification (`F09`)
7. WhatsApp Click-to-Chat (`F10`)
8. AWS scheduled monitoring & SNS (`F11`, `F12`)
