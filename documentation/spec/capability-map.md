# Capability Map — Late Pass (V1)

Module decomposition and build order derived from [Late_Pass_Project_Plan_Proposal.md](../Late_Pass_Project_Plan_Proposal.md).

| Module ID | Responsibility | Depends On | Priority |
|---|---|---|---|
| `journey-core` | Create and retrieve 2-leg journeys (`Origin → Transfer → Destination`), manage transfer times, and record status history | — | Must (F01, F13) |
| `data-providers` | Fetch Open-Meteo weather/visibility, fetch railway running status or clearly labelled sample dataset fallback, serve sample alternative schedules | — | Must (F02, F03, F07) |
| `risk-engine` | Compute usable/remaining connection buffer, classify `Safe`/`Warning`/`High Risk`/`Missed`/`Unknown`, enforce staleness rules, apply fog simulation inputs | `journey-core`, `data-providers` | Must (F04, F06, F14) |
| `late-pass-verification` | Generate unguessable pass IDs, compute SHA-256 canonical integrity hash, persist immutable Late Pass records, verify passes safely without PII | `journey-core`, `risk-engine` | Must (F08, F09) |
| `web-client` | React + Vite planner, risk dashboard, fog simulation toggle, alternative options view, PDF/QR renderer, `/verify/:passId` page, WhatsApp Click-to-Chat | `journey-core`, `risk-engine`, `late-pass-verification` | Must (F05, F06, F07, F08, F09, F10) |
| `scheduled-monitoring` | EventBridge Scheduler + Lambda periodic risk checks + SNS state-transition notifications (`NotificationState` deduplication) | `journey-core`, `data-providers`, `risk-engine` | Should (F11, F12) |

**Build Order:**
`journey-core`, `data-providers` → `risk-engine` → `late-pass-verification` → `web-client` → `scheduled-monitoring`
