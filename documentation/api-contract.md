# API Contract — Late Pass

**Status:** Implemented (V1, aligned with `backend/` controllers & DTOs)  
**Base Path:** `/api`

## 1. Conventions

- **Content-Type:** `application/json`
- **Timestamps:** ISO-8601 with timezone offset (e.g., `2026-12-20T09:30:00+05:30`)
- **Attribution Fields:** Endpoints returning travel, weather, risk, or pass data must include:
  - `source` (e.g., `"Open-Meteo"`, `"Demo railway dataset"`, `"RailRadar"`)
  - `sourceUpdatedAt` (ISO-8601 timestamp or `null` when unavailable)
  - `simulation` (`boolean`)
- **Error Format (proposed standard):**
  ```json
  {
    "timestamp": "2026-12-20T09:35:00+05:30",
    "status": 400,
    "error": "VALIDATION_ERROR",
    "message": "Transfer time must be non-negative",
    "details": []
  }
  ```

---

## 2. Endpoints

### 2.0 Service Health

| Method | Path | Purpose | Status Codes |
|---|---|---|---|
| `GET` | `/health` (alias: `/api/health`) | Report service liveness, uptime, and component checks | `200` (`UP`/`DEGRADED`), `503` (`DOWN`) |

#### `GET /health` — Response Payload Example
```json
{
  "status": "UP",
  "service": "backend",
  "timestamp": "2026-12-20T03:00:00+05:30",
  "uptimeSeconds": 42,
  "checks": {
    "application": {
      "status": "UP",
      "details": {
        "javaVersion": "21.0.12.1"
      }
    }
  }
}
```

### 2.1 Journeys

| Method | Path | Purpose | Rate Limit / Auth |
|---|---|---|---|
| `POST` | `/api/journeys` | Create a 2-leg connecting journey | Guest-capable (validated, rate-limited) |
| `GET` | `/api/journeys/{id}` | Retrieve journey details and latest computed state | Public/session-scoped by ID |
| `GET` | `/api/journeys/{id}/risk` | Calculate current connection risk (supports simulation state) | Standard |
| `GET` | `/api/journeys/{id}/alternatives` | Retrieve next suitable train/bus alternatives from transfer station | Standard |
| `GET` | `/api/journeys/{id}/history` | Retrieve timestamped journey status & risk check history | Standard |

#### `POST /api/journeys` — Request Fields
- `origin`: string (e.g., `"Sambalpur"`)
- `transferStation`: string (e.g., `"New Delhi"`)
- `destination`: string (e.g., `"Jaipur"`)
- `firstLeg`: `{ serviceType: "TRAIN" | "BUS", serviceNumber: string, scheduledArrival: string }`
- `connectingLeg`: `{ serviceType: "TRAIN" | "BUS", serviceNumber?: string, scheduledDeparture: string }`
- `transferTimeMinutes`: integer (`>= 0`)

#### `GET /api/journeys/{id}/risk` — Key Response Fields
- `journeyId`, `status` (`SAFE` | `WARNING` | `HIGH_RISK` | `MISSED` | `UNKNOWN`)
- `usableBufferMinutes`, `expectedDelayMinutes`, `remainingBufferMinutes`
- `effectiveTransferMinutes`, `weatherDelayMinutes`, `stalenessBufferMinutes`, `effectiveRemainingBufferMinutes`
- `confidencePercent` (`0–100`), `riskScore` (`0–100`)
- `factors[]`: `{ name, impactMinutes, severity, detail }`
- `scheduledArrival`, `expectedArrival`, `connectingDeparture`, `transferTimeMinutes`
- `explanation`: human-readable calculation summary
- `dataFreshness`: `"FRESH"` | `"AGING"` | `"STALE"` | `"MISSING"`
- `source`, `sourceUpdatedAt`, `simulation`, `train`, `weather`

#### `GET /api/journeys/{id}/risk` — Example Multi-Factor Payload
```json
{
  "journeyId": "J-56175b4b",
  "status": "HIGH_RISK",
  "usableBufferMinutes": 25,
  "expectedDelayMinutes": 10,
  "remainingBufferMinutes": 15,
  "effectiveTransferMinutes": 23,
  "weatherDelayMinutes": 0,
  "stalenessBufferMinutes": 0,
  "effectiveRemainingBufferMinutes": 7,
  "confidencePercent": 95,
  "riskScore": 68,
  "factors": [
    {
      "name": "Reported delay",
      "impactMinutes": 10,
      "severity": "MEDIUM",
      "detail": "Current arriving delay of 10 min."
    },
    {
      "name": "Inter-modal transfer",
      "impactMinutes": 5,
      "severity": "MEDIUM",
      "detail": "TRAIN → BUS hub transfer requires station exit & re-boarding (+5 min)."
    },
    {
      "name": "Boarding cutoff",
      "impactMinutes": 3,
      "severity": "LOW",
      "detail": "Minimum 3 min platform/gate boarding cutoff before departure."
    }
  ],
  "dataFreshness": "FRESH",
  "simulation": false
}
```

#### `GET /api/journeys/{id}/alternatives` — Key Response Fields
- `journeyId`, `transferStation`, `source`, `sourceUpdatedAt`, `simulation`
- `alternatives[]`: `{ serviceNumber, serviceName, transportType, departureTime, estimatedArrival, waitingMinutes, availabilityNote }`
  - *Constraint:* Must not claim confirmed seat availability unless supplied by a live booking provider.

---

### 2.2 External Data Proxies (with Sample Fallback)

| Method | Path | Purpose |
|---|---|---|
| `GET` | `/api/trains/{number}/status` | Retrieve train delay, status, `source` (`RailCore Live API` when configured or `Demo railway dataset`), `sourceType` (`LIVE`\|`SAMPLE`), `sourceUpdatedAt`, `simulation` |
| `GET` | `/api/weather` | Query Open-Meteo (`latitude`, `longitude`) for `visibility`, `temperature_2m`, `relative_humidity_2m`, forecast timestamp, and model/forecast attribution |
| `GET` | `/api/locations/search` | Search Indian railway hubs (code, name, alias, fuzzy typo match) + Open-Meteo geocoding fallback (`q`, `limit`) |
| `GET` | `/api/locations/route` | Resolve `origin`, `transfer`, `destination` coordinates (accepts optional `firstMode` & `connectingMode`), corridor distances (`firstLegDistanceKm`, `connectingLegDistanceKm`, `totalDistanceKm`), multi-vertex geometries (`firstLegPath`, `connectingLegPath`), intermediate `waypoints`, and `geometrySource` (`OSRM_RAIL_CORRIDOR`, `OSRM_CORRIDOR`, `CURATED_RAIL_CORRIDOR`, `GEODESIC_INTERPOLATED`, `UNRESOLVED`) |

---

### 2.3 Simulation Controls

| Method | Path | Purpose |
|---|---|---|
| `POST` | `/api/simulation/fog` | Enable or disable controlled heavy-fog simulation scenario (rate-limited) |

#### `POST /api/simulation/fog` — Request Body
```json
{
  "journeyId": "J-1001",
  "enabled": true,
  "visibilityMeters": 45,
  "simulatedDelayMinutes": 75
}
```
*Note: `visibilityMeters` and `simulatedDelayMinutes` may default to server-configured demo presets when omitted.*

---

### 2.4 Late Pass Generation & Public Verification

| Method | Path | Purpose | Security Requirement |
|---|---|---|---|
| `POST` | `/api/passes` | Generate and persist a Late Pass record with unguessable ID & integrity hash | Rate-limited |
| `GET` | `/api/passes/verify/{passId}` | Publicly retrieve and verify a Late Pass record against stored integrity hash/signature | Rate-limited; **no private PII** |

#### `POST /api/passes` — Stored & Returned Pass Payload Example
```json
{
  "passId": "LP-8f3a91c2",
  "journeyId": "J-1001",
  "serviceNumber": "12014",
  "station": "New Delhi",
  "reportedDelayMinutes": 75,
  "reportedReason": "Fog",
  "source": "Demo railway dataset",
  "sourceUpdatedAt": "2026-12-20T09:30:00+05:30",
  "generatedAt": "2026-12-20T09:35:00+05:30",
  "simulation": true,
  "verificationStatus": "RECORD_STORED"
}
```

#### `GET /api/passes/verify/{passId}` — Verification Outcomes
- `VERIFIED_BY_LATE_PASS`: Record exists and SHA-256 canonical integrity check passes (plus clear badge if `simulation: true` or third-party source).
- `INVALID`: `passId` does not exist.
- `INTEGRITY_CHECK_FAILED`: Stored/submitted details do not match recorded integrity hash or signature.
- `SOURCE_UNAVAILABLE`: External provider source cannot currently be re-confirmed.
- **Scope Disclaimer:** Response and UI must explicitly indicate that verification confirms the **Late Pass application record**, not an official railway authority certificate.

### 2.5 Internal Scheduled Monitoring (EventBridge / Lambda Trigger)

| Method | Path | Purpose | Security Requirement |
|---|---|---|---|
| `POST` | `/api/internal/monitor/run` | Re-evaluate stored journeys and send SNS transition alerts | Requires `X-Monitor-Secret` header matching `MONITOR_TRIGGER_SECRET` (fail-closed in AWS mode) |

---

## 3. Client-Side Integrations (No Backend Endpoint Required)

- **QR Code Generation:** Generated client-side encoding `<PUBLIC_WEB_ORIGIN>/verify/<passId>`.
- **WhatsApp Click-to-Chat:**
  ```javascript
  const message = `My journey is delayed. View my Late Pass: ${passUrl}`;
  const whatsappUrl = `https://wa.me/?text=${encodeURIComponent(message)}`;
  window.open(whatsappUrl, "_blank");
  ```
  User reviews and sends manually; UI must not claim automatic message delivery.
