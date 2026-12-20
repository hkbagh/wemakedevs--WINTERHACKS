# Capability Map — Late Pass (V1)

Module decomposition and build architecture for Late Pass.

| Module ID | Responsibility | Depends On | Priority |
|---|---|---|---|
| `journey-core` | Create and retrieve 2-leg journeys (`Origin → Transfer → Destination`), manage transfer times, and record status history | — | Must (F01, F13) |
| `data-providers` | Fetch Open-Meteo weather/visibility & India geocoding, fetch RailCore railway running status or clearly labelled sample dataset fallback, serve alternative schedules | — | Must (F02, F03, F07) |
| `location-routing` | Provide ranked station/city autocomplete (`JsonStationDirectory`, `OpenMeteoGeocodingProvider`) and multi-vertex corridor geometries (`OsrmRouteGeometryProvider` + `rail-corridors.json`) | `data-providers` | Must (F01, F03) |
| `risk-engine` | Compute `effectiveTransferMinutes`, `weatherDelayMinutes`, `stalenessBufferMinutes`, `effectiveRemainingBufferMinutes`, `confidencePercent`, `riskScore`, and structured `factors[]`, enforcing `UNKNOWN` on missing/stale data | `journey-core`, `data-providers` | Must (F04, F06, F14) |
| `late-pass-verification` | Generate unguessable `LP-*` IDs, compute HMAC-SHA256 canonical integrity digests (`PassSigner`), persist immutable Late Pass records, verify passes publicly without PII | `journey-core`, `risk-engine` | Must (F08, F09) |
| `web-client` | React 19 + shadcn/ui + Leaflet planner (`LocationCombobox`), verdict-first dashboard (`RiskSummaryCard`, `ConnectionTimeline`, `RouteMapCard`), fog presets, PDF/QR modal, `/verify/:passId` page, WhatsApp Click-to-Chat | `journey-core`, `location-routing`, `risk-engine`, `late-pass-verification` | Must (F05–F10) |
| `scheduled-monitoring` | EventBridge Scheduler + Python Lambda periodic risk checks + SNS state-transition notifications (`NotificationState` deduplication) | `journey-core`, `data-providers`, `risk-engine` | Should (F11, F12) |

**Dependency Flow:**
`journey-core`, `data-providers` → `location-routing`, `risk-engine` → `late-pass-verification` → `web-client` → `scheduled-monitoring`
