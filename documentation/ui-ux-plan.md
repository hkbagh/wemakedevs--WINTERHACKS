# UI/UX Architecture & Simplification Plan — Late Pass

**Stack:** React 19, TypeScript, Vite 6, Tailwind CSS v4, shadcn/ui (Radix UI + Lucide icons)  
**Guiding Principles:** Krug (*Don't Make Me Think*, *Get Rid of Half the Words*), Refactoring UI (grayscale-first hierarchy, constrained spacing/type scales, one primary CTA per view), WCAG 2.1 AA contrast and keyboard navigation.

---

## 1. User Goals & Screen Map

| Route | Primary User Question | Single Primary Action | Secondary Actions |
|---|---|---|---|
| `/` (`PlannerPage`) | *"Will I catch my connecting train or bus?"* | **Check connection** | Load route preset, open instant demo, reopen recent check |
| `/journey/:id` (`DashboardPage`) | *"Am I safe or at risk, and what do I do next?"* | **Get Late Pass** / **See next options** | Refresh live status, toggle fog simulation presets, inspect corridor map (`RouteMapCard`), factor breakdown (`RiskSummaryCard`), and check history |
| `/verify/:passId` (`VerifyPage`) | *"Is this Late Pass genuine and unaltered?"* | **Verify** pass ID | Scan QR, inspect source & timestamp, return to planner |
| `PassModal` (Dialog) | *"How do I save or share this delay report?"* | **Download PDF** / **Share on WhatsApp** | Copy verification link, open verification page |

---

## 2. Visual Hierarchy & Design Tokens

- **Surface Palette (`src/index.css`):** Cool transit canvas (`#f6f8fb`), crisp white cards (`#ffffff`), high-contrast ink (`#0f172a`), muted slate secondary text (`#475569`).
- **Semantic Status Signals (never relied on alone—always paired with icon + plain-English verdict):**
  - **Safe:** Teal (`#0f766e` / `bg-teal-50`) — *"You should make your connection"*
  - **Tight / Warning:** Amber (`#b45309` / `bg-amber-50`) — *"Tight transfer — watch for delays"*
  - **High Risk / Missed:** Rose (`#be123c` / `bg-rose-50`) — *"High risk of missing connection"* / *"Connection likely missed"*
  - **Simulation Mode:** Indigo (`#3730a3` / `bg-indigo-50`) — clearly separated from live status so simulated runs are never mistaken for live railway data.
- **Typography:** `Plus Jakarta Sans` for UI copy; `JetBrains Mono` (`tabular-nums`) exclusively for train numbers, timestamps, and minute buffers.

---

## 3. Simplification Rules Applied

1. **Verdict First:** On `/journey/:id`, `RiskSummaryCard` shows the plain-English verdict, `Confidence %`, `ConnectionTimeline`, key metrics (**Effective transfer**, **Estimated delay**, **Net margin**, **Risk index `/100`**), and **Factors considered** badges before secondary metadata.
2. **Intelligent Search & Real Corridor Maps:** `LocationCombobox` provides ARIA-compliant ranked station/city autocomplete, while `RouteMapCard` renders dual-stroke multi-vertex rail/bus corridors, intermediate junction markers with tooltips, transfer visibility halos, Carto Voyager (or keyless fallback) tiles, and an explicit route legend.
3. **Quiet Simulation Controls:** Fog simulation presets (`Off`, `Light mist`, `Dense fog`, `Whiteout`) live in a single compact segmented bar so demo controls never compete with live passenger status.
4. **Plain Language & Half the Words:** Replace system jargon (*"data attribution"*, *"residual buffer"*, *"verification payload"*) with passenger language (*"Data source"*, *"Net margin"*, *"Verify a Late Pass"*).
5. **Accessible & Mobile-First:** Radix UI `Dialog`, `Select`, `Tabs`, and `Switch` primitives ensure full keyboard navigation, `Esc` dismissal, focus trapping, and 44px-friendly touch targets; backup options render as stacked cards on mobile and a clean table on desktop.
