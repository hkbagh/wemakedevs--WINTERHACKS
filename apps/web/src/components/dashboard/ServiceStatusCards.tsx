import { CloudFog, TrainFront } from 'lucide-react';
import { formatTime } from '../../lib/format';
import type { TrainStatusResponse, WeatherResponse } from '../../types/api';
import { Badge } from '../ui/badge';
import { Card, CardContent, CardHeader, CardTitle } from '../ui/card';

interface ServiceStatusCardsProps {
  train: TrainStatusResponse;
  weather: WeatherResponse;
}

export function ServiceStatusCards({ train, weather }: ServiceStatusCardsProps) {
  return (
    <div className="space-y-4">
      <Card>
        <CardHeader className="pb-2">
          <div className="flex items-center justify-between gap-2">
            <div className="flex items-center gap-2">
              <TrainFront className="h-4 w-4 text-muted-foreground" aria-hidden="true" />
              <CardTitle className="text-sm">Arriving service</CardTitle>
            </div>
            <Badge variant={train.sourceType === 'LIVE' ? 'safe' : train.simulation ? 'fog' : 'secondary'}>
              {train.sourceType === 'LIVE' ? 'Live update' : train.simulation ? 'Demo fog' : 'Sample schedule'}
            </Badge>
          </div>
        </CardHeader>
        <CardContent>
          <p className="font-semibold text-foreground">{train.serviceName}</p>
          <p className="mt-1 text-xs text-muted-foreground">{train.reason}</p>
          <p className="mt-3 font-mono text-[11px] text-muted-foreground">
            {train.source} · {formatTime(train.sourceUpdatedAt)}
          </p>
        </CardContent>
      </Card>

      <Card>
        <CardHeader className="pb-2">
          <div className="flex items-center justify-between gap-2">
            <div className="flex items-center gap-2">
              <CloudFog className="h-4 w-4 text-muted-foreground" aria-hidden="true" />
              <CardTitle className="text-sm">Transfer visibility</CardTitle>
            </div>
            {weather.simulation ? <Badge variant="fog">SIMULATED</Badge> : null}
          </div>
        </CardHeader>
        <CardContent>
          <div className="flex items-baseline gap-3">
            <span className="font-mono text-2xl font-semibold tabular-nums text-foreground">
              {weather.visibilityMeters !== null ? `${weather.visibilityMeters} m` : 'Unavailable'}
            </span>
            {weather.temperatureC !== null ? (
              <span className="font-mono text-sm tabular-nums text-muted-foreground">{weather.temperatureC} °C</span>
            ) : null}
            {weather.relativeHumidityPct !== null ? (
              <span className="font-mono text-xs tabular-nums text-muted-foreground">
                {weather.relativeHumidityPct}% RH
              </span>
            ) : null}
          </div>
          <p className="mt-2 font-mono text-[11px] text-muted-foreground">
            {weather.source} · {formatTime(weather.sourceUpdatedAt)}
          </p>
        </CardContent>
      </Card>
    </div>
  );
}
