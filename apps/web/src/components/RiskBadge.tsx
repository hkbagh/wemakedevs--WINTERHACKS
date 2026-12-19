import type { RiskStatus } from '../types/api';
import { riskBadgeClasses, riskLabel } from '../lib/format';

interface RiskBadgeProps {
  status: RiskStatus;
  simulation?: boolean;
}

export function RiskBadge({ status, simulation }: RiskBadgeProps) {
  return (
    <div className="flex flex-wrap items-center gap-2">
      <span
        className={`inline-flex items-center gap-1.5 rounded-md border px-2.5 py-1 text-xs font-semibold ${riskBadgeClasses(status)}`}
      >
        <span className="h-2 w-2 rounded-full bg-current" aria-hidden="true" />
        {riskLabel(status)}
      </span>
      {simulation ? (
        <span className="inline-flex items-center rounded-md border border-indigo-200 bg-indigo-50 px-2.5 py-1 text-xs font-semibold text-indigo-800">
          Simulation active
        </span>
      ) : null}
    </div>
  );
}
