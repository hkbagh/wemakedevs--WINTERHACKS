# `apps/web` — Late Pass Frontend

React + Vite + TypeScript + Tailwind CSS v4 + shadcn/ui (Radix UI) frontend for Late Pass.

## Quick Start
```bash
cd apps/web
npm install
npm run dev
```
By default, Vite proxies `/api/*` and `/health` to `http://localhost:8080`. For standalone deployment against a separate API origin, set `VITE_API_BASE_URL`. To use Carto Voyager raster tiles with an API key, set `VITE_CARTO_API_KEY` in `apps/web/.env.local`.

## Commands
| Command | Purpose |
|---|---|
| `npm run dev` | Start Vite dev server on port `5173` |
| `npm run typecheck` | Run strict `tsc --noEmit` check |
| `npm run build` | Typecheck and build production static bundle to `dist/` |
