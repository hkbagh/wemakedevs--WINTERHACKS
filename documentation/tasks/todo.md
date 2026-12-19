# Task Checklist — Late Pass

Tracking discrete tasks mapped to [capability-map.md](../spec/capability-map.md) and [plan.md](./plan.md).

## 0. Alignment & Scaffolding
- [ ] Confirm open stack/DB/hosting questions in `documentation/spec/SPEC-late-pass-v1.md`
- [ ] Create `.gitignore`, `.env.example`, and shared JSON fixtures in `packages/shared/`
- [ ] Initialize `apps/api` (Spring Boot) and `apps/web` (React + Vite + Tailwind)

## 1. Backend Core & Risk Engine (`apps/api`)
- [ ] Implement `journey-core`: `POST /api/journeys`, `GET /api/journeys/{id}`, `GET /api/journeys/{id}/history`
- [ ] Implement `data-providers`: Open-Meteo `GET /api/weather` + railway sample/provider `GET /api/trains/{number}/status` + alternative JSON loader
- [ ] Implement `risk-engine`: buffer calculation, `Safe`/`Warning`/`High Risk`/`Missed`/`Unknown` rules, staleness guard, JUnit 5 unit tests
- [ ] Implement `POST /api/simulation/fog` feeding simulated inputs through `risk-engine`

## 2. Late Pass & Public Verification (`apps/api`)
- [ ] Implement `POST /api/passes` with random unguessable `passId` and SHA-256 canonical integrity hash
- [ ] Implement `GET /api/passes/verify/{passId}` with rate limiting, no-PII output, and integrity/simulation status flags
- [ ] Add verification unit/integration tests (valid, invalid, tampered, simulated)

## 3. Frontend & WOW Flows (`apps/web`)
- [ ] Build Home & 2-leg Journey Planner screen
- [ ] Build Risk Dashboard (buffer breakdown, source/freshness badges, Fog Simulation toggle + subtle fog animation)
- [ ] Build Alternative Services panel (train/bus cards with source attribution, no false seat claims)
- [ ] Build Late Pass preview + `qrcode` render + `jsPDF` export + WhatsApp Click-to-Chat button
- [ ] Build public `/verify/:passId` mobile-friendly verification page with official-disclaimer banner

## 4. AWS Persistence & Monitoring (`infra`, `apps/monitor-lambda`)
- [ ] Wire DynamoDB repositories (`Journeys`, `JourneyUpdates`, `LatePasses`, `NotificationState`)
- [ ] Implement `apps/monitor-lambda` periodic check + SNS alert only on meaningful risk-state transition
- [ ] Define EventBridge Scheduler, Lambda, DynamoDB, SNS, and least-privilege IAM in `infra/`

## 5. Deployment & Final Verification
- [ ] Deploy web & API over public HTTPS
- [ ] Run end-to-end demo rehearsal from `documentation/testing-and-demo.md` including live phone QR scan
