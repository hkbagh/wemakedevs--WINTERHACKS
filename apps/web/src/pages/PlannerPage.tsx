import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { ArrowRight, Sparkles } from 'lucide-react';
import { ApiClientError, createJourney } from '../lib/api';
import type { TransportType } from '../types/api';

function defaultDateInputs() {
  return {
    origin: 'Sambalpur',
    transferStation: 'Delhi',
    destination: 'Jaipur',
    firstType: 'TRAIN' as TransportType,
    firstNumber: '12014',
    scheduledArrival: '2026-12-20T10:00',
    secondType: 'BUS' as TransportType,
    secondNumber: 'RSRTC-110',
    scheduledDeparture: '2026-12-20T11:00',
    transferTimeMinutes: 15,
  };
}

export function PlannerPage() {
  const navigate = useNavigate();
  const [form, setForm] = useState(defaultDateInputs);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function submitJourney(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      const created = await createJourney({
        origin: form.origin,
        transferStation: form.transferStation,
        destination: form.destination,
        firstLeg: {
          serviceType: form.firstType,
          serviceNumber: form.firstNumber,
          scheduledArrival: `${form.scheduledArrival}:00+05:30`,
        },
        connectingLeg: {
          serviceType: form.secondType,
          serviceNumber: form.secondNumber,
          scheduledDeparture: `${form.scheduledDeparture}:00+05:30`,
        },
        transferTimeMinutes: Number(form.transferTimeMinutes),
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

  function loadDemoScenario() {
    setForm(defaultDateInputs());
    setError(null);
  }

  return (
    <main className="mx-auto max-w-5xl px-4 py-8 sm:px-6">
      <section className="mb-8 grid gap-6 border-b border-slate-200 pb-8 lg:grid-cols-[1.2fr_0.8fr] lg:items-end">
        <div>
          <h1 className="text-3xl font-bold tracking-tight text-slate-900 sm:text-4xl">
            Know if winter fog threatens your connecting train or bus.
          </h1>
          <p className="mt-3 max-w-2xl text-base leading-relaxed text-slate-600">
            Enter a two-leg connecting journey to calculate your real transfer margin, inspect weather and delay
            attribution, compare next departures, and issue a QR-verifiable Late Pass report.
          </p>
        </div>

        <div className="rounded-xl border border-slate-200 bg-white p-4">
          <p className="text-xs font-semibold text-slate-500">Demo preset</p>
          <p className="mt-1 font-medium text-slate-900">Sambalpur → Delhi → Jaipur</p>
          <p className="mt-0.5 text-xs text-slate-600">
            10:00 arrival · 11:00 bus departure · 15 min transfer · Train 12014
          </p>
          <button
            type="button"
            onClick={loadDemoScenario}
            className="mt-3 inline-flex items-center gap-1.5 rounded-md border border-slate-300 bg-slate-50 px-3 py-1.5 text-xs font-semibold text-slate-800 hover:bg-slate-100"
          >
            <Sparkles className="h-3.5 w-3.5" aria-hidden="true" />
            Reset to demo values
          </button>
        </div>
      </section>

      <form onSubmit={submitJourney} className="rounded-xl border border-slate-200 bg-white p-6 shadow-xs">
        <div className="grid gap-5 sm:grid-cols-3">
          <div>
            <label htmlFor="origin" className="block text-sm font-medium text-slate-700">
              Origin city or station
            </label>
            <input
              id="origin"
              required
              value={form.origin}
              onChange={(e) => setForm({ ...form, origin: e.target.value })}
              className="mt-1.5 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm text-slate-900 focus:border-slate-900 focus:outline-none"
            />
          </div>

          <div>
            <label htmlFor="transferStation" className="block text-sm font-medium text-slate-700">
              Transfer hub
            </label>
            <input
              id="transferStation"
              required
              value={form.transferStation}
              onChange={(e) => setForm({ ...form, transferStation: e.target.value })}
              className="mt-1.5 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm text-slate-900 focus:border-slate-900 focus:outline-none"
            />
          </div>

          <div>
            <label htmlFor="destination" className="block text-sm font-medium text-slate-700">
              Final destination
            </label>
            <input
              id="destination"
              required
              value={form.destination}
              onChange={(e) => setForm({ ...form, destination: e.target.value })}
              className="mt-1.5 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm text-slate-900 focus:border-slate-900 focus:outline-none"
            />
          </div>
        </div>

        <div className="mt-6 grid gap-6 border-t border-slate-100 pt-6 md:grid-cols-2">
          <fieldset className="space-y-4 rounded-lg border border-slate-200 bg-slate-50/70 p-4">
            <legend className="px-1.5 text-sm font-semibold text-slate-900">First service (arriving at transfer)</legend>
            <div className="grid gap-3 sm:grid-cols-2">
              <div>
                <label htmlFor="firstType" className="block text-xs font-medium text-slate-600">
                  Mode
                </label>
                <select
                  id="firstType"
                  value={form.firstType}
                  onChange={(e) => setForm({ ...form, firstType: e.target.value as TransportType })}
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
                >
                  <option value="TRAIN">Train</option>
                  <option value="BUS">Bus</option>
                </select>
              </div>
              <div>
                <label htmlFor="firstNumber" className="block text-xs font-medium text-slate-600">
                  Train / Bus number
                </label>
                <input
                  id="firstNumber"
                  required
                  value={form.firstNumber}
                  onChange={(e) => setForm({ ...form, firstNumber: e.target.value })}
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 font-mono text-sm"
                />
              </div>
            </div>
            <div>
              <label htmlFor="scheduledArrival" className="block text-xs font-medium text-slate-600">
                Scheduled arrival at transfer station (IST)
              </label>
              <input
                id="scheduledArrival"
                type="datetime-local"
                required
                value={form.scheduledArrival}
                onChange={(e) => setForm({ ...form, scheduledArrival: e.target.value })}
                className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 font-mono text-sm"
              />
            </div>
          </fieldset>

          <fieldset className="space-y-4 rounded-lg border border-slate-200 bg-slate-50/70 p-4">
            <legend className="px-1.5 text-sm font-semibold text-slate-900">Connecting service (departing transfer)</legend>
            <div className="grid gap-3 sm:grid-cols-2">
              <div>
                <label htmlFor="secondType" className="block text-xs font-medium text-slate-600">
                  Mode
                </label>
                <select
                  id="secondType"
                  value={form.secondType}
                  onChange={(e) => setForm({ ...form, secondType: e.target.value as TransportType })}
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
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
                  value={form.secondNumber}
                  onChange={(e) => setForm({ ...form, secondNumber: e.target.value })}
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 font-mono text-sm"
                />
              </div>
            </div>
            <div className="grid gap-3 sm:grid-cols-[1fr_140px]">
              <div>
                <label htmlFor="scheduledDeparture" className="block text-xs font-medium text-slate-600">
                  Scheduled departure (IST)
                </label>
                <input
                  id="scheduledDeparture"
                  type="datetime-local"
                  required
                  value={form.scheduledDeparture}
                  onChange={(e) => setForm({ ...form, scheduledDeparture: e.target.value })}
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 font-mono text-sm"
                />
              </div>
              <div>
                <label htmlFor="transferTimeMinutes" className="block text-xs font-medium text-slate-600">
                  Transfer (min)
                </label>
                <input
                  id="transferTimeMinutes"
                  type="number"
                  min={0}
                  max={360}
                  required
                  value={form.transferTimeMinutes}
                  onChange={(e) => setForm({ ...form, transferTimeMinutes: Number(e.target.value) })}
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 font-mono text-sm"
                />
              </div>
            </div>
          </fieldset>
        </div>

        {error ? (
          <div role="alert" className="mt-5 rounded-lg border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-800">
            {error}
          </div>
        ) : null}

        <div className="mt-6 flex flex-wrap items-center justify-between gap-4">
          <p className="text-xs text-slate-500">
            Sample train datasets and Open-Meteo model forecasts are labelled explicitly on the dashboard.
          </p>
          <button
            type="submit"
            disabled={submitting}
            className="inline-flex items-center gap-2 rounded-lg bg-slate-900 px-5 py-2.5 text-sm font-semibold text-white hover:bg-slate-800 disabled:opacity-60"
          >
            {submitting ? 'Calculating risk...' : 'Check connection risk'}
            <ArrowRight className="h-4 w-4" aria-hidden="true" />
          </button>
        </div>
      </form>
    </main>
  );
}
