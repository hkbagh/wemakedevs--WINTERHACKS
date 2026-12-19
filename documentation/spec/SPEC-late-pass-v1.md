# Spec: Late Pass — V1

**Status:** Draft (awaiting team/human confirmation of open questions before coding)  
**Source:** [Late_Pass_Project_Plan_Proposal.md](../Late_Pass_Project_Plan_Proposal.md)

## Objective

Help passengers travelling on 2-leg connecting train/bus journeys identify missed-connection risks early during fog or delays, review practical alternatives, generate a QR-verifiable **Late Pass** disruption report, and share updates via WhatsApp.

### Core Must-Have Capabilities (F01–F10)
- **F01:** Two-leg journey planner (`Origin → Transfer → Destination`, schedules, transfer buffer).
- **F02–F03:** Train status and Open-Meteo weather/visibility retrieval with explicit `source`, `sourceUpdatedAt`, and sample-data fallback.
- **F04–F05:** Rule-based connection risk engine and dashboard showing buffer math and status explanation.
- **F06:** Controlled **Fog Simulation** toggle feeding simulated inputs through the same backend risk engine.
- **F07:** Alternative train/bus schedule suggestions from prepared JSON datasets (without false seat-availability claims).
- **F08–F09:** Digital Late Pass generation (unguessable ID, canonical integrity hash, downloadable PDF) + public QR verification webpage.
- **F10:** WhatsApp Click-to-Chat pre-filled update with verification link.

## Proposed Tech Stack

- **Frontend (`apps/web`):** React, Vite, TypeScript/JavaScript, Tailwind CSS, Lucide React, QRCode library, jsPDF, Fetch/Axios.
- **Backend (`apps/api`):** Java 21, Spring Boot (Web, Validation, Springdoc OpenAPI), AWS SDK for Java, Maven, JUnit 5.
- **Cloud & Background Jobs (`apps/monitor-lambda`, `infra`):** Amazon DynamoDB, AWS Lambda, Amazon EventBridge Scheduler, Amazon SNS, IAM, CloudWatch.
- **External APIs:** Open-Meteo forecast API (`visibility`, `temperature_2m`, `relative_humidity_2m`), accessible railway API or clearly labelled demo JSON dataset.

## Commands (Planned — To Be Configured on Implementation)

*No build files exist yet. Exact commands will be finalized once `apps/web` and `apps/api` are bootstrapped.*
- Frontend dev/build/test: Vite/NPM scripts in `apps/web/`
- Backend build/test: Maven (`mvn test`, `mvn spring-boot:run`) in `apps/api/`

## Project Structure

- `documentation/` — Proposal, architecture, API contract, data model, specs, ADRs, testing & demo guide, tasks
- `apps/web/` — React + Vite frontend
- `apps/api/` — Spring Boot REST API (`controller`, `service`, `repository`, `dto`, `client`)
- `apps/monitor-lambda/` — Scheduled monitoring Lambda
- `packages/shared/` — Shared JSON fixtures and API contract types
- `infra/` — AWS IaC definitions
- `scripts/` — Setup, seed, and demo scripts

## Testing Strategy

1. **Risk Engine Unit Tests (JUnit 5):** Cover `Safe`, `Warning`, `High Risk`, `Missed`, `Unknown` (missing/stale data), and fog simulation recalculation.
2. **QR Verification Tests:** Verify valid pass, unknown ID (`Invalid`), tampered fields (`Integrity check failed`), simulation badge, and absence of PII in public payload.
3. **Notification Tests:** Verify alert on `Safe → High Risk`, suppression of duplicate alerts for unchanged state, recovery handling, and non-corrupting SNS failure handling.
4. **End-to-End Mobile QR Demo Check:** Confirm deployed public HTTPS verification URL opens cleanly when scanned from a separate mobile phone.

## Boundaries

- **Always:**
  - Validate all API inputs on the backend.
  - Display `source`, `sourceUpdatedAt`, `generatedAt`, and `simulation` status prominently.
  - Route fog simulation through the backend risk engine.
  - Clearly label reports as **Late Pass-generated** (never as official Indian Railways/IRCTC/college/employer certificates).
- **Ask First:**
  - Changing the core backend stack (e.g., Java/Spring Boot vs Node/FastAPI) or primary DB (DynamoDB vs PostgreSQL).
  - Adding paid/rate-limited third-party railway APIs or committing infrastructure stacks.
- **Never:**
  - Commit API keys, AWS credentials, or signing secrets to git or frontend bundles.
  - Expose passenger phone numbers/emails on `/verify/{passId}`.
  - Claim confirmed seat availability or automatic WhatsApp message delivery when using sample schedules / Click-to-Chat.

## Success Criteria

- Two-leg journey (`Sambalpur → Delhi → Jaipur` demo) runs end-to-end from journey creation through `Safe` → Fog Simulation ON → `High Risk` + alternatives → Late Pass PDF/QR → real phone QR scan verification → WhatsApp pre-filled link.
- Public verification endpoint distinguishes valid, invalid, tampered, simulated, and third-party sourced records.

## Out of Scope (Deferred to V2+)

- Official IRCTC / NTES railway certifications or live confirmed seat booking (requires formal authorization/partner APIs).
- ML-based delay prediction models.
- Complex multi-city / >2-leg route optimization.
- Full user account/authentication system (guest flow is sufficient for hackathon MVP).

## Open Questions

1. Confirm backend stack (`Java 21 + Spring Boot` per proposal vs Node.js/FastAPI) and frontend language (`TypeScript` vs `JavaScript`).
2. Confirm persistence for Day 1 (`in-memory / local JSON / H2 / PostgreSQL` vs direct `Amazon DynamoDB`).
3. Confirm hosting targets for public HTTPS demo access (`Vercel` for `apps/web`, `Render/Railway` or AWS for `apps/api`) so phone QR scanning works live on stage.
