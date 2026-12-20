import { useEffect, useMemo, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { AlertCircle, ArrowLeftRight, ArrowRight, Clock, History, Route, Sparkles, Trash2 } from 'lucide-react';
import { LocationCombobox } from '../components/LocationCombobox';
import { Alert, AlertDescription } from '../components/ui/alert';
import { Badge, type BadgeProps } from '../components/ui/badge';
import { Button } from '../components/ui/button';
import { Card, CardContent, CardHeader, CardTitle } from '../components/ui/card';
import { Input } from '../components/ui/input';
import { Label } from '../components/ui/label';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '../components/ui/select';
import { Separator } from '../components/ui/separator';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import { ApiClientError, createJourney, resolveRouteMap } from '../lib/api';
import { riskLabel } from '../lib/format';
import { clearRecentJourneys, loadRecentJourneys } from '../lib/recentJourneys';
import type { RiskStatus, TransportType } from '../types/api';

interface JourneyPreset {
  id: string;
  label: string;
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

function todayIstDate(): string {
  const istNow = new Date(Date.now() + 330 * 60_000);
  return istNow.toISOString().slice(0, 10);
}

const DEFAULT_DATE = todayIstDate();

const PRESETS: JourneyPreset[] = [
  {
    id: 'delhi-jaipur',
    label: 'Sambalpur → Delhi → Jaipur',
    origin: 'Sambalpur',
    transferStation: 'Delhi',
    destination: 'Jaipur',
    firstType: 'TRAIN',
    firstNumber: '12014',
    scheduledArrival: `${DEFAULT_DATE}T10:00`,
    secondType: 'BUS',
    secondNumber: 'RSRTC-110',
    scheduledDeparture: `${DEFAULT_DATE}T11:00`,
    transferTimeMinutes: 15,
  },
  {
    id: 'delhi-agra',
    label: 'Sambalpur → Delhi → Agra',
    origin: 'Sambalpur',
    transferStation: 'Delhi',
    destination: 'Agra',
    firstType: 'TRAIN',
    firstNumber: '12802',
    scheduledArrival: `${DEFAULT_DATE}T10:15`,
    secondType: 'TRAIN',
    secondNumber: '12002',
    scheduledDeparture: `${DEFAULT_DATE}T11:10`,
    transferTimeMinutes: 15,
  },
  {
    id: 'delhi-lucknow',
    label: 'Kolkata → Delhi → Lucknow',
    origin: 'Kolkata',
    transferStation: 'Delhi',
    destination: 'Lucknow',
    firstType: 'TRAIN',
    firstNumber: '12301',
    scheduledArrival: `${DEFAULT_DATE}T10:00`,
    secondType: 'TRAIN',
    secondNumber: '12004',
    scheduledDeparture: `${DEFAULT_DATE}T11:10`,
    transferTimeMinutes: 20,
  },
];

function badgeVariantForStatus(status: RiskStatus): BadgeProps['variant'] {
  switch (status) {
    case 'SAFE':
      return 'safe';
    case 'WARNING':
      return 'warning';
    case 'HIGH_RISK':
    case 'MISSED':
      return 'danger';
    case 'UNKNOWN':
      return 'secondary';
  }
}

export function PlannerPage() {
  useDocumentTitle('Late Pass — Connection Risk Planner');
  const navigate = useNavigate();
  const [form, setForm] = useState<JourneyPreset>(PRESETS[0]);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [recentJourneys, setRecentJourneys] = useState(() => loadRecentJourneys());
  const [routeDistanceKm, setRouteDistanceKm] = useState<number | null>(null);

  useEffect(() => {
    const o = form.origin.trim();
    const t = form.transferStation.trim();
    const d = form.destination.trim();
    if (o.length < 2 || t.length < 2 || d.length < 2) {
      setRouteDistanceKm(null);
      return;
    }
    const controller = new AbortController();
    const timer = window.setTimeout(() => {
      resolveRouteMap(o, t, d, form.firstType, form.secondType, controller.signal)
        .then((res) => {
          if (!controller.signal.aborted) {
            setRouteDistanceKm(res.totalDistanceKm);
          }
        })
        .catch(() => {
          if (!controller.signal.aborted) setRouteDistanceKm(null);
        });
    }, 250);
    return () => {
      window.clearTimeout(timer);
      controller.abort();
    };
  }, [form.origin, form.transferStation, form.destination]);

  const marginPreview = useMemo(() => {
    const arr = new Date(`${form.scheduledArrival}:00+05:30`).getTime();
    const dep = new Date(`${form.scheduledDeparture}:00+05:30`).getTime();
    if (Number.isNaN(arr) || Number.isNaN(dep)) return null;
    const gapMinutes = Math.round((dep - arr) / 60_000);
    const walkMinutes = Number.isFinite(form.transferTimeMinutes) ? form.transferTimeMinutes : 0;
    return { gapMinutes, usableMinutes: gapMinutes - walkMinutes };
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
        transferTimeMinutes: Number.isFinite(targetForm.transferTimeMinutes) ? targetForm.transferTimeMinutes : 0,
      });
      if (!created?.journeyId || created.journeyId === 'undefined') {
        setError('Unable to create journey. Please try again.');
        return;
      }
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
    const o = form.origin.trim().toLowerCase();
    const t = form.transferStation.trim().toLowerCase();
    const d = form.destination.trim().toLowerCase();
    if (o && t && o === t) {
      setError('Origin and transfer hub cannot be the same location.');
      return;
    }
    if (t && d && t === d) {
      setError('Transfer hub and final destination cannot be the same location.');
      return;
    }
    if (marginPreview && marginPreview.gapMinutes <= 0) {
      setError('Connecting departure must be later than the arriving service.');
      return;
    }
    void launchJourney(form);
  }

  return (
    <main id="main-content" className="mx-auto max-w-4xl px-4 py-8 sm:px-6 sm:py-10">
      <div className="mb-6 flex flex-wrap items-end justify-between gap-4">
        <div className="max-w-xl">
          <h1 className="text-balance text-2xl font-bold tracking-tight text-foreground sm:text-3xl">
            Will you make your connection?
          </h1>
          <p className="mt-1.5 text-sm leading-relaxed text-muted-foreground">
            Check live delays and transfer weather in seconds, compare backup trains or buses, and download a QR Late Pass.
          </p>
          <div className="mt-3 flex flex-wrap items-center gap-2 text-xs text-muted-foreground">
            <span className="rounded-full bg-secondary px-2.5 py-0.5 font-medium text-foreground">1. Pick route &amp; times</span>
            <span aria-hidden="true">→</span>
            <span className="rounded-full bg-secondary px-2.5 py-0.5 font-medium text-foreground">2. Check risk &amp; map</span>
            <span aria-hidden="true">→</span>
            <span className="rounded-full bg-secondary px-2.5 py-0.5 font-medium text-foreground">3. Save QR pass</span>
          </div>
        </div>

        <Button
          type="button"
          variant="outline"
          disabled={submitting}
          onClick={() => void launchJourney(PRESETS[0])}
        >
          <Sparkles className="h-4 w-4 text-indigo-700" aria-hidden="true" />
          Try live demo
        </Button>
      </div>

      <Card>
        <form onSubmit={handleSubmit}>
          <CardContent className="space-y-6 pt-6">
            <div className="flex flex-wrap items-center gap-2">
              <span className="text-xs font-medium text-muted-foreground">Quick routes:</span>
              {PRESETS.map((preset) => {
                const active = form.id === preset.id;
                return (
                  <Button
                    key={preset.id}
                    type="button"
                    size="sm"
                    variant={active ? 'default' : 'secondary'}
                    onClick={() => {
                      setForm(preset);
                      setError(null);
                    }}
                  >
                    {preset.label}
                  </Button>
                );
              })}
            </div>

            <div className="grid gap-4 sm:grid-cols-[1fr_auto_1fr_1fr] sm:items-end">
              <div className="space-y-1.5">
                <Label htmlFor="origin">Starting from</Label>
                <LocationCombobox
                  id="origin"
                  name="origin"
                  placeholder="Sambalpur or SBP"
                  required
                  value={form.origin}
                  onChange={(val) => setForm({ ...form, origin: val })}
                />
              </div>

              <div className="flex justify-center sm:pb-0.5">
                <Button
                  type="button"
                  variant="ghost"
                  size="icon"
                  title="Swap start and destination"
                  aria-label="Swap starting point and destination"
                  onClick={() =>
                    setForm((prev) => ({
                      ...prev,
                      origin: prev.destination,
                      destination: prev.origin,
                    }))
                  }
                >
                  <ArrowLeftRight className="h-4 w-4 text-muted-foreground" aria-hidden="true" />
                </Button>
              </div>

              <div className="space-y-1.5">
                <Label htmlFor="transferStation">Change-over hub</Label>
                <LocationCombobox
                  id="transferStation"
                  name="transferStation"
                  placeholder="Delhi or NDLS"
                  required
                  value={form.transferStation}
                  onChange={(val) => setForm({ ...form, transferStation: val })}
                />
              </div>

              <div className="space-y-1.5">
                <Label htmlFor="destination">Going to</Label>
                <LocationCombobox
                  id="destination"
                  name="destination"
                  placeholder="Jaipur or JP"
                  required
                  value={form.destination}
                  onChange={(val) => setForm({ ...form, destination: val })}
                />
              </div>
            </div>

            <Separator />

            <div className="grid gap-5 md:grid-cols-2">
              <fieldset className="space-y-4 rounded-xl border border-border bg-secondary/35 p-4">
                <legend className="px-1.5 text-xs font-semibold uppercase tracking-wide text-muted-foreground">
                  1. Arriving service
                </legend>
                <div className="grid gap-3 sm:grid-cols-2">
                  <div className="space-y-1.5">
                    <Label htmlFor="firstType">Mode</Label>
                    <Select
                      value={form.firstType}
                      onValueChange={(value) => setForm({ ...form, firstType: value as TransportType })}
                    >
                      <SelectTrigger id="firstType" aria-label="Arriving service mode">
                        <SelectValue />
                      </SelectTrigger>
                      <SelectContent>
                        <SelectItem value="TRAIN">Train</SelectItem>
                        <SelectItem value="BUS">Bus</SelectItem>
                      </SelectContent>
                    </Select>
                  </div>
                  <div className="space-y-1.5">
                    <Label htmlFor="firstNumber">Train / bus #</Label>
                    <Input
                      id="firstNumber"
                      name="firstNumber"
                      autoComplete="off"
                      spellCheck={false}
                      placeholder="12014"
                      required
                      value={form.firstNumber}
                      onChange={(e) => setForm({ ...form, firstNumber: e.target.value })}
                      className="font-mono"
                    />
                  </div>
                </div>
                <div className="space-y-1.5">
                  <Label htmlFor="scheduledArrival">Arrival time (IST)</Label>
                  <Input
                    id="scheduledArrival"
                    name="scheduledArrival"
                    type="datetime-local"
                    required
                    value={form.scheduledArrival}
                    onChange={(e) => setForm({ ...form, scheduledArrival: e.target.value })}
                    className="font-mono"
                  />
                </div>
              </fieldset>

              <fieldset className="space-y-4 rounded-xl border border-border bg-secondary/35 p-4">
                <legend className="px-1.5 text-xs font-semibold uppercase tracking-wide text-muted-foreground">
                  2. Connecting service
                </legend>
                <div className="grid gap-3 sm:grid-cols-2">
                  <div className="space-y-1.5">
                    <Label htmlFor="secondType">Mode</Label>
                    <Select
                      value={form.secondType}
                      onValueChange={(value) => setForm({ ...form, secondType: value as TransportType })}
                    >
                      <SelectTrigger id="secondType" aria-label="Connecting service mode">
                        <SelectValue />
                      </SelectTrigger>
                      <SelectContent>
                        <SelectItem value="BUS">Bus</SelectItem>
                        <SelectItem value="TRAIN">Train</SelectItem>
                      </SelectContent>
                    </Select>
                  </div>
                  <div className="space-y-1.5">
                    <Label htmlFor="secondNumber">Number (optional)</Label>
                    <Input
                      id="secondNumber"
                      name="secondNumber"
                      autoComplete="off"
                      spellCheck={false}
                      placeholder="RSRTC-110"
                      value={form.secondNumber}
                      onChange={(e) => setForm({ ...form, secondNumber: e.target.value })}
                      className="font-mono"
                    />
                  </div>
                </div>
                <div className="grid gap-3 sm:grid-cols-[1fr_130px]">
                  <div className="space-y-1.5">
                    <Label htmlFor="scheduledDeparture">Departure time (IST)</Label>
                    <Input
                      id="scheduledDeparture"
                      name="scheduledDeparture"
                      type="datetime-local"
                      required
                      value={form.scheduledDeparture}
                      onChange={(e) => setForm({ ...form, scheduledDeparture: e.target.value })}
                      className="font-mono"
                    />
                  </div>
                  <div className="space-y-1.5">
                    <Label htmlFor="transferTimeMinutes">Transfer walk (min)</Label>
                    <Input
                      id="transferTimeMinutes"
                      name="transferTimeMinutes"
                      type="number"
                      inputMode="numeric"
                      min={0}
                      max={360}
                      required
                      value={form.transferTimeMinutes}
                      onChange={(e) =>
                        setForm({
                          ...form,
                          transferTimeMinutes: e.target.value === '' ? 0 : Number(e.target.value),
                        })
                      }
                      className="font-mono tabular-nums"
                    />
                  </div>
                </div>
              </fieldset>
            </div>

            {error ? (
              <Alert variant="destructive" aria-live="polite">
                <AlertCircle className="h-4 w-4" aria-hidden="true" />
                <AlertDescription className="text-sm">{error}</AlertDescription>
              </Alert>
            ) : null}

            <div className="flex flex-wrap items-center justify-between gap-4 rounded-xl border border-border bg-secondary/40 px-4 py-3">
              {marginPreview ? (
                <div className="flex flex-wrap items-center gap-4 text-xs text-muted-foreground">
                  <span className="inline-flex items-center gap-1.5">
                    <Clock className="h-3.5 w-3.5" aria-hidden="true" />
                    Layover <strong className="font-mono tabular-nums text-foreground">{marginPreview.gapMinutes}m</strong>
                  </span>
                  {marginPreview.gapMinutes <= 0 ? (
                    <span className="font-medium text-rose-700">Departure must be after arrival</span>
                  ) : (
                    <span>
                      Buffer{' '}
                      <strong
                        className={`font-mono tabular-nums ${
                          marginPreview.usableMinutes <= 0 ? 'text-rose-700' : 'text-teal-700'
                        }`}
                      >
                        {marginPreview.usableMinutes}m
                      </strong>
                    </span>
                  )}
                  {routeDistanceKm !== null ? (
                    <span className="inline-flex items-center gap-1">
                      <Route className="h-3.5 w-3.5" aria-hidden="true" />
                      <strong className="font-mono tabular-nums text-foreground">{routeDistanceKm} km</strong>
                    </span>
                  ) : null}
                </div>
              ) : (
                <span className="text-xs text-muted-foreground">Enter valid schedule times</span>
              )}

              <Button type="submit" size="lg" disabled={submitting}>
                {submitting ? 'Checking…' : 'Check my connection'}
                <ArrowRight className="h-4 w-4" aria-hidden="true" />
              </Button>
            </div>
          </CardContent>
        </form>
      </Card>

      {recentJourneys.length > 0 ? (
        <Card className="mt-6">
          <CardHeader className="flex flex-row items-center justify-between space-y-0 pb-3">
            <div className="flex items-center gap-2">
              <History className="h-4 w-4 text-muted-foreground" aria-hidden="true" />
              <CardTitle className="text-sm">Recent checks</CardTitle>
            </div>
            <Button
              type="button"
              variant="ghost"
              size="sm"
              onClick={() => {
                clearRecentJourneys();
                setRecentJourneys([]);
              }}
            >
              <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
              Clear
            </Button>
          </CardHeader>
          <CardContent>
            <div className="grid gap-2.5 sm:grid-cols-2 lg:grid-cols-3">
              {recentJourneys.map((item) => (
                <Link
                  key={item.journeyId}
                  to={`/journey/${item.journeyId}`}
                  className="flex items-center justify-between gap-3 rounded-lg border border-border bg-secondary/35 px-3.5 py-2.5 text-sm transition-colors hover:border-slate-300 hover:bg-secondary focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-ring"
                >
                  <div className="min-w-0">
                    <p className="truncate font-medium text-foreground">{item.route}</p>
                    <p className="font-mono text-xs text-muted-foreground">#{item.serviceNumber}</p>
                  </div>
                  <Badge variant={badgeVariantForStatus(item.status)} className="shrink-0">
                    {riskLabel(item.status)}
                  </Badge>
                </Link>
              ))}
            </div>
          </CardContent>
        </Card>
      ) : null}
    </main>
  );
}
