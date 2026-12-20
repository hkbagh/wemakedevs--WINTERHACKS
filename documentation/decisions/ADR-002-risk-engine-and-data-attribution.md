# ADR-002: Multi-Factor Deterministic Connection Risk Engine, Corridor Geometry & Data Attribution

## Status
Accepted (Evolved to Multi-Factor Risk Engine + OSRM Corridor Routing)

## Date
2026-12-20

## Context
Passengers rely on Late Pass to judge whether they will catch a connecting train or bus during fog disruptions. Two critical risks exist for a hackathon prototype:
1. Live Indian railway status APIs may have rate limits, missing fields, stale updates, or paid-tier restrictions, and Open-Meteo provides model/forecast visibility rather than platform-level sensor measurements.
2. A scannable "Late Pass" could be misinterpreted by judges or end users as an officially certified Indian Railways/IRCTC document, or a fog simulation toggle could appear fake if implemented purely as a frontend color swap.

## Decision
1. **Deterministic Multi-Factor Engine:** Compute `effectiveTransferMinutes` (inter-modal transfer friction, late-night penalty, 3 min boarding cutoff), `weatherDelayMinutes` (visibility tiers `<100m`/`<500m`/`<1000m`, missing-weather safety buffer, radiation fog conditions, severe WMO storm codes), `stalenessBufferMinutes` (aging feed drift), `confidencePercent`, `riskScore`, and structured `factors[]` explicitly in `RiskEngine.java` (while preserving the 6-arg `RiskInput` constructor for baseline compatibility).
2. **Explicit Staleness & Fallback Rules:** Never assume missing or stale train updates are "on time" and never assume missing weather telemetry is clear sky; return `Unknown` (`MISSING` / `STALE`) on unavailable/stale train feeds and switch transparently to clearly labelled sample datasets when external providers fail.
3. **Corridor-Accurate Route Rendering (`OsrmRouteGeometryProvider`):** Render multi-vertex corridor routes via OSRM + curated railway junction waypoints (`rail-corridors.json`) with quadratic Bezier fallback (`CURATED_RAIL_CORRIDOR` / `GEODESIC_INTERPOLATED`) rather than misleading 2-point straight lines.
4. **Mandatory Attribution Metadata:** Every external reading and Late Pass record must include `source`, `sourceUpdatedAt`, `generatedAt` (where applicable), and `simulation` (`true`/`false`), plus explicit non-official disclaimer copy.
5. **Canonical Integrity Hash:** Store an `HmacSHA256` digest (`PassSigner`) of length-prefixed canonical pass fields alongside every `LatePasses` record and verify it in constant time on `GET /api/passes/verify/{passId}`.
6. **Real Simulation Path:** Toggling Fog Simulation updates the persisted journey inputs fed into `RiskAssessmentService` rather than altering frontend colors independently.

## Alternatives Considered

### ML Delay Prediction Model
- **Pros:** Potentially richer forecasting over historical winter datasets.
- **Cons:** High data acquisition/training overhead, opaque reasoning, unnecessary for transparent connection-buffer math in a 48-hour hackathon.
- **Rejected:** Transparent rule-based buffer calculation directly solves the user problem and is easily testable.

### Frontend-Only Fog Simulation Toggle
- **Pros:** Trivial to implement in minutes.
- **Cons:** Fails auditability, breaks QR verification consistency (pass stored in DB wouldn't reflect simulated delay), and undermines technical credibility.
- **Rejected:** Simulation must execute end-to-end through the backend risk engine and persist accurate `simulation: true` flags.

## Consequences
- **Positive:** Judges can inspect exact buffer arithmetic and verify passes live on their phones with honest provenance labels.
- **Positive:** Zero risk of misrepresenting forecast/demo data as official railway certification.
- **Trade-off:** Requires strict discipline so every API response DTO includes attribution fields from day one.
