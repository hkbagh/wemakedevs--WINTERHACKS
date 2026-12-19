---
name: project-scaffolding
description: >-
  Guides structured project creation, modular directory layout design, and
  documentation setup. Use when initializing a new project, scaffolding a
  backend/frontend/fullstack or monorepo codebase, creating directory trees,
  or organizing documentation and task tracking folders.
---

# Project Creation & Directory Scaffolding

Use this skill when bootstrapping a new project, adding a new service or package, or organizing repository directories and documentation.

## Core Principles

1. **Inspect Before Creating**: Check existing files, git status, `.gitignore`, and `documentation/` before generating directories so existing work is never overwritten.
2. **Separation of Concerns**: Group code by clear architectural boundaries (frontend/UI, backend/API, shared types/packages, infrastructure/IaC, scripts, tests, and documentation).
3. **Zero Dead Boilerplate**: Only scaffold directories, dependencies, and config files that the chosen stack actually uses.
4. **Reproducible Environment**: Always include an `.env.example` (never real secrets), a `.gitignore` tailored to the stack, and clear setup commands in `README.md`.

## Recommended Directory Layouts

### Full-Stack / Monorepo Layout
```text
<repo-root>/
├── documentation/          # Architecture, specs, ADRs, API contracts, and tasks
│   ├── README.md
│   ├── architecture.md
│   └── tasks/
├── apps/
│   ├── web/                # Frontend application (Next.js / React / Vite)
│   └── api/                # Backend service (Node.js / FastAPI / Lambda handlers)
├── packages/
│   └── shared/             # Shared types, schemas (Zod/Pydantic), and utilities
├── infra/                  # AWS CDK / Terraform / Serverless IaC
├── scripts/                # Build, seed, and automation scripts
├── .env.example
├── .gitignore
└── README.md
```

### Single-Service Backend / API Layout
```text
<service-root>/
├── src/
│   ├── routes/             # HTTP route definitions & request validation
│   ├── controllers/        # Transport handlers (HTTP/Lambda event mapping)
│   ├── services/           # Business logic (framework-agnostic)
│   ├── repositories/       # Database / AWS SDK data access layer
│   ├── middleware/         # Auth, rate limiting, error handling, logging
│   └── config/             # Typed environment & app configuration
├── tests/
│   ├── unit/
│   └── integration/
├── documentation/
├── .env.example
└── README.md
```

## Scaffolding Workflow

1. **Clarify Stack & Scope**: Confirm runtime (Node.js/TypeScript, Python, etc.), framework, database, and deployment target (e.g., AWS Lambda/ECS/Amplify/Vercel) before creating files.
2. **Establish `documentation/` First**: Create or update `documentation/` with an index `README.md`, architecture overview, and task breakdown before writing application code.
3. **Create Directory Tree & Baseline Config**:
   - Initialize the directory structure cleanly.
   - Add stack-appropriate `.gitignore`, `.env.example`, formatter/linter configs, and strict typechecking (`tsconfig.json` with `strict: true` or `pyproject.toml` with `ruff`/`mypy`).
4. **Add Entry Point & Health Check**: Create a minimal working entry point (e.g., `/health` endpoint for backends, root layout for frontends) rather than empty placeholder files.
5. **Verify**:
   - Inspect the generated directory tree and `git status`.
   - Confirm install, typecheck, lint, and a smoke test or dev server startup succeed.
