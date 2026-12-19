# `apps/api` — Late Pass Backend REST API

Planned Java 21 + Spring Boot service (`controller`, `service`, `repository`, `dto`, `client`).

## Responsibilities
- Journey creation, retrieval, and history (`/api/journeys`)
- Open-Meteo weather integration & railway status retrieval with labelled sample fallback
- Rule-based connection risk engine & fog simulation endpoint (`/api/simulation/fog`)
- Late Pass generation, SHA-256 canonical integrity hashing, and public verification (`/api/passes`)

See [documentation/architecture.md](../../documentation/architecture.md) and [documentation/api-contract.md](../../documentation/api-contract.md).
