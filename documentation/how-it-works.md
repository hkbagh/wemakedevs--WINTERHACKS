# How Late Pass Works — End-to-End System & Implementation Guide

**Document Type:** Explanation (Diátaxis)  
**Target Audience:** Software engineers, system auditors, and hackathon judges  
**Last Updated:** 2026-12-20

Late Pass prevents missed inter-city train and bus connections during winter fog and service delays. Rather than treating missing feeds as on-time or drawing straight lines between cities, it combines intelligent hub lookup, real corridor routing, a deterministic multi-factor risk engine, and tamper-evident QR delay reports (**Late Passes**).

---

## 1. End-to-End Lifecycle (How a Check Flows Through the System)

```mermaid
sequenceDiagram
    actor U as Passenger
    participant UI as apps/web (React + Leaflet)
    participant API as backend (Spring Boot 4.2.1)
    participant LOC as LocationSearch + OSRM
    participant PROV as RailCore / Open-Meteo
    participant RISK as Multi-Factor RiskEngine
    participant DB as Memory / DynamoDB

    U->>UI: Type origin, transfer, destination in LocationCombobox
    UI->>API: GET /api/locations/search?q=...
    API-->>UI: Curated hubs + Open-Meteo IN cities
    UI->>API: POST /api/journeys
    API->>DB: Save initial Journey
    API-->>UI: journeyId (e.g., J-56175b4b)

    par Dashboard Data Fetch
        UI->>API: GET /api/journeys/{id}/risk
        API->>PROV: Fetch arriving delay + transfer weather
        API->>RISK: Evaluate transfer, weather, fog, drift & missing gaps
        RISK-->>API: Status, net margin, confidence %, riskScore, factors[]
        API->>DB: Update Journey + append JourneyUpdates + transition SNS alert
        API-->>UI: RiskResponse
    and Corridor Route Geometry
        UI->>API: GET /api/locations/route?origin=...&firstMode=TRAIN&connectingMode=BUS
        API->>LOC: Resolve hubs -> rail-corridors.json anchors -> OSRM / Bezier
        API-->>UI: firstLegPath[], connectingLegPath[], waypoints[], geometrySource
    end

    UI-->>U: Verdict-first RiskSummaryCard + ConnectionTimeline + RouteMapCard
```

---

## 2. Frontend Architecture & User Experience (`apps/web/`)

The SPA is built with **React 19, TypeScript, Vite 6, Tailwind CSS v4, shadcn/ui (Radix UI), and Leaflet**, following a verdict-first layout (`documentation/ui-ux-plan.md`):

- **Route Splitting (`App.tsx`):** `PlannerPage` loads eagerly at `/`, while `DashboardPage` (`/journey/:id`) and `VerifyPage` (`/verify` & `/verify/:passId`) load lazily via `React.lazy` wrapped in `ErrorBoundary` and `Suspense`.
- **Intelligent Location Search (`LocationCombobox.tsx`):**
  - Uses ARIA `role="combobox"` with keyboard navigation (`ArrowUp`, `ArrowDown`, `Enter`, `Escape`), debounced queries (`180 ms`), and `AbortController` cancellation so stale network responses never overwrite newer keystrokes.
  - Displays station codes (e.g., `NDLS`, `SBP`, `JP`), states, and source tags (`Station hub` vs. `City / Town`).
- **Verdict-First Dashboard (`DashboardPage.tsx` & `useJourneyDashboard.ts`):**
  - `RiskSummaryCard.tsx` opens with a plain-English verdict (`SAFE`, `WARNING`, `HIGH_RISK`, `MISSED`, or `UNKNOWN`), paired with semantic color tokens, `dataFreshness` badges, and `Confidence %`.
  - Below the headline, **Transfer window timeline** (`ConnectionTimeline.tsx`) plots scheduled arrival, delay + weather/drift overhang, `effectiveTransferMinutes`, and the connecting departure cutoff.
  - Four key metrics (**Effective transfer**, **Estimated delay**, **Net margin**, **Risk index `/100`**) sit above a **Factors considered** list showing each `+Nm` penalty badge (`HIGH`, `MEDIUM`, `LOW`).
- **Corridor Map (`RouteMapCard.tsx`):**
  - Uses Carto Voyager raster tiles when `VITE_CARTO_API_KEY` is configured in `apps/web/.env.local`, falling back cleanly to Carto `light_all` tiles.
  - Renders dual-stroke white-halo + colored polylines (`firstLegPath` solid in semantic status color, `connectingLegPath` dashed slate), `4 px` circle markers with junction tooltips (`waypoints`), Origin/Transfer/Destination pins, a transfer fog visibility halo (`45 km` when `< 500 m`, `25 km` otherwise), and an explanatory legend.
- **Late Pass Modal & Public Verification (`PassModal.tsx`, `VerifyPage.tsx`):**
  - Generates QR codes client-side (`qrcode`) pointing to `<origin>/verify/<passId>`, exports downloadable PDFs lazily via `jspdf` (`lib/pdf.ts`), and builds a pre-filled WhatsApp `wa.me` share link (`lib/format.ts`).

---

## 3. Backend Hexagonal Architecture (`backend/`)

The Spring Boot `4.2.1` (Java `21`) backend follows a clean hexagonal separation:

```text
controller (REST DTOs, validation, RateLimitFilter, SecurityHeadersFilter)
   │
   ▼
service (JourneyService, RiskAssessmentService, LocationSearchService, PassService, AlternativeService, MonitoringService, NotificationService)
   │
   ├──▶ domain (RiskEngine, PassSigner, Journey, LatePass, Station)
   │
   └──▶ port (Repositories, TrainStatusProvider, WeatherProvider, LocationGeocoder, RouteGeometryProvider, AlertNotifier)
           ▲
           │
        adapter (Memory / DynamoDB repos, SampleTrainStatusProvider, OpenMeteoWeatherProvider, OpenMeteoGeocodingProvider, OsrmRouteGeometryProvider, JsonStationDirectory, SnsAlertNotifier)
```

### 3.1 Intelligent Location Search & Real Route Rendering
1. **Station Lookup (`JsonStationDirectory.java`):** Loads curated Indian railway hubs from `sample-data/stations.json` and ranks matches deterministically:
   - Exact station code (`100`) → exact name (`95`) → exact alias (`92`) → prefix (`80`/`75`) → substring in name/state/alias (`60`/`55`) → Levenshtein typo tolerance (`<= 2` edits for queries `>= 4` chars, score `40`).
   - Also maps `"new delhi"` transparently to the `"Delhi"` hub record.
2. **Remote City Fallback (`OpenMeteoGeocodingProvider.java`):** When query length `>= 3` and local results are fewer than `min(limit, 5)`, queries Open-Meteo's keyless Indian geocoding API (`countryCode=IN`) with a bounded `500`-entry LRU cache and strict `java.net.URI` encoding.
3. **Corridor Waypoints & OSRM Snapping (`OsrmRouteGeometryProvider.java`):**
   - Loads bidirectional junction corridors from `sample-data/rail-corridors.json` (e.g., `Sambalpur ↔ Delhi` via `Jharsuguda`, `Bilaspur`, `Katni`, `Jhansi`, `Agra`; `Delhi ↔ Jaipur` via `Gurugram`, `Rewari`, `Alwar`).
   - Calls OSRM (`https://router.project-osrm.org/route/v1/driving/...?...overview=simplified&geometries=geojson`) through the junction anchors (`3500 ms` timeout, `300`-entry LRU cache), tagging output `OSRM_RAIL_CORRIDOR` or `OSRM_CORRIDOR`.
   - If OSRM is unreachable or returns no route, `buildInterpolatedFallback` computes multi-step quadratic Bezier curves across the junction anchors (`CURATED_RAIL_CORRIDOR` or `GEODESIC_INTERPOLATED`), guaranteeing routes never collapse to a bare 2-point straight line.

### 3.2 Multi-Factor Risk & Delay Estimation Engine (`RiskEngine.java`)
Unlike naive timetable calculators that only subtract `scheduledArrival` from `connectingDeparture`, `RiskAssessmentService` invokes `RiskEngine.evaluate(...)` with `multiFactorEnabled = true`:

1. **Transfer Complexity (`effectiveTransferMinutes`):**
   - Starts with user `transferTimeMinutes`.
   - **Inter-modal transfer (`TRAIN ↔ BUS`):** Adds `+5 min` (or `+3 min` if `transferTimeMinutes >= 30`) for station exit, baggage handling, and re-boarding.
   - **Overnight arrival (`23:00–04:59`):** Adds `+5 min` for reduced feeder transit and slower hub circulation.
   - **Platform/gate cutoff:** Adds `+3 min` minimum pre-departure boarding buffer.
2. **Weather & Visibility Hazards (`weatherDelayMinutes`):**
   - **Missing weather feed:** Never assumed clear — adds `+5 min` delay buffer (`+10` hazard score).
   - **Visibility tiers:** `< 100 m` adds `+15 min` live (`+4 min` in simulation, so a preset's `simulatedDelayMinutes` is not overly double-counted); `< 500 m` adds `+8 min` (`+2 min` simulated); `< 1000 m` adds `+3 min` (non-simulated).
   - **Radiation fog formation:** If visibility is `>= 500 m` (or null) and WMO code is `45`/`48` or `humidity >= 90%` & `temp <= 12°C`, adds `+4 min`.
   - **Storm/heavy rain WMO codes (`63, 65, 81, 82, 95, 96, 99`):** Adds `+6 min`.
3. **Train Telemetry Gaps & Feed Staleness:**
   - **Early arrivals:** Clamped to `0 min` so running ahead of schedule never artificially inflates connection margin.
   - **Missing (`delay == null` or `updatedAt == null`) or Stale (`age > maxStatusAgeMinutes`):** Immediately resolves to `RiskStatus.UNKNOWN` with high `riskScore` and penalized `confidencePercent` (`-50` or `-65`).
   - **Aging feed (`age > maxStatusAgeMinutes / 2`):** Adds a `stalenessBufferMinutes = ceil((age - halfLimit) * 0.5)` feed-drift cushion and `-20` confidence.
4. **Total Delay, Margin & Scores:**
   - `totalDelay = reportedDelay + weatherDelayMinutes + stalenessBufferMinutes`
   - `effectiveRemainingBufferMinutes = scheduledGap - effectiveTransferMinutes - totalDelay`
   - Computes `confidencePercent` (`5–98`, starting at `95` for `LIVE` vs. `76` for `SAMPLE`/`SIMULATED`) and `riskScore` (`0–100`), returning structured `RiskFactor` badges consumed directly by `RiskSummaryCard`.

### 3.3 Live Railway Status, Fog Simulation & Pass Integrity
- **Train Provider (`SampleTrainStatusProvider.java`):** When `RAILWAY_STATUS_LIVE_URL` is configured (e.g., RailCore `https://ir.railcore.tech/v1/trains/{number}/live?date={date}`), sends both `X-RailCore-Key` and `X-API-Key` headers with IST date substitution; falls back seamlessly to `sample-data/trains.json` (`sourceType = "SAMPLE"`) on HTTP or parse failure.
- **Real Fog Simulation (`POST /api/simulation/fog`):** Mutates persisted journey state (`simulationEnabled`, `simulatedVisibilityMeters`, `simulatedDelayMinutes`) and runs the exact same `RiskAssessmentService` pipeline—preserving `simulation: true` in `JourneyUpdates`, `RiskResponse`, and any generated `LatePass`.
- **Tamper-Evident Passes (`PassService.java` & `PassSigner.java`):** Generates `LP-<16 hex chars>` IDs, computes length-prefixed `HmacSHA256` digests (`PASS_SIGNING_SECRET`, ephemeral 32-char fallback only in local dev), and verifies digests in constant time (`MessageDigest.isEqual`) while stripping all PII.
- **HTTP Hardening (`RateLimitFilter.java`, `SecurityHeadersFilter.java`):** Enforces a bounded LRU per-client fixed window (`60 req/min` default) on `POST /api/journeys`, `POST /api/passes`, `GET /api/passes/verify/*`, and `POST /api/simulation/fog`, alongside `X-Content-Type-Options`, `X-Frame-Options`, `Referrer-Policy`, `Permissions-Policy`, `Cache-Control: no-store`, and `Content-Security-Policy` headers.

---

## 4. Serverless Monitoring & AWS Deployment Topology (`apps/monitor-lambda/`, `infra/`)

```mermaid
flowchart LR
    EB[EventBridge Scheduler] --> L[monitor-lambda Python 3.12]
    L -->|POST /api/internal/monitor/run + X-Monitor-Secret| ECS[Spring Boot on ECS Fargate]
    L -. fallback when BACKEND_BASE_URL unset .-> DDB[(DynamoDB 4 Tables)]
    ECS --> DDB
    ECS --> SNS[Amazon SNS Alerts]
    L -. fallback .-> SNS
    CF[CloudFront + S3 OAC] --> WEB[apps/web Static Assets]
    CF -->|/api/* & /health| ALB[Application Load Balancer] --> ECS
```

- **Monitoring (`apps/monitor-lambda/handler.py`):** In `backend_trigger` mode, caches `MONITOR_TRIGGER_SECRET_ARN` from Secrets Manager in memory (`_SECRET_CACHE`) and invokes `POST /api/internal/monitor/run` over HTTPS (only allowing `http://localhost` / `http://127.0.0.1` locally). In `direct_dynamodb` fallback mode, paginates `LatePassJourneys` and deduplicates SNS notifications against `LatePassNotificationState`.
- **AWS CDK v2 (`infra/`):** Defines `LatePassDataStack-<env>` (4 DynamoDB tables + encryption) and `LatePassComputeStack-<env>` (VPC, ECS Fargate ALB with `DeploymentCircuitBreaker`, autoscaling, CloudFront + S3 OAC HTTPS origin, Secrets Manager, Lambda, EventBridge Scheduler, SNS, and CloudWatch alarms).
