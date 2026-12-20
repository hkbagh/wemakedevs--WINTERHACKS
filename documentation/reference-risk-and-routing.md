# Reference: Multi-Factor Risk Engine & Route Geometry

**Document Type:** Reference (Diátaxis)  
**Target Audience:** Backend/frontend engineers and system auditors  
**Source Files:** [RiskEngine.java](file:///d:/Projects/wemakedevs-%20WINTERHACKS/backend/src/main/java/com/team_monk/backend/domain/risk/RiskEngine.java), [RiskAssessmentService.java](file:///d:/Projects/wemakedevs-%20WINTERHACKS/backend/src/main/java/com/team_monk/backend/service/RiskAssessmentService.java), [OsrmRouteGeometryProvider.java](file:///d:/Projects/wemakedevs-%20WINTERHACKS/backend/src/main/java/com/team_monk/backend/adapter/external/OsrmRouteGeometryProvider.java), [LocationSearchService.java](file:///d:/Projects/wemakedevs-%20WINTERHACKS/backend/src/main/java/com/team_monk/backend/service/LocationSearchService.java)  
**Last Updated:** 2026-12-20

---

## 1. Multi-Factor `RiskEngine` Specification

### 1.1 Base Formulas
Let:
- `scheduledGap = Duration.between(scheduledArrival, connectingDeparture).toMinutes()`
- `usableBufferMinutes = scheduledGap - transferMinutes`
- `reportedDelay = max(0, expectedDelayMinutes)` *(early arrivals are clamped to `0`)*

When `multiFactorEnabled == true` (always used by `RiskAssessmentService`):

```text
effectiveTransferMinutes       = transferMinutes + intermodalPenalty + overnightPenalty + boardingCutoff
totalEstimatedDelay            = reportedDelay + weatherDelayMinutes + stalenessBufferMinutes
expectedArrival                = scheduledArrival + totalEstimatedDelay
remainingBufferMinutes         = usableBufferMinutes - reportedDelay
effectiveRemainingBufferMinutes= scheduledGap - effectiveTransferMinutes - totalEstimatedDelay
```

### 1.2 Factor Penalties (`factors[]`)

| Factor Name | Condition | Penalty (`impactMinutes`) | Severity |
|---|---|---|---|
| **Missing train status** | `expectedDelayMinutes == null` or `dataUpdatedAt == null` | `0` (forces `UNKNOWN`) | `HIGH` |
| **Stale train feed** | `ageMinutes > maxStatusAgeMinutes` (`30` default) | `0` (forces `UNKNOWN`) | `HIGH` |
| **Aging feed drift** | `maxStatusAgeMinutes / 2 < ageMinutes <= maxStatusAgeMinutes` | `max(1, ceil((ageMinutes - maxAge/2) * 0.5))` | `MEDIUM` |
| **Reported delay** / **Simulated fog delay** | `reportedDelay > 0` | `reportedDelay` | `HIGH` (`>= 30m`) / `MEDIUM` (`< 30m`) |
| **Reported delay** | `expectedDelayMinutes <= 0` | `0` | `LOW` |
| **Inter-modal transfer** | `firstLegType != connectingLegType` (e.g., `TRAIN → BUS`) | `+3` (`transferMinutes >= 30`) or `+5` (`< 30`) | `MEDIUM` |
| **Late-night transfer** | `scheduledArrival` hour `>= 23` or `< 5` | `+5` | `MEDIUM` |
| **Boarding cutoff** | Always applied in multi-factor mode | `+3` | `LOW` |
| **Weather unavailable** | `!weatherAvailable` | `+5` (`+10` weather hazard score) | `MEDIUM` |
| **Dense fog hazard** | `visibilityMeters < 100` | `+15` live / `+4` simulated (`+18` hazard) | `HIGH` |
| **Moderate fog** | `100 <= visibilityMeters < 500` | `+8` live / `+2` simulated (`+10` hazard) | `MEDIUM` |
| **Haze / low visibility** | `500 <= visibilityMeters < 1000` (live only) | `+3` (`+5` hazard) | `LOW` |
| **Fog formation conditions** | `(vis == null || vis >= 500)` and (`weatherCode` in `{45, 48}` or `RH >= 90% && T <= 12.0°C`) | `+4` (`+6` hazard) | `MEDIUM` |
| **Severe weather alert** | `weatherCode` in `{63, 65, 81, 82, 95, 96, 99}` | `+6` (`+8` hazard) | `HIGH` |

### 1.3 Status Classification Precedence
1. Missing train telemetry → `UNKNOWN` (`DataFreshness.MISSING`)
2. Stale train telemetry (`ageMinutes > maxStatusAgeMinutes`) → `UNKNOWN` (`DataFreshness.STALE`)
3. `expectedArrival.isAfter(connectingDeparture)` **or** `scheduledArrival.plusMinutes(reportedDelay).isAfter(connectingDeparture)` → `MISSED`
4. `effectiveRemainingBufferMinutes >= safeMinutes` (`30` default) → `SAFE`
5. `effectiveRemainingBufferMinutes >= warningMinutes` (`10` default) → `WARNING`
6. Otherwise → `HIGH_RISK`

### 1.4 Confidence (`confidencePercent`) & Risk Index (`riskScore`)

**Confidence (`clamped to 5..98`):**
- Base: `95` when `sourceType == "LIVE"`, else `76`
- Freshness adjustment: `AGING` (`-20`), `STALE` (`-50`), `MISSING` (`-65`)
- Weather uncertainty: `-15` when `!weatherAvailable`; `-10` when `visibilityMeters < 500`

**Risk Index (`clamped to 0..100`):**
- On `MISSING`: `55 + weatherHazard + (extraTransfer > 0 ? 10 : 0)`
- On `STALE`: `50 + weatherHazard + (extraTransfer > 0 ? 10 : 0)`
- On evaluated runs (`marginScore + weatherHazard + freshnessPenalty + sourcePenalty`):
  - `effectiveRemaining >= 45`: `marginScore = 5`
  - `>= 30`: `18` | `>= 10`: `45` | `>= 0`: `68` | `< 0`: `min(82, 72 + abs(effectiveRemaining) / 3)`
  - `freshness == AGING`: `+10`
  - `sourceType != "LIVE"`: `+4`

---

## 2. Location Search & Route Geometry Reference

### 2.1 Location Search Ranking (`JsonStationDirectory` + `OpenMeteoGeocodingProvider`)
- **Local Directory (`sample-data/stations.json`):** Exact code (`100`) > exact name (`95`) > exact alias (`92`) > prefix (`80`/`75`) > substring (`60`/`55`) > Levenshtein distance `<= 2` on queries `>= 4` chars (`40`).
- **Open-Meteo Geocoding:** Triggered when `query.length >= 3` and local results `< min(limit, 5)`. Restricted to `countryCode=IN`, cached up to `500` entries (LRU), timeout `4000 ms`.
- **Route Endpoint Resolution (`resolvePoint`):** Exact `JsonStationDirectory.find(label)` match (`STATION_DIRECTORY`) → fallback `geocoder.search(label, 1)` (`OPEN_METEO_GEOCODING`) → unresolved (`UNRESOLVED`).

### 2.2 Route Geometry Sources (`geometrySource`)

| `geometrySource` Value | How Path Was Built |
|---|---|
| `OSRM_RAIL_CORRIDOR` | Live OSRM GeoJSON polyline snapped through curated `rail-corridors.json` junction anchors |
| `OSRM_CORRIDOR` | Live OSRM GeoJSON polyline between `origin`/`transfer`/`destination` (no curated intermediate anchors) |
| `CURATED_RAIL_CORRIDOR` | Multi-step quadratic Bezier interpolation (`6` steps/segment, `0.03` curve offset) through `rail-corridors.json` waypoints when OSRM is unavailable |
| `GEODESIC_INTERPOLATED` | Multi-step quadratic Bezier curve (`14` steps, `0.08` curve offset) when OSRM and curated waypoints are both unavailable |
| `UNRESOLVED` | One or both endpoints could not be geocoded |

- **Cache & Timeout:** `OsrmRouteGeometryProvider` caches up to `300` leg geometries (LRU, keyed to 4 decimal places + transport mode) with a `3500 ms` HTTP connect/read timeout.
- **Distance Calculation:** Uses OSRM reported road/corridor distance (`km`, rounded to 1 decimal place) when available, otherwise cumulative Haversine segment distance along the multi-vertex path.
