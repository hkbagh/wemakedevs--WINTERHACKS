# Testing & Hackathon Demo Guide — Late Pass

**Source:** [Late_Pass_Project_Plan_Proposal.md](./Late_Pass_Project_Plan_Proposal.md) (Sections 7, 17, 21, 22)

## 1. Automated Test Scenarios

### 1.1 Risk Calculation Unit Tests
| Scenario | Expected Status | Notes |
|---|---|---|
| No delay, `Remaining Buffer >= 30 min` | `Safe` | Normal connection margin |
| Tight margin (`10 <= Remaining Buffer < 30 min`) | `Warning` | Warn passenger early |
| Delay leaves `< 10 min` (including negative before departure) | `High Risk` | E.g., Sambalpur→Delhi→Jaipur with 50m delay vs 45m usable buffer = `-5m` |
| Expected arrival after connecting departure | `Missed` | Connection unachievable |
| Missing train running status | `Unknown` | Never treat missing as on time |
| Stale train status beyond max age | `Unknown` / Uncertainty Warning | Surface `sourceUpdatedAt` age |
| Fog simulation enabled (`45m` visibility, `+75m` delay) | Recalculated (`High Risk` / `Missed`) | Same backend risk engine executed |

### 1.2 QR Verification Tests
- Valid `passId` returns original stored record + `VERIFIED_BY_LATE_PASS` (plus simulation/third-party badge).
- Unknown `passId` returns `INVALID`.
- Altered record fails SHA-256 canonical check (`INTEGRITY_CHECK_FAILED`).
- Public response contains **zero private PII** (no passenger phone/email).
- Public verification URL resolves over HTTPS on a separate mobile phone.

### 1.3 Notification & Monitoring Tests
- Transition `Safe → High Risk` triggers alert.
- Repeated checks with unchanged status do **not** emit duplicate alerts.
- Recovery `High Risk → Safe` updates `NotificationState` cleanly.
- Failed SNS delivery is logged to CloudWatch without corrupting `Journeys` or `LatePasses`.

---

## 2. Stage Demo Script (WOW Flow)

**Scenario:** Passenger travelling **Sambalpur → Delhi → Jaipur** (Leg 1 scheduled arrival `10:00 AM`, Leg 2 departure `11:00 AM`, transfer time `15 min` → `45 min` usable buffer).

1. **Normal State:** Open journey dashboard showing `Safe` connection and labelled weather/train data source + timestamp.
2. **WOW 2 — Fog Simulation ON:** Toggle **Simulate Heavy Fog** ON. Show visibility dropping (e.g., `45 m`), simulated delay increasing (e.g., `+75 min`), remaining buffer turning negative via backend recalculation, and status switching to `High Risk` (with `SIMULATION` badge).
3. **Alternatives:** Point out recommended next train/bus options from Delhi to Jaipur (clearly marked as sample schedule data).
4. **WOW 1 — Scannable Late Pass:** Generate a Late Pass and display the certificate + QR code (plus downloadable PDF). Invite a judge to scan the QR on their own phone camera to open the public HTTPS verification page showing stored record integrity, source, and non-official disclaimer.
5. **WOW 3 — WhatsApp Update:** Click **Share via WhatsApp** to open `wa.me` with the pre-filled update and verification link (user sends manually).
6. **Reset:** Toggle Fog Simulation OFF to confirm restoration of normal scenario.
