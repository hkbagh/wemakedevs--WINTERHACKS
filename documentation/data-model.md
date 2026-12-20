# Data Model — Late Pass

**Status:** Implemented (V1 — `memory` & `dynamodb` adapters)  
**Primary Target:** Amazon DynamoDB (environment-scoped tables `LatePass*-<env>` in AWS CDK; `LatePass*` defaults in local dev)

## 1. Tables

### 1.1 `Journeys`
Stores passenger-defined 2-leg journeys and current risk summary.

| Attribute | Key / Type | Description |
|---|---|---|
| `journeyId` | **Partition Key** (`String`) | Unique journey identifier (e.g., `J-1001` or UUID) |
| `passengerRef` | `String` (optional) | Optional account/session reference (omit from public responses) |
| `origin` | `String` | Starting city/station (e.g., `Sambalpur`) |
| `transferStation` | `String` | Intermediate connection point (e.g., `New Delhi`) |
| `destination` | `String` | Final destination (e.g., `Jaipur`) |
| `firstService` | `Map` | `{ type, number, name, scheduledArrival }` |
| `connectingService` | `Map` | `{ type, number, name, scheduledDeparture }` |
| `transferTimeMinutes` | `Number` | Estimated platform/station transfer time |
| `currentRiskStatus` | `String` | `SAFE \| WARNING \| HIGH_RISK \| MISSED \| UNKNOWN` |
| `simulationEnabled` | `Boolean` | Whether fog simulation is currently active for this journey |
| `createdAt` | `String` | ISO-8601 timestamp |
| `updatedAt` | `String` | ISO-8601 timestamp |

---

### 1.2 `JourneyUpdates`
Append-only log of status evaluations, weather readings, and risk transitions.

| Attribute | Key / Type | Description |
|---|---|---|
| `journeyId` | **Partition Key** (`String`) | Reference to `Journeys.journeyId` |
| `updateTimestamp` | **Sort Key** (`String`) | ISO-8601 timestamp for chronological queries |
| `expectedArrival` | `String` | Estimated arrival timestamp of first service |
| `reportedDelayMinutes` | `Number` | Total clamped/estimated delay or reported delay in minutes |
| `visibilityMeters` | `Number` (nullable) | Visibility at transfer hub (`m`) |
| `temperatureC` | `Number` (nullable) | Temperature (`°C`) at transfer hub |
| `relativeHumidityPct` | `Number` (nullable) | Relative humidity (`%`) at transfer hub |
| `weatherSource` | `String` | Weather forecast attribution (e.g., `Open-Meteo forecast API`) |
| `trainSource` | `String` | Railway/scenario data source name |
| `dataFreshness` | `String` | `FRESH \| AGING \| STALE \| MISSING` |
| `riskStatus` | `String` | `SAFE \| WARNING \| HIGH_RISK \| MISSED \| UNKNOWN` |
| `remainingBufferMinutes` | `Number` | Calculated buffer at time of evaluation |
| `simulation` | `Boolean` | `true` if generated under fog simulation |

---

### 1.3 `LatePasses`
Immutable snapshot records used for QR verification and PDF/WhatsApp sharing.

| Attribute | Key / Type | Description |
|---|---|---|
| `passId` | **Partition Key** (`String`) | Cryptographically random, unguessable pass ID (e.g., `LP-<random>`) |
| `journeyId` | `String` | Associated journey ID |
| `origin` | `String` | Journey starting point |
| `transferStation` | `String` | Transfer/disruption hub |
| `destination` | `String` | Journey destination |
| `serviceNumber` | `String` | First leg train/bus number |
| `station` | `String` | Transfer/disruption station |
| `reportedDelayMinutes` | `Number` | Delay captured when pass was generated |
| `reportedReason` | `String` | e.g., `Fog` (if supplied) |
| `source` | `String` | Underlying data source label |
| `sourceType` | `String` | `LIVE \| SAMPLE \| SIMULATED` |
| `sourceUpdatedAt` | `String` | Timestamp of the source observation/dataset |
| `generatedAt` | `String` | Timestamp when Late Pass was issued |
| `simulation` | `Boolean` | `true` if generated from simulated scenario |
| `riskStatus` | `String` | `SAFE \| WARNING \| HIGH_RISK \| MISSED \| UNKNOWN` |
| `integrityHash` | `String` | HMAC-SHA256 hex digest of length-prefixed canonical pass fields (`PassSigner.java`) |

> **Privacy rule:** Never store or return private passenger phone numbers, emails, or personal identifiers inside public verification payloads (`GET /api/passes/verify/{passId}`).

---

### 1.4 `NotificationState`
Prevents duplicate alerts across scheduled EventBridge/Lambda checks.

| Attribute | Key / Type | Description |
|---|---|---|
| `journeyId` | **Partition Key** (`String`) | Associated journey ID |
| `lastNotifiedRiskStatus` | `String` | Last status that triggered an alert |
| `lastNotificationTime` | `String` | ISO-8601 timestamp of last delivery attempt |
| `notificationChannel` | `String` | e.g., `SNS_EMAIL`, `SNS_SMS`, `IN_APP` |
| `notificationResult` | `String` | `SENT \| FAILED \| SKIPPED` (+ diagnostic summary without secrets) |

---

## 2. Canonical Integrity Hashing (Late Pass Verification)

To detect tampering or mismatched records:
1. Build a deterministic length-prefixed canonical string from immutable pass fields (`passId`, `journeyId`, `origin`, `transferStation`, `destination`, `serviceNumber`, `station`, `reportedDelayMinutes`, `reportedReason`, `source`, `sourceType`, `sourceUpdatedAt`, `generatedAt`, `simulation`, `riskStatus`).
2. Compute `HmacSHA256` on the backend using `PASS_SIGNING_SECRET` (`>= 32` chars in `aws` profile) and store as `integrityHash`.
3. Never expose signing secrets to the frontend or embed private keys in QR codes.
4. During verification, recompute the HMAC and compare in constant time (`MessageDigest.isEqual`) before returning `VERIFIED_BY_LATE_PASS`.
