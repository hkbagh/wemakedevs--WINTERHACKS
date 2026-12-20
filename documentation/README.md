# Documentation — Late Pass

Central directory for Late Pass documentation, organized using the **Diátaxis Framework** (*Tutorials*, *How-to Guides*, *Reference*, *Explanation*), alongside project specs, ADRs, and task tracking.

---

## Explanation *(Understanding the System)*

- [**How Late Pass Works**](./how-it-works.md) — **Full system walkthrough & implementation guide** covering frontend UX, hexagonal Spring Boot architecture, intelligent location search, OSRM rail corridor routing, multi-factor risk estimation, QR verification, and AWS monitoring.
- [System Architecture](./architecture.md) — High-level component diagram, repository module mapping, risk threshold overview, fog simulation, and security boundaries.
- [UI/UX Plan](./ui-ux-plan.md) — Verdict-first hierarchy, component roles (`LocationCombobox`, `RouteMapCard`, `RiskSummaryCard`), semantic tokens, and accessibility rules.
- [Project Proposal](./Late_Pass_Project_Plan_Proposal.md) — Original hackathon plan, problem statement, scope, and WOW demonstrations.

## Tutorials *(Learning-Oriented Quickstart)*

- [Tutorial: Run & Walk Through Late Pass Locally](./tutorial-local-walkthrough.md) — Step-by-step hands-on guide to configuring `.env`, launching local servers, checking a journey, triggering dense fog, and verifying a QR Late Pass.

## How-to Guides *(Task-Oriented Recipes)*

- [How-To: Configure External Providers, Corridors & Maps](./how-to-configure-providers.md) — Connect RailCore live status, Carto Voyager map tiles, custom OSRM endpoints, and extend `stations.json` / `rail-corridors.json`.
- [Testing & Demo Guide](./testing-and-demo.md) — Automated test commands (Java, React/Vite, Python) and stage demo script (`Sambalpur → Delhi → Jaipur`).
- [AWS Deployment Plan](./aws-deployment-plan.md) — Production AWS deployment runbook, environment matrix, IAM validation, verification, and rollback.
- [CI/CD Pipeline Plan](./cicd-pipeline-plan.md) — GitHub Actions CI gates, AWS OIDC setup, CDK deployment flow, and rollback steps.

## Reference *(Technical Specifications)*

- [API Contract](./api-contract.md) — REST endpoints, request/response DTO payloads, verification outcomes, and client-side QR/WhatsApp notes.
- [Reference: Multi-Factor Risk Engine & Route Geometry](./reference-risk-and-routing.md) — Exact equations, factor penalty tables, `confidencePercent` / `riskScore` formulas, and OSRM/Bezier geometry rules.
- [Data Model](./data-model.md) — DynamoDB table schemas (`Journeys`, `JourneyUpdates`, `LatePasses`, `NotificationState`) and HMAC-SHA256 canonical integrity verification.
- [Shared Fixtures](../packages/shared/fixtures/sambalpur-delhi-jaipur.json) — Shared demo JSON fixture (`Sambalpur → Delhi → Jaipur`).

---

## Specifications (`spec/`), Decisions (`decisions/`) & Tasks (`tasks/`)

- [Capability Map](./spec/capability-map.md) — Module decomposition and dependency build order.
- [Late Pass V1 Spec](./spec/SPEC-late-pass-v1.md) — Objectives, boundaries, success criteria, deferred V2 items, and open questions.
- [ADR-001: Layered Spring Boot + React Stack with Staged AWS Adoption](./decisions/ADR-001-tech-stack-and-aws-stages.md)
- [ADR-002: Multi-Factor Connection Risk Engine & Mandatory Data Attribution](./decisions/ADR-002-risk-engine-and-data-attribution.md)
- [Implementation Plan](./tasks/plan.md) — Day 1 / Day 2 phases and fallback priority order.
- [Task Checklist](./tasks/todo.md) — Discrete implementation checklist.
