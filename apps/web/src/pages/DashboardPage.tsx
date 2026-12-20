import { lazy, Suspense } from 'react';
import { Link, useParams } from 'react-router-dom';
import { AlertCircle, ArrowLeft, CloudFog, FileCheck2 } from 'lucide-react';
import { PassModal } from '../components/PassModal';
import { AlternativesSection } from '../components/dashboard/AlternativesSection';
import { DashboardSkeleton } from '../components/dashboard/DashboardSkeleton';
import { FogControlsCard } from '../components/dashboard/FogControlsCard';
import { RiskSummaryCard } from '../components/dashboard/RiskSummaryCard';
import { ServiceStatusCards } from '../components/dashboard/ServiceStatusCards';
import { Alert, AlertDescription, AlertTitle } from '../components/ui/alert';
import { Button } from '../components/ui/button';
import { Skeleton } from '../components/ui/skeleton';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import { useJourneyDashboard } from '../hooks/useJourneyDashboard';

const RouteMapCard = lazy(() => import('../components/dashboard/RouteMapCard'));

export function DashboardPage() {
  const { id } = useParams<{ id: string }>();
  const {
    journey,
    risk,
    alternatives,
    history,
    routeMap,
    passData,
    setPassData,
    loading,
    refreshing,
    busySim,
    busyPass,
    soundEnabled,
    setSoundEnabled,
    announcement,
    error,
    refresh,
    toggleFog,
    issuePass,
  } = useJourneyDashboard(id);

  useDocumentTitle(
    journey
      ? `${journey.origin} → ${journey.transferStation} → ${journey.destination} · Late Pass`
      : 'Connection Status · Late Pass'
  );

  if (loading) {
    return <DashboardSkeleton />;
  }

  if (!journey?.firstLeg || !journey?.connectingLeg || !risk?.weather || !risk?.train) {
    return (
      <main id="main-content" className="mx-auto max-w-5xl px-4 py-12 sm:px-6">
        <Alert variant="destructive" className="p-6">
          <AlertCircle className="h-4 w-4" aria-hidden="true" />
          <AlertTitle>Journey not available</AlertTitle>
          <AlertDescription className="mt-1 text-sm">
            {error ?? 'Check the journey ID and try again.'}
          </AlertDescription>
          <div className="mt-4">
            <Button asChild variant="outline" size="sm">
              <Link to="/">
                <ArrowLeft className="h-4 w-4" aria-hidden="true" />
                Back to planner
              </Link>
            </Button>
          </div>
        </Alert>
      </main>
    );
  }

  return (
    <main id="main-content" className="mx-auto max-w-5xl space-y-5 px-4 py-8 sm:px-6">
      <div className="sr-only" aria-live="polite">
        {announcement}
      </div>

      <div className="flex flex-wrap items-center justify-between gap-4">
        <div className="min-w-0">
          <Link
            to="/"
            className="inline-flex items-center gap-1 rounded text-xs font-medium text-muted-foreground hover:text-foreground focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-ring"
          >
            <ArrowLeft className="h-3.5 w-3.5" aria-hidden="true" />
            New check
          </Link>
          <h1 className="mt-1 text-balance text-2xl font-bold tracking-tight text-foreground sm:text-3xl">
            {journey.origin} → {journey.transferStation} → {journey.destination}
          </h1>
          <p className="mt-0.5 font-mono text-xs text-muted-foreground">
            {journey.firstLeg.serviceType} {journey.firstLeg.serviceNumber} → {journey.connectingLeg.serviceType}{' '}
            {journey.connectingLeg.serviceNumber}
          </p>
        </div>

        <Button type="button" size="lg" disabled={busyPass} onClick={() => void issuePass()}>
          <FileCheck2 className="h-4 w-4" aria-hidden="true" />
          {busyPass ? 'Creating pass…' : 'Get Late Pass'}
        </Button>
      </div>

      {risk.simulation ? (
        <Alert variant="fog" className="relative overflow-hidden">
          <CloudFog className="h-4 w-4" aria-hidden="true" />
          <div className="fog-banner-mist pointer-events-none absolute inset-0 bg-gradient-to-r from-white/40 via-indigo-100/40 to-white/40" />
          <AlertDescription className="relative text-sm font-medium">
            Demo simulation active — visibility set to{' '}
            <span className="font-mono font-semibold">{risk.weather.visibilityMeters} m</span>. Switch back to Live /
            Off below to restore real data.
          </AlertDescription>
        </Alert>
      ) : null}

      {error ? (
        <Alert variant="destructive">
          <AlertCircle className="h-4 w-4" aria-hidden="true" />
          <AlertDescription className="text-sm">{error}</AlertDescription>
        </Alert>
      ) : null}

      <section className="grid gap-5 lg:grid-cols-[1.35fr_0.65fr]">
        <RiskSummaryCard risk={risk} refreshing={refreshing} onRefresh={refresh} />
        <ServiceStatusCards train={risk.train} weather={risk.weather} />
      </section>

      {routeMap ? (
        <Suspense fallback={<Skeleton className="h-72 w-full rounded-xl" />}>
          <RouteMapCard
            route={routeMap}
            riskStatus={risk.status}
            simulation={risk.simulation}
            visibilityMeters={risk.weather?.visibilityMeters ?? null}
          />
        </Suspense>
      ) : null}

      <FogControlsCard
        simulation={risk.simulation}
        activeVisibility={risk.weather.visibilityMeters}
        activeDelay={risk.expectedDelayMinutes}
        busy={busySim}
        soundEnabled={soundEnabled}
        onToggleSound={() => setSoundEnabled((prev) => !prev)}
        onTurnOff={() => void toggleFog(false)}
        onSelectPreset={(preset) => void toggleFog(true, preset.delayMinutes, preset.visibilityMeters)}
      />

      <AlternativesSection
        transferStation={journey.transferStation}
        destination={journey.destination}
        riskStatus={risk.status}
        alternatives={alternatives}
        history={history}
      />

      {passData ? <PassModal data={passData} onClose={() => setPassData(null)} /> : null}
    </main>
  );
}

export default DashboardPage;
