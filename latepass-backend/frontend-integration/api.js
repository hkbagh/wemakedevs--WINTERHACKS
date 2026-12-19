// src/api.js - one thin client for every Late Pass backend endpoint.
const BASE = (import.meta.env.VITE_API_BASE_URL || "http://localhost:8080").replace(/\/$/, "");

async function request(path, options = {}) {
  let res;
  try {
    res = await fetch(`${BASE}${path}`, {
      headers: { "Content-Type": "application/json" },
      ...options,
    });
  } catch {
    throw new Error("Cannot reach the Late Pass server. Check your connection and try again.");
  }
  const body = await res.json().catch(() => null);
  if (!res.ok) {
    // Backend errors look like { status, error, message, fieldErrors? }
    const err = new Error(body?.message || `Request failed (${res.status})`);
    err.status = res.status;
    err.fieldErrors = body?.fieldErrors || {};
    throw err;
  }
  return body;
}

const post = (path, data) => request(path, { method: "POST", body: JSON.stringify(data) });

export const api = {
  // journeys
  createJourney: (journey) => post("/api/journeys", journey),
  getJourney: (id) => request(`/api/journeys/${id}`),
  getRisk: (id) => request(`/api/journeys/${id}/risk`),
  getAlternatives: (id) => request(`/api/journeys/${id}/alternatives`),
  getHistory: (id) => request(`/api/journeys/${id}/history`),

  // data
  getTrainStatus: (number) => request(`/api/trains/${encodeURIComponent(number)}/status`),
  getWeather: (location) => request(`/api/weather?location=${encodeURIComponent(location)}`),

  // fog simulation: optional { visibilityMeters, delayMinutes } overrides
  getFog: () => request("/api/simulation/fog"),
  setFog: (enabled, overrides = {}) => post("/api/simulation/fog", { enabled, ...overrides }),

  // late pass
  createPass: (journeyId, reason) => post("/api/passes", { journeyId, reason }),
  verifyPass: (passId) => request(`/api/passes/verify/${encodeURIComponent(passId)}`),
};

/* ---- request body for createJourney (scheduledTime is arrival for firstLeg, departure for connectingLeg) ----
{
  origin: "Sambalpur", transferStation: "Delhi", destination: "Jaipur",
  firstLeg:      { type: "TRAIN", serviceNumber: "12802", serviceName: "optional", scheduledTime: "2026-12-21T10:00" },
  connectingLeg: { type: "BUS",   serviceNumber: "SB-101", serviceName: "optional", scheduledTime: "2026-12-21T11:00" },
  transferMinutes: 15
}
   ---- WhatsApp (plan 9.4): window.open(`https://wa.me/?text=${encodeURIComponent(msg + " " + verificationUrl)}`) ---- */
