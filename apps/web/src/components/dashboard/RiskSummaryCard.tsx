import { RefreshCw } from 'lucide-react';
import type { RiskResponse, RiskStatus } from '../../types/api';
import { ConnectionTimeline } from '../ConnectionTimeline';
import { RiskBadge } from '../RiskBadge';
import { Badge } from '../ui/badge';
import { Button } from '../ui/button';
import { Card, CardContent } from '../ui/card';
import { Separator } from '../ui/separator';

interface RiskSummaryCardProps {
  risk: RiskResponse;
  refreshing: boolean;
  onRefresh: () => void;
}

function verdictHeadline(status: RiskStatus): string {
  switch (status) {
    case 'SAFE':
      return 'You should make your connection';
    case 'WARNING':
      return 'Tight transfer — watch for delays';
    case 'HIGH_RISK':
      return 'High risk of missing your connection';
    case 'MISSED':
      return 'Connection likely missed';
    case 'UNKNOWN':
      return 'Waiting for reliable delay data';
  }
}

function customerGuidance(status: RiskStatus): string {
  switch (status) {
    case 'SAFE':
      return 'Your buffer looks comfortable. Still aim to reach the platform a few minutes early.';
    case 'WARNING':
      return 'Your margin is tight. Keep an eye on updates and review backup options below.';
    case 'HIGH_RISK':
      return 'You are likely to miss this transfer. Check next trains & buses below or save a Late Pass.';
    case 'MISSED':
      return 'Current estimates arrive after departure. Pick an alternative below and generate a Late Pass.';
    case 'UNKNOWN':
      return 'Live status is unavailable or outdated. Verify directly with the operator before travelling.';
  }
}

function confidenceLabel(score: number): string {
  if (score >= 80) return `High confidence · ${score}%`;
  if (score >= 55) return `Medium confidence · ${score}%`;
  return `Low confidence · ${score}%`;
}

function riskBandLabel(score: number): string {
  if (score >= 65) return `High · ${score}/100`;
  if (score >= 35) return `Moderate · ${score}/100`;
  return `Low · ${score}/100`;
}

export function RiskSummaryCard({ risk, refreshing, onRefresh }: RiskSummaryCardProps) {
  const atRisk = risk.status === 'HIGH_RISK' || risk.status === 'MISSED' || risk.status === 'WARNING';
  const netMargin = risk.effectiveRemainingBufferMinutes ?? risk.remainingBufferMinutes;
  const totalEstimatedDelay =
    risk.expectedDelayMinutes === null
      ? null
      : Math.max(0, risk.expectedDelayMinutes) + (risk.weatherDelayMinutes ?? 0) + (risk.stalenessBufferMinutes ?? 0);

  return (
    <Card>
      <CardContent className="pt-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex flex-wrap items-center gap-2">
            <RiskBadge status={risk.status} simulation={risk.simulation} />
            {risk.dataFreshness !== 'FRESH' ? (
              <Badge variant={risk.dataFreshness === 'AGING' ? 'warning' : 'secondary'} className="font-mono text-[10px]">
                {risk.dataFreshness}
              </Badge>
            ) : null}
            <Badge variant="outline" className="font-mono text-[10px]">
              {confidenceLabel(risk.confidencePercent)}
            </Badge>
          </div>
          <div className="flex items-center gap-3">
            {atRisk ? (
              <a
                href="#alternatives-section"
                className="text-xs font-semibold text-rose-700 underline underline-offset-2 hover:text-rose-900"
              >
                See next options
              </a>
            ) : null}
            <Button type="button" variant="ghost" size="sm" disabled={refreshing} onClick={onRefresh}>
              <RefreshCw className={`h-3.5 w-3.5 ${refreshing ? 'animate-spin' : ''}`} aria-hidden="true" />
              {refreshing ? 'Refreshing…' : 'Refresh'}
            </Button>
          </div>
        </div>

        <h2 className="mt-3 text-xl font-bold tracking-tight text-foreground">{verdictHeadline(risk.status)}</h2>
        <p className="mt-1 text-sm font-medium text-foreground/85">{customerGuidance(risk.status)}</p>
        <p className="mt-1 text-xs leading-relaxed text-muted-foreground">{risk.explanation}</p>

        <ConnectionTimeline risk={risk} />

        <Separator className="my-5" />

        <div className="grid grid-cols-2 gap-4 sm:grid-cols-4">
          <div>
            <p className="text-xs text-muted-foreground">Transfer time needed</p>
            <p className="mt-0.5 font-mono text-lg font-semibold tabular-nums text-foreground">
              {risk.effectiveTransferMinutes || risk.transferTimeMinutes} min
            </p>
          </div>
          <div>
            <p className="text-xs text-muted-foreground">Total expected delay</p>
            <p className="mt-0.5 font-mono text-lg font-semibold tabular-nums text-foreground">
              {totalEstimatedDelay === null
                ? '—'
                : risk.expectedDelayMinutes !== null && risk.expectedDelayMinutes < 0 && totalEstimatedDelay === 0
                  ? '0 min (early)'
                  : `${totalEstimatedDelay} min`}
            </p>
          </div>
          <div>
            <p className="text-xs text-muted-foreground">Time to spare</p>
            <p
              className={`mt-0.5 font-mono text-lg font-semibold tabular-nums ${
                netMargin === null ? 'text-muted-foreground' : netMargin < 10 ? 'text-rose-700' : 'text-teal-700'
              }`}
            >
              {netMargin === null
                ? 'Unknown'
                : netMargin >= 0
                  ? `${netMargin} min spare`
                  : `${Math.abs(netMargin)} min short`}
            </p>
          </div>
          <div>
            <p className="text-xs text-muted-foreground">Risk level</p>
            <p className="mt-0.5 font-mono text-base font-semibold tabular-nums text-foreground">
              {riskBandLabel(risk.riskScore)}
            </p>
          </div>
        </div>

        {risk.factors && risk.factors.length > 0 ? (
          <div className="mt-5 rounded-lg border border-border bg-secondary/35 p-3.5">
            <p className="mb-2 text-xs font-semibold text-foreground">Factors considered</p>
            <ul className="space-y-1.5 text-xs">
              {risk.factors.map((factor, idx) => (
                <li key={`${factor.name}-${idx}`} className="flex flex-wrap items-center justify-between gap-2">
                  <div className="min-w-0">
                    <span className="font-medium text-foreground">{factor.name}:</span>{' '}
                    <span className="text-muted-foreground">{factor.detail}</span>
                  </div>
                  {factor.impactMinutes > 0 ? (
                    <Badge
                      variant={factor.severity === 'HIGH' ? 'danger' : factor.severity === 'MEDIUM' ? 'warning' : 'outline'}
                      className="shrink-0 font-mono text-[10px]"
                    >
                      +{factor.impactMinutes}m
                    </Badge>
                  ) : null}
                </li>
              ))}
            </ul>
          </div>
        ) : null}
      </CardContent>
    </Card>
  );
}
