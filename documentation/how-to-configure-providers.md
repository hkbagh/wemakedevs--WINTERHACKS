# How-To Guide: Configure External Providers, Corridors & Maps

**Document Type:** How-to Guide (Diátaxis)  
**Target Audience:** Developers configuring live APIs or extending Indian station/corridor coverage  
**Last Updated:** 2026-12-20

Use these focused recipes to connect external APIs, adjust fallback behavior, and extend built-in station and rail corridor datasets.

---

## 1. Connect RailCore Live Railway Telemetry

`SampleTrainStatusProvider` reads `app.railway.live-url` and `app.railway.api-key` (bound from `.env` via `spring.config.import` in `backend/src/main/resources/application.yml`).

1. Set the variables in `.env` (gitignored):
   ```ini
   RAILWAY_STATUS_LIVE_URL=https://ir.railcore.tech/v1/trains/{number}/live?date={date}
   RAILWAY_STATUS_API_KEY=<your-railcore-key>
   ```
2. Restart the backend so Spring loads `.env`.
3. **Behavior to expect:**
   - `{number}` is replaced with the first-leg service number and `{date}` with the current IST (`Asia/Kolkata`) date.
   - Both `X-RailCore-Key` and `X-API-Key` headers are sent.
   - If the live endpoint returns non-2xx, times out (`RAILWAY_TIMEOUT_MS`, default `4000 ms`), or omits `delayMinutes`, `SampleTrainStatusProvider` logs a warning and falls back to `backend/src/main/resources/sample-data/trains.json` with `sourceType: "SAMPLE"`.

---

## 2. Enable Styled Carto Voyager Map Tiles

1. Create `apps/web/.env.local` (gitignored):
   ```ini
   VITE_CARTO_API_KEY=<your-carto-raster-api-key>
   ```
2. Restart Vite (`npm run dev -- --port 5173`) or rebuild (`npm run build`).
3. **Fallback behavior:** If `VITE_CARTO_API_KEY` is blank or unset, `RouteMapCard.tsx` uses `https://{s}.basemaps.cartocdn.com/light_all/{z}/{x}/{y}{r}.png`. If tile requests fail in an offline sandbox, `RouteMapCard` catches Leaflet `tileerror` events and still plots vector polylines, junction dots, and markers over the coordinate canvas.

---

## 3. Add New Stations or Railway Junction Corridors

### Add a Station to `stations.json`
Edit `backend/src/main/resources/sample-data/stations.json` and append an entry:
```json
{
  "name": "Kanpur Central",
  "lat": 26.4539,
  "lon": 80.3511,
  "code": "CNB",
  "state": "Uttar Pradesh",
  "aliases": ["Kanpur", "Cawnpore"]
}
```
Restart or run `.\mvnw -B test` — `JsonStationDirectory` indexes names, codes, and aliases automatically at startup.

### Add a Corridor to `rail-corridors.json`
Edit `backend/src/main/resources/sample-data/rail-corridors.json`:
```json
{
  "from": "OriginCity",
  "to": "TransferCity",
  "waypoints": [
    { "name": "Junction A", "lat": 25.12, "lon": 81.45 },
    { "name": "Junction B", "lat": 26.45, "lon": 80.35 }
  ]
}
```
`OsrmRouteGeometryProvider` automatically registers both `OriginCity -> TransferCity` and the reversed waypoint order `TransferCity -> OriginCity`. City normalization strips common suffixes (`junction`, `jn`, `central`, `cantt`, `terminus`, `new `) so `"New Delhi"` matches `"Delhi"`.

---

## 4. Point OSRM Routing to a Self-Hosted Instance (Optional)

By default `OsrmRouteGeometryProvider` calls `https://router.project-osrm.org/route/v1/driving` with a `3500 ms` connect/read timeout. Override via application config or environment properties:
```ini
APP_ROUTING_OSRM_BASE_URL=https://osrm.internal.example/route/v1/driving
APP_ROUTING_TIMEOUT_MS=2500
```
If external OSRM is blocked or rate-limited, `OsrmRouteGeometryProvider` automatically switches to quadratic Bezier interpolation through the corridor waypoints (`CURATED_RAIL_CORRIDOR` or `GEODESIC_INTERPOLATED`).
