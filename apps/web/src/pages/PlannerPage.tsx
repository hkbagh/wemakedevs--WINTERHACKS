import { useMemo, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ArrowRight, Clock, History, Sparkles } from 'lucide-react';
import { ApiClientError, createJourney } from '../lib/api';
import { riskBadgeClasses, riskLabel } from '../lib/format';
import { loadRecentJourneys } from '../lib/recentJourneys';
import type { TransportType } from '../types/api';

interface JourneyPreset {
  id: string;
  label: string;
  subtitle: string;
  origin: string;
  transferStation: string;
  destination: string;
  firstType: TransportType;
  firstNumber: string;
  scheduledArrival: string;
  secondType: TransportType;
  secondNumber: string;
  scheduledDeparture: string;
  transferTimeMinutes: number;
}

const PRESETS: JourneyPreset[] = [
  {
    id: 'delhi-jaipur',
    label: 'Sambalpur → Delhi → Jaipur',
    subtitle: 'Train 12014 · 60m gap · 15m transfer (Flagship demo)',
    origin: 'Sambalpur',
    transferStation: 'Delhi',
    destination: 'Jaipur',
    firstType: 'TRAIN',
    firstNumber: '12014',
    scheduledArrival: '2026-12-20T10:00',
    secondType: 'BUS',
    secondNumber: 'RSRTC-110',
    scheduledDeparture: '2026-12-20T11:00',
    transferTimeMinutes: 15,
  },
  {
    id: 'delhi-agra',
    label: 'Sambalpur → Delhi → Agra',
    subtitle: 'Train 12802 · 55m gap · 15m transfer',
    origin: 'Sambalpur',
    transferStation: 'Delhi',
    destination: 'Agra',
    firstType: 'TRAIN',
    firstNumber: '12802',
    scheduledArrival: '2026-12-20T10:15',
    secondType: 'TRAIN',
    secondNumber: '12002',
    scheduledDeparture: '2026-12-20T11:10',
    transferTimeMinutes: 15,
  },
  {
    id: 'delhi-lucknow',
    label: 'Kolkata → Delhi → Lucknow',
    subtitle: 'Train 12301 · 70m gap · 20m transfer',
    origin: 'Kolkata',
    transferStation: 'Delhi',
    destination: 'Lucknow',
    firstType: 'TRAIN',
    firstNumber: '12301',
    scheduledArrival: '2026-12-20T10:00',
    secondType: 'TRAIN',
    secondNumber: '12004',
    scheduledDeparture: '2026-12-20T11:10',
    transferTimeMinutes: 20,
  },
];

export function PlannerPage() {
  const navigate = useNavigate();
  const [form, setForm] = useState<JourneyPreset>(PRESETS[0]);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const recentJourneys = useMemo(() => loadRecentJourneys(), []);

  const marginPreview = useMemo(() => {
    const arr = new Date(`${form.scheduledArrival}:00+05:30`).getTime();
    const dep = new Date(`${form.scheduledDeparture}:00+05:30`).getTime();
    if (Number.isNaN(arr) || Number.isNaN(dep)) return null;
    const gapMinutes = Math.round((dep - arr) / 60_000);
    const usableMinutes = gapMinutes - Number(form.transferTimeMinutes || 0);
    return { gapMinutes, usableMinutes };
  }, [form.scheduledArrival, form.scheduledDeparture, form.transferTimeMinutes]);

  async function launchJourney(targetForm: JourneyPreset) {
    setError(null);
    setSubmitting(true);
    try {
      const created = await createJourney({
        origin: targetForm.origin,
        transferStation: targetForm.transferStation,
        destination: targetForm.destination,
        firstLeg: {
          serviceType: targetForm.firstType,
          serviceNumber: targetForm.firstNumber,
          scheduledArrival: `${targetForm.scheduledArrival}:00+05:30`,
        },
        connectingLeg: {
          serviceType: targetForm.secondType,
          serviceNumber: targetForm.secondNumber,
          scheduledDeparture: `${targetForm.scheduledDeparture}:00+05:30`,
        },
        transferTimeMinutes: Number(targetForm.transferTimeMinutes),
      });
      navigate(`/journey/${created.journeyId}`);
    } catch (err) {
      if (err instanceof ApiClientError) {
        const detailText = err.details.length > 0 ? ` (${err.details.join(', ')})` : '';
        setError(`${err.message}${detailText}`);
      } else {
        setError('Unable to reach the backend service. Ensure the API server is running.');
      }
    } finally {
      setSubmitting(false);
    }
  }

  function handleSubmit(e: React.FormEvent) {
    e.preventDefault();
    if (marginPreview && marginPreview.gapMinutes <= 0) {
      setError('Connecting departure must be later than the first service scheduled arrival.');
      return;
    }
    launchJourney(form);
  }

  return (
    <main id="main-content" className="mx-auto max-w-5xl px-4 py-8 sm:px-6">
      <section className="mb-8 grid gap-6 border-b border-slate-200 pb-8 lg:grid-cols-[1.25fr_0.75fr] lg:items-end">
        <div>
          <h1 className="text-balance text-3xl font-bold tracking-tight text-slate-900 sm:text-4xl">
            Catch missed connections before winter fog traps you at the transfer hub.
          </h1>
          <p className="mt-3 max-w-2xl text-base leading-relaxed text-slate-600">
            Enter a two-leg journey to compute real transfer margin, inspect Open-Meteo visibility and train status
            attribution, explore backup options, and generate a QR-verifiable Late Pass.
          </p>
        </div>

        <div className="rounded-xl border border-slate-200 bg-white p-4 shadow-xs">
          <div className="flex items-center justify-between gap-2">
            <span className="text-xs font-semibold text-slate-600">Quick demo launch</span>
            <Sparkles className="h-4 w-4 text-slate-500" aria-hidden="true" />
          </div>
          <p className="mt-1 font-semibold text-slate-900">Sambalpur → Delhi → Jaipur</p>
          <p className="mt-0.5 text-xs text-slate-600">10:00 train arrival · 11:00 bus departure · 15 min walk</p>
          <button
            type="button"
            disabled={submitting}
            onClick={() => launchJourney(PRESETS[0])}
            className="mt-3 inline-flex w-full items-center justify-center gap-2 rounded-lg bg-slate-900 px-3.5 py-2 text-xs font-semibold text-white hover:bg-slate-800 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-slate-900 disabled:opacity-60"
          >
            {submitting ? 'Launching demo…' : 'Open demo dashboard'}
            <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
          </button>
        </div>
      </section>

      <div className="mb-5 flex flex-wrap items-center gap-2">
        <span className="text-xs font-medium text-slate-500">Load route preset:</span>
        {PRESETS.map((preset) => {
          const active = form.id === preset.id;
          return (
            <button
              key={preset.id}
              type="button"
              onClick={() => {
                setForm(preset);
                setError(null);
              }}
              className={`rounded-lg border px-3 py-1.5 text-xs font-medium transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-slate-900 ${
                active
                  ? 'border-slate-900 bg-slate-900 text-white'
                  : 'border-slate-300 bg-white text-slate-700 hover:bg-slate-100'
              }`}
              title={preset.subtitle}
            >
              {preset.label}
            </button>
          );
        })}
      </div>

      <form onSubmit={handleSubmit} className="rounded-xl border border-slate-200 bg-white p-5 shadow-xs sm:p-6">
        <div className="grid gap-4 sm:grid-cols-3">
          <div>
            <label htmlFor="origin" className="block text-sm font-medium text-slate-700">
              Origin city or station
            </label>
            <input
              id="origin"
              name="origin"
              autoComplete="off"
              placeholder="e.g. Sambalpur…"
              required
              value={form.origin}
              onChange={(e) => setForm({ ...form, origin: e.target.value })}
              className="mt-1.5 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-slate-900"
            />
          </div>

          <div>
            <label htmlFor="transferStation" className="block text-sm font-medium text-slate-700">
              Transfer hub
            </label>
            <input
              id="transferStation"
              name="transferStation"
              autoComplete="off"
              placeholder="e.g. Delhi…"
              required
              value={form.transferStation}
              onChange={(e) => setForm({ ...form, transferStation: e.target.value })}
              className="mt-1.5 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-slate-900"
            />
          </div>

          <div>
            <label htmlFor="destination" className="block text-sm font-medium text-slate-700">
              Final destination
            </label>
            <input
              id="destination"
              name="destination"
              autoComplete="off"
              placeholder="e.g. Jaipur…"
              required
              value={form.destination}
              onChange={(e) => setForm({ ...form, destination: e.target.value })}
              className="mt-1.5 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-slate-900"
            />
          </div>
        </div>

        <div className="mt-6 grid gap-6 border-t border-slate-100 pt-6 md:grid-cols-2">
          <fieldset className="space-y-4 rounded-lg border border-slate-200 bg-slate-50/70 p-4">
            <legend className="px-1.5 text-sm font-semibold text-slate-900">
              First service (arriving at transfer)
            </legend>
            <div className="grid gap-3 sm:grid-cols-2">
              <div>
                <label htmlFor="firstType" className="block text-xs font-medium text-slate-600">
                  Mode
                </label>
                <select
                  id="firstType"
                  name="firstType"
                  value={form.firstType}
                  onChange={(e) => setForm({ ...form, firstType: e.target.value as TransportType })}
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-slate-900"
                >
                  <option value="TRAIN">Train</option>
                  <option value="BUS">Bus</option>
                </select>
              </div>
              <div>
                <label htmlFor="firstNumber" className="block text-xs font-medium text-slate-600">
                  Train / bus number
                </label>
                <input
                  id="firstNumber"
                  name="firstNumber"
                  autoComplete="off"
                  spellCheck={false}
                  placeholder="e.g. 12014…"
                  required
                  value={form.firstNumber}
                  onChange={(e) => setForm({ ...form, firstNumber: e.target.value })}
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 font-mono text-sm focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-slate-900"
                />
              </div>
            </div>
            <div>
              <label htmlFor="scheduledArrival" className="block text-xs font-medium text-slate-600">
                Scheduled arrival at transfer station (IST)
              </label>
              <input
                id="scheduledArrival"
                name="scheduledArrival"
                type="datetime-local"
                required
                value={form.scheduledArrival}
                onChange={(e) => setForm({ ...form, scheduledArrival: e.target.value })}
                className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 font-mono text-sm focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-slate-900"
              />
            </div>
          </fieldset>

          <fieldset className="space-y-4 rounded-lg border border-slate-200 bg-slate-50/70 p-4">
            <legend className="px-1.5 text-sm font-semibold text-slate-900">
              Connecting service (departing transfer)
            </legend>
            <div className="grid gap-3 sm:grid-cols-2">
              <div>
                <label htmlFor="secondType" className="block text-xs font-medium text-slate-600">
                  Mode
                </label>
                <select
                  id="secondType"
                  name="secondType"
                  value={form.secondType}
                  onChange={(e) => setForm({ ...form, secondType: e.target.value as TransportType })}
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-slate-900"
                >
                  <option value="BUS">Bus</option>
                  <option value="TRAIN">Train</option>
                </select>
              </div>
              <div>
                <label htmlFor="secondNumber" className="block text-xs font-medium text-slate-600">
                  Service number (optional)
                </label>
                <input
                  id="secondNumber"
                  name="secondNumber"
                  autoComplete="off"
                  spellCheck={false}
                  placeholder="e.g. RSRTC-110…"
                  value={form.secondNumber}
                  onChange={(e) => setForm({ ...form, secondNumber: e.target.value })}
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 font-mono text-sm focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-slate-900"
                />
              </div>
            </div>
            <div className="grid gap-3 sm:grid-cols-[1fr_145px]">
              <div>
                <label htmlFor="scheduledDeparture" className="block text-xs font-medium text-slate-600">
                  Scheduled departure (IST)
                </label>
                <input
                  id="scheduledDeparture"
                  name="scheduledDeparture"
                  type="datetime-local"
                  required
                  value={form.scheduledDeparture}
                  onChange={(e) => setForm({ ...form, scheduledDeparture: e.target.value })}
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 font-mono text-sm focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-slate-900"
                />
              </div>
              <div>
                <label htmlFor="transferTimeMinutes" className="block text-xs font-medium text-slate-600">
                  Transfer (min)
                </label>
                <input
                  id="transferTimeMinutes"
                  name="transferTimeMinutes"
                  type="number"
                  inputMode="numeric"
                  min={0}
                  max={360}
                  required
                  value={form.transferTimeMinutes}
                  onChange={(e) => setForm({ ...form, transferTimeMinutes: Number(e.target.value) })}
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 font-mono text-sm tabular-nums focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-slate-900"
                />
              </div>
            </div>
          </fieldset>
        </div>

        {marginPreview ? (
          <div className="mt-5 flex flex-wrap items-center justify-between gap-3 rounded-lg border border-slate-200 bg-slate-50 px-4 py-2.5 text-xs">
            <span className="inline-flex items-center gap-1.5 text-slate-600">
              <Clock className="h-3.5 w-3.5 text-slate-500" aria-hidden="true" />
              Scheduled connection gap:{' '}
              <strong className="font-mono tabular-nums text-slate-900">{marginPreview.gapMinutes} min</strong>
            </span>
            <span className="text-slate-600">
              Usable delay buffer before missing transfer:{' '}
              <strong
                className={`font-mono tabular-nums ${
                  marginPreview.usableMinutes <= 0 ? 'text-rose-700' : 'text-teal-700'
                }`}
              >
                {marginPreview.usableMinutes} min
              </strong>
            </span>
          </div>
        ) : null}

        {error ? (
          <div
            role="alert"
            aria-live="polite"
            className="mt-5 rounded-lg border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-800"
          >
            {error}
          </div>
        ) : null}

        <div className="mt-6 flex flex-wrap items-center justify-between gap-4">
          <p className="text-xs text-slate-500">
            Sample railway datasets and Open-Meteo model forecasts are always attributed on the dashboard.
          </p>
          <button
            type="submit"
            disabled={submitting}
            className="inline-flex items-center gap-2 rounded-lg bg-slate-900 px-5 py-2.5 text-sm font-semibold text-white hover:bg-slate-800 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-slate-900 disabled:opacity-60"
          >
            {submitting ? 'Calculating risk…' : 'Check connection risk'}
            <ArrowRight className="h-4 w-4" aria-hidden="true" />
          </button>
        </div>
      </form>

      {recentJourneys.length > 0 ? (
        <section className="mt-8 rounded-xl border border-slate-200 bg-white p-5">
          <div className="flex items-center gap-2">
            <History className="h-4 w-4 text-slate-500" aria-hidden="true" />
            <h2 className="text-sm font-semibold text-slate-900">Recent journeys checked on this browser</h2>
          </div>
          <div className="mt-3 grid gap-2.5 sm:grid-cols-2 lg:grid-cols-3">
            {recentJourneys.map((item) => (
              <Link
                key={item.journeyId}
                to={`/journey/${item.journeyId}`}
                className="flex items-center justify-between gap-3 rounded-lg border border-slate-200 bg-slate-50/70 px-3.5 py-2.5 text-sm transition-colors hover:border-slate-300 hover:bg-slate-100 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-slate-900"
              >
                <div className="min-w-0">
                  <p className="truncate font-medium text-slate-900">{item.route}</p>
                  <p className="font-mono text-xs text-slate-500">
                    {item.journeyId} · #{item.serviceNumber}
                  </p>
                </div>
                <span
                  className={`shrink-0 rounded border px-2 py-0.5 text-[11px] font-semibold ${riskBadgeClasses(item.status)}`}
                >
                  {riskLabel(item.status)}
                </span>
              </Link>
            ))}
          </div>
        </section>
      ) : null}
    </main>
  );
}
