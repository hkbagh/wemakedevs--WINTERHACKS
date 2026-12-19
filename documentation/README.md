# Documentation — Late Pass

Central directory for Late Pass architecture, specifications, decisions, API contracts, and tasks.

## Index

- [Project Proposal](./Late_Pass_Project_Plan_Proposal.md) — Original hackathon plan, problem statement, scope, and WOW demonstrations
- [System Architecture](./architecture.md) — High-level component diagram, risk engine rules, fog simulation flow, and security boundaries
- [API Contract](./api-contract.md) — REST endpoints, DTO shapes, verification states, and client-side QR/WhatsApp notes
- [Contracts & Fixtures](./contracts/fixtures) — Shared contract specs and sample JSON fixtures
- [Data Model](./data-model.md) — DynamoDB table schemas (`Journeys`, `JourneyUpdates`, `LatePasses`, `NotificationState`) and SHA-256 canonical hashing
- [Testing & Demo Guide](./testing-and-demo.md) — Automated test matrix and stage demo script (`Sambalpur → Delhi → Jaipur`)
- [CI/CD Pipeline Plan](./cicd-pipeline-plan.md) — GitHub Actions CI gates, AWS OIDC setup, CDK deployment flow, and rollback steps

## Specifications (`spec/`)
- [Capability Map](./spec/capability-map.md) — Module decomposition and dependency build order
- [Late Pass V1 Spec](./spec/SPEC-late-pass-v1.md) — Objectives, boundaries, success criteria, deferred V2 items, and open questions

## Architecture Decision Records (`decisions/`)
- [ADR-001: Layered Spring Boot + React Stack with Staged AWS Adoption](./decisions/ADR-001-tech-stack-and-aws-stages.md)
- [ADR-002: Rule-Based Connection Risk Engine & Mandatory Data Attribution](./decisions/ADR-002-risk-engine-and-data-attribution.md)

## Tasks & Planning (`tasks/`)
- [Implementation Plan](./tasks/plan.md) — Day 1 / Day 2 phases and fallback priority order
- [Task Checklist](./tasks/todo.md) — Discrete implementation checklist
