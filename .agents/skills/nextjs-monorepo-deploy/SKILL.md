---
name: nextjs-monorepo-deploy
description: Instructions for building, optimizing, and deploying Next.js 15 applications within an NPM Workspaces monorepo to resource-constrained environments (such as Render 512MB RAM free tier), including standalone mode, asset copying, host binding, and font self-hosting.
license: MIT
metadata:
  author: safarshare
  version: "1.0.0"
---

# Next.js 15 Monorepo Deployment & Optimization Guide

This skill documents production-tested patterns for deploying Next.js 15 inside an NPM Workspaces monorepo, specifically optimized for memory-constrained platforms like Render (512MB RAM tier).

## 1. Standalone Output Mode

Running `npm run start` within an NPM monorepo consumes excessive memory due to workspace resolution overhead and symlinks, frequently causing Out-Of-Memory (OOM) silent aborts during startup.

### Configuration (`next.config.ts`):
```typescript
const nextConfig: NextConfig = {
  output: "standalone",
  poweredByHeader: false,
};
export default nextConfig;
```

### Static Asset Copy Requirement:
Next.js standalone mode compiles a minimal Node server (`server.js`) inside `.next/standalone`, but deliberately excludes public files and static chunks. The build command in deployment blueprints (e.g. `render.yaml`) must copy these:
```bash
cp -r apps/web/public apps/web/.next/standalone/apps/web/public
cp -r apps/web/.next/static apps/web/.next/standalone/apps/web/.next/static
```

## 2. Hostname Binding (`HOSTNAME=0.0.0.0`)

By default, the Next.js standalone server binds to `localhost` or the internal container hostname (e.g., `srv-c...`). In cloud container platforms with edge reverse proxies (such as Render, Fly.io, or AWS ECS), this causes `502 Bad Gateway`.
- **Fix**: Always start the standalone server with `HOSTNAME=0.0.0.0`:
```bash
HOSTNAME=0.0.0.0 node apps/web/.next/standalone/apps/web/server.js
```

## 3. Production DevDependencies Resolution

When platforms set `NODE_ENV=production`, `npm install` skips devDependencies by default.
- Build tools required by Next.js during compilation (such as `@tailwindcss/postcss`, `tailwindcss`, `eslint`, and `typescript`) MUST be declared under `"dependencies"`, not `"devDependencies"`, in the app's `package.json`.
- Test configuration files (`tsconfig.json` vs `tsconfig.tests.json`):
  - In production builds, `tsconfig.json` must exclude test files (`*.test.ts`, `vitest.config.ts`) so compilation does not depend on dev-only packages like `vitest` or `@testing-library/*`.
  - In CI, typecheck runs tests using a dedicated `tsconfig.tests.json`.

## 4. Self-Hosted Fonts (Zero Build-Time Network Bottlenecks)

`next/font/google` attempts to fetch font files from Google servers at build time. If Google Fonts is unreachable or rate-limited during deployment, the build fails.
- Host `.woff2` files locally in `/public/fonts` or use self-contained packages like `geist`.
- Define local font families in Next.js using `next/font/local` with `display: 'swap'` and CSS variable bindings.

