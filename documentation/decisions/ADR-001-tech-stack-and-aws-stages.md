# ADR-001: Layered Spring Boot + React Stack with Staged AWS Adoption

## Status
Proposed

## Date
2026-12-20

## Context
Late Pass is a 1.5–2 day hackathon prototype requiring:
- An interactive web UI with live risk indicators, fog simulation animation/toggle, downloadable PDFs, QR rendering, and a public mobile-friendly verification page.
- A reliable REST API implementing deterministic risk rules, input validation, data-source fallback, and integrity-checked pass persistence.
- Background scheduled monitoring and alerts via AWS services without duplicating core business logic or burning early hackathon hours on cloud plumbing.

## Decision
1. Use **React + Vite + Tailwind CSS** in `apps/web` for fast UI iteration, browser-side QR (`qrcode`) and PDF (`jsPDF`) generation, and clean static/Vercel hosting.
2. Use **Java 21 + Spring Boot** in `backend/` with a hexagonal/layered structure (`domain`, `port`, `service`, `adapter`, `controller`) for user-facing REST endpoints and the core risk engine.
3. Adopt **AWS services in stages**:
   - **Stage 1 (Core MVP):** Spring Boot REST API + sample JSON datasets + Open-Meteo integration (and local/relational or DynamoDB persistence).
   - **Stage 2 (Cloud & Monitoring):** Amazon DynamoDB (`Journeys`, `JourneyUpdates`, `LatePasses`, `NotificationState`), EventBridge Scheduler + AWS Lambda (`apps/monitor-lambda`) for periodic checks, and Amazon SNS for state-transition alerts.

## Alternatives Considered

### All-Serverless Lambda API (API Gateway + Lambda for every endpoint)
- **Pros:** Single compute model in AWS.
- **Cons:** Higher cold-start/deployment friction during rapid hackathon debugging; harder to test locally as a cohesive Spring Boot service.
- **Rejected:** Proposal explicitly favors Spring Boot for user-facing REST APIs and Lambda solely for scheduled background monitoring.

### Node.js / Express or FastAPI Backend
- **Pros:** Faster dynamic scripting if the team is exclusively JS/Python.
- **Cons:** Proposal targets Java 21 + Spring Boot + JUnit 5 + Springdoc OpenAPI as the primary stack.
- **Note:** Revisit before implementation starts if the team prefers TypeScript end-to-end across `apps/web` and `backend/`.

## Consequences
- **Positive:** Core demo (journey → risk → fog simulation → alternatives → QR verification → WhatsApp) works independently of AWS setup delays.
- **Positive:** Keeps Lambda thin by sharing risk/contract definitions rather than duplicating all REST logic.
- **Trade-off:** Requires maintaining aligned JSON/DTO contracts between `apps/web` (JS/TS) and `backend/` (Java) via `packages/shared/` and `documentation/api-contract.md`.
