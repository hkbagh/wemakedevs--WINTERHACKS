# ADR-002: Rule-Based Connection Risk Engine & Mandatory Data Attribution

## Status
Proposed

## Date
2026-12-20

## Context
Passengers rely on Late Pass to judge whether they will catch a connecting train or bus during fog disruptions. Two critical risks exist for a hackathon prototype:
1. Live Indian railway status APIs may have rate limits, missing fields, stale updates, or paid-tier restrictions, and Open-Meteo provides model/forecast visibility rather than platform-level sensor measurements.
2. A scannable "Late Pass" could be misinterpreted by judges or end users as an officially certified Indian Railways/IRCTC document, or a fog simulation toggle could appear fake if implemented purely as a frontend color swap.

## Decision
1. **Deterministic Rule-Based Engine:** Compute `Usable Buffer` and `Remaining Buffer` explicitly in the backend using scheduled arrival, expected arrival, connecting departure, and passenger transfer time, mapped to configurable thresholds (`Safe`, `Warning`, `High Risk`, `Missed`, `Unknown`).
2. **Explicit Staleness & Fallback Rules:** Never assume missing or stale train updates are "on time"; return `Unknown` or uncertainty warnings when freshness thresholds are exceeded, and switch transparently to clearly labelled sample datasets when external providers fail.
3. **Mandatory Attribution Metadata:** Every external reading and Late Pass record must include `source`, `sourceUpdatedAt`, `generatedAt` (where applicable), and `simulation` (`true`/`false`), plus explicit non-official disclaimer copy.
4. **Canonical Integrity Hash:** Store a SHA-256 hash of canonical pass fields alongside every `LatePasses` record (and verify it on `GET /api/passes/verify/{passId}`).
5. **Real Simulation Path:** Toggling Fog Simulation updates the inputs fed into the backend risk engine rather than altering frontend state independently.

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
