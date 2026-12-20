import { formatClockOnly } from '../lib/format';
import type { RiskResponse } from '../types/api';

interface ConnectionTimelineProps {
  risk: RiskResponse;
}

export function ConnectionTimeline({ risk }: ConnectionTimelineProps) {
  const isUnknown = risk.expectedArrival === null || risk.expectedDelayMinutes === null;
  const scheduledArr = new Date(risk.scheduledArrival).getTime();
  const connectingDep = new Date(risk.connectingDeparture).getTime();
  const expectedArr = risk.expectedArrival ? new Date(risk.expectedArrival).getTime() : scheduledArr;
  const effectiveWalk = risk.effectiveTransferMinutes || risk.transferTimeMinutes;
  const transferMs = effectiveWalk * 60_000;
  const readyToBoard = expectedArr + transferMs;
  const totalEstimatedDelay =
    risk.expectedDelayMinutes === null
      ? 0
      : Math.max(0, risk.expectedDelayMinutes) + (risk.weatherDelayMinutes ?? 0) + (risk.stalenessBufferMinutes ?? 0);
  const netMargin = risk.effectiveRemainingBufferMinutes ?? risk.remainingBufferMinutes;

  const spanStart = scheduledArr;
  const spanEnd = Math.max(connectingDep, readyToBoard, scheduledArr + 60_000);
  const totalSpan = Math.max(1, spanEnd - spanStart);

  const pct = (time: number) => Math.max(0, Math.min(100, ((time - spanStart) / totalSpan) * 100));

  const delayEndPct = pct(expectedArr);
  const transferEndPct = pct(readyToBoard);
  const transferWidthPct = Math.max(0, Math.min(100 - delayEndPct, Math.max(2, transferEndPct - delayEndPct)));
  const departurePct = pct(connectingDep);
  const isOverrun = !isUnknown && readyToBoard > connectingDep;

  return (
    <div className="mt-5 rounded-lg border border-border bg-secondary/45 p-4">
      <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-muted-foreground">
        <span className="font-semibold text-foreground">Transfer window timeline</span>
        <span className="font-mono tabular-nums">
          Transfer: {effectiveWalk} min · Net margin:{' '}
          <strong className={isUnknown ? 'text-muted-foreground' : isOverrun ? 'text-rose-700' : 'text-teal-700'}>
            {netMargin !== null ? `${netMargin} min` : 'Unknown'}
          </strong>
        </span>
      </div>

      <div className="relative mt-3 h-7 w-full overflow-hidden rounded-md border border-border bg-card">
        {isUnknown ? (
          <div className="flex h-full w-full items-center justify-center bg-secondary/70 font-mono text-[11px] text-muted-foreground">
            Live arrival estimate unavailable
          </div>
        ) : (
          <>
            {delayEndPct > 0 ? (
              <div
                style={{ width: `${delayEndPct}%` }}
                className="absolute inset-y-0 left-0 bg-amber-300/80 transition-[width] duration-300"
                title={`Delay: ${Math.max(0, risk.expectedDelayMinutes ?? 0)} min`}
              />
            ) : null}

            <div
              style={{
                left: `${delayEndPct}%`,
                width: `${transferWidthPct}%`,
              }}
              className={`absolute inset-y-0 transition-all duration-300 ${
                isOverrun ? 'bg-rose-500/80' : 'bg-teal-600/85'
              }`}
              title={`Transfer walk: ${risk.transferTimeMinutes} min`}
            />

            <div
              style={{ left: `${departurePct}%` }}
              className="absolute inset-y-0 w-0.5 -translate-x-1/2 bg-slate-900"
              title={`Connecting departure: ${formatClockOnly(risk.connectingDeparture)}`}
            />
          </>
        )}
      </div>

      <div className="mt-2 flex flex-wrap items-center justify-between gap-2 font-mono text-[11px] tabular-nums text-muted-foreground">
        <span>Sched. arrival {formatClockOnly(risk.scheduledArrival)}</span>
        <span>
          {isUnknown
            ? 'Expected: Unknown'
            : `Expected ${formatClockOnly(risk.expectedArrival)} (${
                totalEstimatedDelay > 0
                  ? `+${totalEstimatedDelay}m`
                  : (risk.expectedDelayMinutes ?? 0) < 0
                    ? `${Math.abs(risk.expectedDelayMinutes ?? 0)}m early`
                    : 'on time'
              })`}
        </span>
        <span className="font-semibold text-foreground">
          Next departs {formatClockOnly(risk.connectingDeparture)}
        </span>
      </div>
    </div>
  );
}
