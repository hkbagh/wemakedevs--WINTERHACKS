# Testing & Hackathon Demo Guide — Late Pass

**Source:** [Late_Pass_Project_Plan_Proposal.md](./Late_Pass_Project_Plan_Proposal.md) (Sections 7, 17, 21, 22)

## 1. Automated Test Scenarios

| Suite | Command | Verified Coverage |
|---|---|---|
| Backend (`backend/`) | `cd backend; .\mvnw -B test` | `43` JUnit 5 tests (`RiskEngineTest` 10 tests, `OsrmRouteGeometryProviderTest` 2 tests, `LocationSearchServiceTest` 2 tests, `LocationControllerTest` 1 test, `OpenMeteoGeocodingProviderTest` 1 test, `SampleTrainStatusProviderTest` 2 tests, `OpenMeteoWeatherProviderTest` 2 tests, `LatePassFlowTest`, `DynamoRepositoriesTest`, `PassServiceTest`, `SecurityAndRateLimitTest`, `MonitoringServiceTest`, `NotificationServiceTest`, `SnsAlertNotifierTest`, `HealthServiceTest`, `PassSignerTest`) |
| Frontend (`apps/web/`) | `cd apps/web; npm run typecheck; npm run build; npm audit --audit-level=high` | TypeScript strict check (`tsc --noEmit`), Vite production bundle, `0` npm audit vulnerabilities |
| Lambda & CDK | `python -m unittest discover -s apps/monitor-lambda/tests -v` & `infra/tests` | `5` Lambda handler tests + `3` CDK stack/structure tests |

### 1.1 Risk Calculation Unit Tests
| Scenario | Expected Status | Notes |
|---|---|---|
| No delay, `Remaining Buffer >= 30 min` | `Safe` | Normal connection margin |
| Tight margin (`10 <= Remaining Buffer < 30 min`) | `Warning` | Warn passenger early |
| Delay leaves `< 10 min` (including negative before departure) | `High Risk` | E.g., Sambalpur→Delhi→Jaipur with 50m delay vs 45m usable buffer = `-5m` |
| Expected arrival after connecting departure | `Missed` | Connection unachievable |
| Missing train running status | `Unknown` | Never treat missing as on time (`confidencePercent` penalized) |
| Stale train status beyond max age | `Unknown` | Surface `sourceUpdatedAt` age and `Stale train feed` factor |
| Aging feed (`> maxAge/2`) + dense fog (`< 100 m`) + `TRAIN → BUS` | Recalculated (`High Risk` / `Missed`) | Adds `effectiveTransferMinutes`, `weatherDelayMinutes`, and `stalenessBufferMinutes` |
| Night arrival (`23:00–05:00`) + unavailable weather | Penalty applied | Adds overnight transfer (`+5m`) and missing weather (`+5m`) uncertainty buffers |
| Fog simulation enabled (`45m` visibility, `+75m` delay) | Recalculated (`High Risk` / `Missed`) | Same backend `RiskEngine` executed with `simulation: true` |

### 1.2 QR Verification Tests
- Valid `passId` returns original stored record + `VERIFIED_BY_LATE_PASS` (plus simulation/third-party badge).
- Unknown `passId` returns `INVALID`.
- Altered record fails HMAC-SHA256 canonical check (`INTEGRITY_CHECK_FAILED`).
- Public response contains **zero private PII** (no passenger phone/email).
- `SecurityAndRateLimitTest` verifies HSTS, CSP, `X-Permitted-Cross-Domain-Policies`, `POST /api/journeys` rate limiting (`429` + `Retry-After: 60`), and `>= 32`-char secret enforcement.
- `SampleTrainStatusProviderTest` verifies RailCore live JSON parsing (`X-RailCore-Key`, `{date}`) and sample-data fallback on server error.

### 1.3 Notification & Monitoring Tests
- Transition `Safe → High Risk` triggers alert.
- Repeated checks with unchanged status do **not** emit duplicate alerts.
- Recovery `High Risk → Safe` updates `NotificationState` cleanly.
- Failed SNS delivery is logged to CloudWatch without corrupting `Journeys` or `LatePasses`.

---

## 2. Stage Demo Script (WOW Flow)

**Scenario:** Passenger travelling **Sambalpur → Delhi → Jaipur** (Leg 1 scheduled arrival `10:00 AM`, Leg 2 departure `11:00 AM`, transfer time `15 min` → `45 min` usable buffer).

1. **Normal State:** On `/` (`PlannerPage`), inspect **Sambalpur → Delhi → Jaipur**, type into **LocationCombobox** (e.g., `NDLS`) to demonstrate ranked fuzzy/geocoded search, then click **Check connection** to open `/journey/:id` showing the verdict, `Confidence %`, **Factors considered** breakdown (`Reported delay`, `Inter-modal transfer`, `Boarding cutoff`), timeline, and multi-vertex corridor map with intermediate junction waypoints.
2. **WOW 2 — Fog Simulation ON:** Click **Dense (+75m)** in the **Fog demo** bar. Show visibility dropping (`45 m`), simulated delay increasing (`+75 min`), net margin turning negative via backend recalculation, and verdict switching to **Connection likely missed** (with `Simulation active` badge).
3. **Alternatives:** Inspect recommended next trains & buses from Delhi to Jaipur in the **Next trains & buses** tab (clearly marked as reference schedules).
4. **WOW 1 — Scannable Late Pass:** Click **Get Late Pass** to open the QR modal (and download PDF). Invite a judge to scan the QR on their own phone camera to open `/verify/:passId` showing stored record integrity, source, and non-official disclaimer.
5. **WOW 3 — WhatsApp Update:** Click **Share on WhatsApp** to open `wa.me` with the pre-filled update and verification link (user sends manually).
6. **Reset:** Click **Live / Off** in the **Fog demo** bar to confirm restoration of normal/live data.
