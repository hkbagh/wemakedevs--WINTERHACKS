import { formatClockOnly } from '../lib/format';
import type { RiskResponse } from '../types/api';

interface ConnectionTimelineProps {
  risk: RiskResponse;
}

export function ConnectionTimeline({ risk }: ConnectionTimelineProps) {
  const scheduledArr = new Date(risk.scheduledArrival).getTime();
  const connectingDep = new Date(risk.connectingDeparture).getTime();
  const expectedArr = risk.expectedArrival ? new Date(risk.expectedArrival).getTime() : scheduledArr;
  const transferMs = risk.transferTimeMinutes * 60_000;
  const readyToBoard = expectedArr + transferMs;

  const spanStart = scheduledArr;
  const spanEnd = Math.max(connectingDep, readyToBoard, scheduledArr + 60_000);
  const totalSpan = Math.max(1, spanEnd - spanStart);

  const pct = (time: number) => Math.max(0, Math.min(100, ((time - spanStart) / totalSpan) * 100));

  const delayEndPct = pct(expectedArr);
  const transferEndPct = pct(readyToBoard);
  const departurePct = pct(connectingDep);
  const isOverrun = readyToBoard > connectingDep;

  return (
    <div className="mt-5 rounded-lg border border-slate-200 bg-slate-50/80 p-4">
      <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-slate-600">
        <span className="font-semibold text-slate-800">Transfer window timeline</span>
        <span className="font-mono tabular-nums">
          Transfer walk: {risk.transferTimeMinutes} min · Margin:{' '}
          <strong className={isOverrun ? 'text-rose-700' : 'text-teal-700'}>
            {risk.remainingBufferMinutes !== null ? `${risk.remainingBufferMinutes} min` : 'Unknown'}
          </strong>
        </span>
      </div>

      <div className="relative mt-3 h-7 w-full overflow-hidden rounded-md border border-slate-200 bg-white">
        {delayEndPct > 0 ? (
          <div
            style={{ width: `${delayEndPct}%` }}
            className="absolute inset-y-0 left-0 bg-amber-300/80 transition-[width] duration-300"
            title={`Delay: ${risk.expectedDelayMinutes ?? 0} min`}
          />
        ) : null}

        <div
          style={{
            left: `${delayEndPct}%`,
            width: `${Math.max(2, transferEndPct - delayEndPct)}%`,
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
      </div>

      <div className="mt-2 flex flex-wrap items-center justify-between gap-2 font-mono text-[11px] tabular-nums text-slate-600">
        <span>Sched. arrival {formatClockOnly(risk.scheduledArrival)}</span>
        <span>
          Expected {formatClockOnly(risk.expectedArrival)} (+{risk.expectedDelayMinutes ?? 0}m)
        </span>
        <span className="font-semibold text-slate-900">
          Next departs {formatClockOnly(risk.connectingDeparture)}
        </span>
      </div>
    </div>
  );
}
