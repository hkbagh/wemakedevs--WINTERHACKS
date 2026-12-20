import type { RiskStatus } from '../types/api';
import { riskLabel } from '../lib/format';
import { Badge, type BadgeProps } from './ui/badge';

interface RiskBadgeProps {
  status: RiskStatus;
  simulation?: boolean;
}

function statusToVariant(status: RiskStatus): BadgeProps['variant'] {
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

export function RiskBadge({ status, simulation }: RiskBadgeProps) {
  return (
    <div className="flex flex-wrap items-center gap-2">
      <Badge variant={statusToVariant(status)} className="px-2.5 py-1">
        <span className="h-2 w-2 rounded-full bg-current" aria-hidden="true" />
        {riskLabel(status)}
      </Badge>
      {simulation ? (
        <Badge variant="fog" className="px-2.5 py-1">
          Simulation active
        </Badge>
      ) : null}
    </div>
  );
}
