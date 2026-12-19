---
name: devops-docker-monorepo
description: Production-grade containerization patterns for NPM monorepos, multi-stage Docker builds with local package compilation, least-privilege non-root execution, health checks, and AWS ECS/ECR deployment.
license: MIT
metadata:
  author: safarshare
  version: "1.0.0"
---

# DevOps Docker Monorepo & Containerization Standards

Best practices for containerizing applications within multi-package NPM monorepos for production platforms like AWS ECS, Kubernetes, and Render.

## 1. Multi-Stage Dockerfile Pattern for Monorepos

When an app (`apps/api`) depends on a local shared package (`packages/shared`), Docker build context must be the repository root (`.`), not the app subdirectory.

### Recommended Dockerfile Architecture (`apps/api/Dockerfile`):
```dockerfile
# Stage 1: Build & Compile Shared Dependencies
FROM node:20-alpine AS builder
WORKDIR /app

# Copy root manifest and workspace definitions
COPY package*.json ./
COPY packages/shared/package*.json ./packages/shared/
COPY apps/api/package*.json ./apps/api/

# Install all dependencies (including devDependencies needed for compilation)
RUN npm ci

# Copy sources for shared packages and the app
COPY packages/shared ./packages/shared
COPY apps/api ./apps/api

# Build shared package and compile types
RUN npm run build:shared

# Stage 2: Production Runner
FROM node:20-alpine AS runner
WORKDIR /app

ENV NODE_ENV=production
ENV PORT=5000

# Install production dependencies only
COPY package*.json ./
COPY packages/shared/package*.json ./packages/shared/
COPY apps/api/package*.json ./apps/api/

RUN npm ci --omit=dev

# Copy compiled shared package
COPY --from=builder /app/packages/shared/dist ./packages/shared/dist

# Copy application source & schema
COPY --from=builder /app/apps/api/src ./apps/api/src
COPY --from=builder /app/apps/api/server.js ./apps/api/server.js
COPY --from=builder /app/apps/api/prisma ./apps/api/prisma

# Security: Non-root user
USER node

EXPOSE 5000

HEALTHCHECK --interval=30s --timeout=5s --start-period=10s --retries=3 \
  CMD wget --no-verbose --tries=1 --spider http://localhost:5000/api/health || exit 1

CMD ["node", "apps/api/server.js"]
```

## 2. Container Security Guidelines

- **Run as Non-Root**:
  - Always specify `USER node` before the `CMD` instruction to prevent root container escalation.
- **Minimal Image Base**:
  - Use `node:20-alpine` or `node:22-alpine` for minimal attack surface and fast deployment pulls.
- **Dockerignore**:
  - Exclude `.git`, `node_modules`, `coverage`, `test-results`, `docs`, and `.env*` files in `.dockerignore`.
- **Health Checks**:
  - Include an explicit container `HEALTHCHECK` pointing to `/api/health` so orchestrators (AWS ECS, Docker Swarm, Render) detect deadlocks or hung event loops.

