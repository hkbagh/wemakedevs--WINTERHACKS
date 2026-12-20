# Tutorial: Run & Walk Through Late Pass Locally

**Document Type:** Tutorial (Diátaxis)  
**Target Audience:** Engineers and evaluators running Late Pass for the first time  
**Last Updated:** 2026-12-20

This tutorial walks you from a clean checkout to running a live connection check, inspecting the multi-vertex route map and risk factors, triggering fog simulation, and verifying a scannable Late Pass locally.

---

## Prerequisites

- **Java 21** (Maven Wrapper `backend/mvnw` / `mvnw.cmd` is included)
- **Node.js 20+** and `npm`
- **Python 3.12+** (optional, for running Lambda/CDK unit tests)

---

## Step 1: Configure Local Environment Files (Optional Live Keys)

Late Pass runs offline/with open defaults out of the box, or you can enable live railway telemetry and Carto Voyager map tiles:

1. Copy `.env.example` to `.env` in the repository root:
   - Leave `SPRING_PROFILES_ACTIVE=local` and `APP_STORAGE_MODE=memory`.
   - Optionally set `RAILWAY_STATUS_LIVE_URL=https://ir.railcore.tech/v1/trains/{number}/live?date={date}` and `RAILWAY_STATUS_API_KEY=<your-railcore-key>`.
2. Optionally create `apps/web/.env.local` for styled Carto Voyager map tiles:
   ```ini
   VITE_CARTO_API_KEY=<your-carto-key>
   ```
   *(If omitted, the map automatically uses Carto's keyless light basemap.)*

---

## Step 2: Start the Backend API (`http://localhost:8080`)

Open a terminal in the repository root:

```powershell
cd backend
.\mvnw spring-boot:run
```

Wait for `Started BackendApplication` in the console, then confirm health:

```powershell
Invoke-RestMethod http://localhost:8080/health
```

You should see `"status": "UP"`.

---

## Step 3: Start the Frontend (`http://localhost:5173`)

Open a second terminal in the repository root:

```powershell
cd apps/web
npm install
npm run dev -- --port 5173
```

Open `http://localhost:5173` in your browser.

---

## Step 4: Run Your First Connection Check

1. On the Planner page (`/`), look at the default **`Sambalpur → Delhi → Jaipur`** journey (or click another preset pill).
2. Click inside the **Origin** or **Transfer hub** box (`LocationCombobox`) and type part of a station code (e.g., `NDLS`) or city name (e.g., `Agra`) to watch ranked autocomplete suggestions appear from the station directory and Open-Meteo geocoding.
3. Click **Check connection**. You will land on `/journey/<journeyId>`:
   - **Verdict banner (`RiskSummaryCard`):** Shows status badge, `Confidence %`, plain-English headline, and **Factors considered** (e.g., `Reported delay`, `Inter-modal transfer`, `Boarding cutoff`).
   - **Timeline (`ConnectionTimeline`):** Visualizes delay + effective transfer time vs. connecting departure.
   - **Corridor Map (`RouteMapCard`):** Displays the multi-vertex route through intermediate railway junctions (`Jharsuguda`, `Bilaspur`, `Katni`, `Jhansi`, `Agra`, `Gurugram`, `Rewari`, `Alwar`) instead of straight lines, plus the transfer hub visibility halo.

---

## Step 5: Simulate Dense Fog & Verify a Late Pass

1. In the **Fog demo** bar on `/journey/<journeyId>`, select **Dense (+75m)**.
   - The backend re-evaluates the journey through `RiskEngine` with `simulation: true`, `45 m` visibility, and `+75 min` delay.
   - Notice the status badge switches to **Connection likely missed** with the **Simulation active** indicator, updated `Net margin`, and **Next options** alternatives.
2. Click **Get Late Pass** to open the pass modal:
   - Scan the QR code (or click **Open verification page**) to visit `/verify/<passId>` and confirm the **Record verified by Late Pass** status, **Simulation** tag, source attribution, and non-official disclaimer.
3. Click **Live / Off** in the Fog demo bar to return to normal telemetry.
