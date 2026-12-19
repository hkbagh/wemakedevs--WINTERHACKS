import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import {
  AlertTriangle,
  ArrowLeft,
  CloudFog,
  FileCheck2,
  RefreshCw,
  TrainFront,
  Volume2,
  VolumeX,
} from 'lucide-react';
import {
  generateLatePass,
  getJourney,
  getJourneyAlternatives,
  getJourneyHistory,
  getJourneyRisk,
  toggleFogSimulation,
} from '../lib/api';
import { formatClockOnly, formatTime } from '../lib/format';
import { saveRecentJourney } from '../lib/recentJourneys';
import { playAlertChime } from '../lib/sound';
import type {
  AlternativesResponse,
  JourneyHistoryResponse,
  JourneyResponse,
  PassResponse,
  RiskResponse,
} from '../types/api';
import { ConnectionTimeline } from '../components/ConnectionTimeline';
import { PassModal } from '../components/PassModal';
import { RiskBadge } from '../components/RiskBadge';

const FOG_PRESETS = [
  { label: 'Light mist (+25m / 300m)', delayMinutes: 25, visibilityMeters: 300 },
  { label: 'Dense fog (+75m / 45m)', delayMinutes: 75, visibilityMeters: 45 },
  { label: 'Whiteout (+110m / 15m)', delayMinutes: 110, visibilityMeters: 15 },
];

export function DashboardPage() {
  const { id } = useParams<{ id: string }>();
  const [journey, setJourney] = useState<JourneyResponse | null>(null);
  const [risk, setRisk] = useState<RiskResponse | null>(null);
  const [alternatives, setAlternatives] = useState<AlternativesResponse | null>(null);
  const [history, setHistory] = useState<JourneyHistoryResponse | null>(null);
  const [passData, setPassData] = useState<PassResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [busySim, setBusySim] = useState(false);
  const [busyPass, setBusyPass] = useState(false);
  const [soundEnabled, setSoundEnabled] = useState(false);
  const [announcement, setAnnouncement] = useState<string>('');
  const [error, setError] = useState<string | null>(null);

  const loadAll = useCallback(async (journeyId: string) => {
    setError(null);
    try {
      const [j, r, a, h] = await Promise.all([
        getJourney(journeyId),
        getJourneyRisk(journeyId),
        getJourneyAlternatives(journeyId),
        getJourneyHistory(journeyId),
      ]);
      setJourney(j);
      setRisk(r);
      setAlternatives(a);
      setHistory(h);
      saveRecentJourney({
        journeyId: j.journeyId,
        route: `${j.origin} → ${j.transferStation} → ${j.destination}`,
        serviceNumber: j.firstLeg.serviceNumber,
        status: r.status,
        updatedAt: j.updatedAt,
      });
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load journey dashboard.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    if (id) {
      loadAll(id);
    }
  }, [id, loadAll]);

  async function handleToggleFog(enabled: boolean, delayMinutes = 75, visibilityMeters = 45) {
    if (!id) return;
    setBusySim(true);
    setError(null);
    try {
      const simRes = await toggleFogSimulation({
        journeyId: id,
        enabled,
        visibilityMeters: enabled ? visibilityMeters : undefined,
        simulatedDelayMinutes: enabled ? delayMinutes : undefined,
      });
      setRisk(simRes.risk);
      if (enabled && soundEnabled && (simRes.risk.status === 'HIGH_RISK' || simRes.risk.status === 'MISSED')) {
        playAlertChime();
      }
      setAnnouncement(
        enabled
          ? `Fog simulation enabled. Connection status is now ${simRes.risk.status}.`
          : `Fog simulation disabled. Connection status restored to ${simRes.risk.status}.`
      );
      const [j, a, h] = await Promise.all([
        getJourney(id),
        getJourneyAlternatives(id),
        getJourneyHistory(id),
      ]);
      setJourney(j);
      setAlternatives(a);
      setHistory(h);
      saveRecentJourney({
        journeyId: j.journeyId,
        route: `${j.origin} → ${j.transferStation} → ${j.destination}`,
        serviceNumber: j.firstLeg.serviceNumber,
        status: simRes.risk.status,
        updatedAt: j.updatedAt,
      });
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to update fog simulation.');
    } finally {
      setBusySim(false);
    }
  }

  async function handleIssuePass() {
    if (!id) return;
    setBusyPass(true);
    setError(null);
    try {
      const reason = risk?.simulation ? 'Dense winter fog (simulation)' : risk?.train.reason;
      const created = await generateLatePass(id, reason);
      setPassData(created);
      setAnnouncement(`Generated Late Pass ${created.pass.passId}.`);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to issue Late Pass.');
    } finally {
      setBusyPass(false);
    }
  }

  if (loading) {
    return (
      <main id="main-content" className="mx-auto max-w-5xl px-4 py-12 sm:px-6">
        <p className="text-sm text-slate-600">Loading journey status and risk calculation…</p>
      </main>
    );
  }

  if (!journey || !risk) {
    return (
      <main id="main-content" className="mx-auto max-w-5xl px-4 py-12 sm:px-6">
        <div className="rounded-xl border border-rose-200 bg-rose-50 p-6 text-rose-900">
          <p className="font-semibold">Journey not available</p>
          <p className="mt-1 text-sm">{error ?? 'Check the journey ID and try again.'}</p>
          <Link to="/" className="mt-4 inline-flex items-center gap-1.5 text-sm font-medium underline">
            <ArrowLeft className="h-4 w-4" aria-hidden="true" />
            Back to planner
          </Link>
        </div>
      </main>
    );
  }

  const atRisk = risk.status === 'HIGH_RISK' || risk.status === 'MISSED' || risk.status === 'WARNING';

  return (
    <main id="main-content" className="mx-auto max-w-5xl space-y-6 px-4 py-8 sm:px-6">
      <div className="sr-only" aria-live="polite">
        {announcement}
      </div>

      <div className="flex flex-wrap items-start justify-between gap-4">
        <div className="min-w-0">
          <Link
            to="/"
            className="inline-flex items-center gap-1 rounded text-xs font-medium text-slate-500 hover:text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-slate-900"
          >
            <ArrowLeft className="h-3.5 w-3.5" aria-hidden="true" />
            Back to planner
          </Link>
          <h1 className="mt-1 text-balance text-2xl font-bold tracking-tight text-slate-900 sm:text-3xl">
            {journey.origin} → {journey.transferStation} → {journey.destination}
          </h1>
          <p className="mt-1 font-mono text-xs text-slate-500">
            {journey.journeyId} · Leg 1 {journey.firstLeg.serviceType} {journey.firstLeg.serviceNumber} · Leg 2{' '}
            {journey.connectingLeg.serviceType} {journey.connectingLeg.serviceNumber}
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            onClick={() => setSoundEnabled((prev) => !prev)}
            aria-pressed={soundEnabled}
            aria-label={soundEnabled ? 'Mute fog alert sound' : 'Enable fog alert sound'}
            title={soundEnabled ? 'Alert chime enabled' : 'Alert chime muted'}
            className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-medium text-slate-700 hover:bg-slate-100 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-slate-900"
          >
            {soundEnabled ? <Volume2 className="h-4 w-4" aria-hidden="true" /> : <VolumeX className="h-4 w-4" aria-hidden="true" />}
            <span className="hidden sm:inline">{soundEnabled ? 'Sound on' : 'Sound muted'}</span>
          </button>

          <button
            type="button"
            disabled={busySim}
            onClick={() => handleToggleFog(!risk.simulation)}
            className={`inline-flex items-center gap-2 rounded-lg border px-4 py-2 text-sm font-semibold transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-slate-900 ${
              risk.simulation
                ? 'border-indigo-700 bg-indigo-700 text-white hover:bg-indigo-800'
                : 'border-slate-300 bg-white text-slate-800 hover:bg-slate-100'
            }`}
          >
            <CloudFog className="h-4 w-4" aria-hidden="true" />
            {busySim
              ? 'Updating…'
              : risk.simulation
                ? 'Turn fog simulation off'
                : 'Simulate heavy fog'}
          </button>

          <button
            type="button"
            disabled={busyPass}
            onClick={handleIssuePass}
            className="inline-flex items-center gap-2 rounded-lg bg-slate-900 px-4 py-2 text-sm font-semibold text-white hover:bg-slate-800 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-slate-900 disabled:opacity-60"
          >
            <FileCheck2 className="h-4 w-4" aria-hidden="true" />
            {busyPass ? 'Generating pass…' : 'Generate Late Pass'}
          </button>
        </div>
      </div>

      <div className="rounded-xl border border-slate-200 bg-white p-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="text-xs text-slate-600">
            <span className="font-semibold text-slate-900">Fog simulation presets:</span> feeds simulated visibility and
            delay directly into the backend risk engine.
          </div>
          <div className="flex flex-wrap gap-2">
            {FOG_PRESETS.map((preset) => (
              <button
                key={preset.label}
                type="button"
                disabled={busySim}
                onClick={() => handleToggleFog(true, preset.delayMinutes, preset.visibilityMeters)}
                className="rounded-md border border-slate-300 bg-slate-50 px-2.5 py-1 text-xs font-medium text-slate-800 hover:bg-slate-100 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-slate-900 disabled:opacity-50"
              >
                {preset.label}
              </button>
            ))}
          </div>
        </div>
      </div>

      {risk.simulation ? (
        <div className="relative overflow-hidden rounded-xl border border-indigo-200 bg-indigo-50/90 px-4 py-3 text-sm text-indigo-950">
          <div className="fog-banner-mist pointer-events-none absolute inset-0 bg-gradient-to-r from-white/40 via-indigo-100/40 to-white/40" />
          <p className="relative font-medium">
            Simulation mode active — visibility forced to{' '}
            <span className="font-mono font-semibold">{risk.weather.visibilityMeters} m</span> and delay routed through
            the backend risk engine.
          </p>
        </div>
      ) : null}

      {error ? (
        <div role="alert" className="rounded-lg border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-800">
          {error}
        </div>
      ) : null}

      <section className="grid gap-5 lg:grid-cols-[1.35fr_0.65fr]">
        <div className="rounded-xl border border-slate-200 bg-white p-6 shadow-xs">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <RiskBadge status={risk.status} simulation={risk.simulation} />
            <div className="flex items-center gap-3">
              {atRisk ? (
                <a
                  href="#alternatives-section"
                  className="text-xs font-semibold text-rose-700 underline underline-offset-2 hover:text-rose-900"
                >
                  Jump to backup options
                </a>
              ) : null}
              <button
                type="button"
                onClick={() => loadAll(journey.journeyId)}
                className="inline-flex items-center gap-1.5 rounded text-xs font-medium text-slate-600 hover:text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-slate-900"
              >
                <RefreshCw className="h-3.5 w-3.5" aria-hidden="true" />
                Refresh
              </button>
            </div>
          </div>

          <p className="mt-4 text-sm leading-relaxed text-slate-700">{risk.explanation}</p>

          <ConnectionTimeline risk={risk} />

          <div className="mt-5 grid grid-cols-2 gap-3 border-t border-slate-100 pt-5 sm:grid-cols-4">
            <div>
              <p className="text-xs text-slate-500">Usable buffer</p>
              <p className="mt-0.5 font-mono text-xl font-semibold tabular-nums text-slate-900">
                {risk.usableBufferMinutes} min
              </p>
            </div>
            <div>
              <p className="text-xs text-slate-500">Expected delay</p>
              <p className="mt-0.5 font-mono text-xl font-semibold tabular-nums text-slate-900">
                {risk.expectedDelayMinutes ?? '—'} min
              </p>
            </div>
            <div>
              <p className="text-xs text-slate-500">Remaining margin</p>
              <p
                className={`mt-0.5 font-mono text-xl font-semibold tabular-nums ${
                  (risk.remainingBufferMinutes ?? 0) < 10 ? 'text-rose-700' : 'text-teal-700'
                }`}
              >
                {risk.remainingBufferMinutes ?? '—'} min
              </p>
            </div>
            <div>
              <p className="text-xs text-slate-500">Data freshness</p>
              <p className="mt-0.5 font-mono text-sm font-semibold text-slate-800">{risk.dataFreshness}</p>
            </div>
          </div>
        </div>

        <div className="space-y-4">
          <div className="rounded-xl border border-slate-200 bg-white p-5 shadow-xs">
            <div className="flex items-center justify-between">
              <h2 className="text-sm font-semibold text-slate-900">First service status</h2>
              <TrainFront className="h-4 w-4 text-slate-400" aria-hidden="true" />
            </div>
            <p className="mt-2 font-medium text-slate-900">{risk.train.serviceName}</p>
            <p className="mt-1 text-xs text-slate-600">{risk.train.reason}</p>
            <p className="mt-3 text-xs text-slate-500">
              Source: <span className="font-medium text-slate-700">{risk.train.source}</span> ({risk.train.sourceType})
            </p>
            <p className="mt-0.5 font-mono text-[11px] text-slate-500">
              Updated {formatTime(risk.train.sourceUpdatedAt)}
            </p>
          </div>

          <div className="rounded-xl border border-slate-200 bg-white p-5 shadow-xs">
            <div className="flex items-center justify-between">
              <h2 className="text-sm font-semibold text-slate-900">Transfer hub weather</h2>
              <CloudFog className="h-4 w-4 text-slate-400" aria-hidden="true" />
            </div>
            <div className="mt-2 flex items-baseline gap-4">
              <span className="font-mono text-2xl font-semibold tabular-nums text-slate-900">
                {risk.weather.visibilityMeters !== null ? `${risk.weather.visibilityMeters} m` : 'Unavailable'}
              </span>
              {risk.weather.temperatureC !== null ? (
                <span className="font-mono text-sm tabular-nums text-slate-600">{risk.weather.temperatureC} °C</span>
              ) : null}
              {risk.weather.relativeHumidityPct !== null ? (
                <span className="font-mono text-xs tabular-nums text-slate-500">
                  {risk.weather.relativeHumidityPct}% RH
                </span>
              ) : null}
            </div>
            <p className="mt-2 text-xs text-slate-500">
              {risk.weather.source} · {risk.weather.observationType}
            </p>
            <p className="mt-0.5 font-mono text-[11px] text-slate-500">
              Updated {formatTime(risk.weather.sourceUpdatedAt)}
            </p>
          </div>
        </div>
      </section>

      <section id="alternatives-section" className="scroll-mt-20 rounded-xl border border-slate-200 bg-white p-6 shadow-xs">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <h2 className="text-base font-semibold text-slate-900">
              Alternative services from {journey.transferStation} to {journey.destination}
            </h2>
            <p className="text-xs text-slate-500">
              Source: {alternatives?.source} · Schedules are for reference only; confirmed seat availability is not
              claimed.
            </p>
          </div>
          {risk.status === 'HIGH_RISK' || risk.status === 'MISSED' ? (
            <span className="inline-flex items-center gap-1 rounded-md bg-rose-50 px-2.5 py-1 text-xs font-medium text-rose-800">
              <AlertTriangle className="h-3.5 w-3.5" aria-hidden="true" />
              Backup options recommended
            </span>
          ) : null}
        </div>

        {alternatives && alternatives.alternatives.length > 0 ? (
          <>
            <div className="mt-4 space-y-3 md:hidden">
              {alternatives.alternatives.map((alt) => (
                <div key={alt.id} className="rounded-lg border border-slate-200 bg-slate-50/70 p-3.5 text-sm">
                  <div className="flex items-center justify-between gap-2">
                    <span className="font-semibold text-slate-900">{alt.serviceName}</span>
                    <span className="rounded bg-white px-2 py-0.5 font-mono text-xs font-semibold text-slate-700">
                      Wait {alt.waitingMinutes} min
                    </span>
                  </div>
                  <p className="mt-1 font-mono text-xs text-slate-600">
                    {alt.transportType} {alt.serviceNumber} · Departs {formatClockOnly(alt.departureTime)} → Arrives{' '}
                    {formatClockOnly(alt.estimatedArrival)}
                  </p>
                  <p className="mt-1 text-xs text-slate-500">{alt.availabilityNote}</p>
                </div>
              ))}
            </div>

            <div className="mt-4 hidden overflow-x-auto md:block">
              <table className="w-full border-collapse text-left text-sm">
                <thead>
                  <tr className="border-b border-slate-200 text-xs text-slate-500">
                    <th className="py-2 pr-4 font-medium">Service</th>
                    <th className="py-2 pr-4 font-medium">Mode</th>
                    <th className="py-2 pr-4 font-medium">Departs</th>
                    <th className="py-2 pr-4 font-medium">Arrives</th>
                    <th className="py-2 pr-4 font-medium">Wait</th>
                    <th className="py-2 font-medium">Availability</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {alternatives.alternatives.map((alt) => (
                    <tr key={alt.id}>
                      <td className="py-2.5 pr-4">
                        <span className="font-medium text-slate-900">{alt.serviceName}</span>
                        <span className="ml-2 font-mono text-xs text-slate-500">{alt.serviceNumber}</span>
                      </td>
                      <td className="py-2.5 pr-4 font-mono text-xs text-slate-700">{alt.transportType}</td>
                      <td className="py-2.5 pr-4 font-mono text-xs tabular-nums text-slate-900">
                        {formatClockOnly(alt.departureTime)}
                      </td>
                      <td className="py-2.5 pr-4 font-mono text-xs tabular-nums text-slate-700">
                        {formatClockOnly(alt.estimatedArrival)}
                      </td>
                      <td className="py-2.5 pr-4 font-mono text-xs font-semibold tabular-nums text-slate-800">
                        {alt.waitingMinutes} min
                      </td>
                      <td className="py-2.5 text-xs text-slate-500">{alt.availabilityNote}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </>
        ) : (
          <p className="mt-4 text-sm text-slate-500">
            No sample alternatives configured for {journey.transferStation} → {journey.destination}. Try Delhi → Jaipur,
            Delhi → Agra, or Delhi → Lucknow.
          </p>
        )}
      </section>

      {history && history.updates.length > 0 ? (
        <section className="rounded-xl border border-slate-200 bg-white p-6 shadow-xs">
          <h2 className="text-base font-semibold text-slate-900">Recent risk evaluation history</h2>
          <ul className="mt-3 divide-y divide-slate-100 text-xs">
            {history.updates.slice(0, 6).map((item, idx) => (
              <li
                key={`${item.updateTimestamp}-${idx}`}
                className="flex flex-wrap items-center justify-between gap-2 py-2.5"
              >
                <div className="flex flex-wrap items-center gap-3">
                  <span className="font-mono tabular-nums text-slate-500">{formatTime(item.updateTimestamp)}</span>
                  <span className="font-semibold text-slate-900">{item.riskStatus}</span>
                  <span className="text-slate-600">{item.source}</span>
                </div>
                <div className="font-mono tabular-nums text-slate-700">
                  Delay {item.reportedDelayMinutes ?? '—'}m · Margin {item.remainingBufferMinutes ?? '—'}m
                  {item.simulation ? ' · Simulation' : ''}
                </div>
              </li>
            ))}
          </ul>
        </section>
      ) : null}

      {passData ? <PassModal data={passData} onClose={() => setPassData(null)} /> : null}
    </main>
  );
}
