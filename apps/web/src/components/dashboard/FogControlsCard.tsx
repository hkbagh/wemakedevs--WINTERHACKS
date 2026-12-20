import { CloudFog, Volume2, VolumeX } from 'lucide-react';
import { Button } from '../ui/button';
import { Card, CardContent } from '../ui/card';

export interface FogPreset {
  label: string;
  delayMinutes: number;
  visibilityMeters: number;
}

export const FOG_PRESETS: FogPreset[] = [
  { label: 'Light (+25m)', delayMinutes: 25, visibilityMeters: 300 },
  { label: 'Dense (+75m)', delayMinutes: 75, visibilityMeters: 45 },
  { label: 'Severe (+110m)', delayMinutes: 110, visibilityMeters: 15 },
];

interface FogControlsCardProps {
  simulation: boolean;
  activeVisibility: number | null;
  activeDelay: number | null;
  busy: boolean;
  soundEnabled: boolean;
  onToggleSound: () => void;
  onTurnOff: () => void;
  onSelectPreset: (preset: FogPreset) => void;
}

export function FogControlsCard({
  simulation,
  activeVisibility,
  activeDelay,
  busy,
  soundEnabled,
  onToggleSound,
  onTurnOff,
  onSelectPreset,
}: FogControlsCardProps) {
  return (
    <Card className="bg-card/80">
      <CardContent className="flex flex-wrap items-center justify-between gap-3 py-3">
        <div className="flex items-center gap-2 text-xs text-muted-foreground">
          <CloudFog className="h-4 w-4 text-indigo-700" aria-hidden="true" />
          <span className="font-semibold text-foreground">Fog demo:</span>
          <span>Test how delays impact your connection</span>
        </div>

        <div className="flex flex-wrap items-center gap-1.5">
          <Button
            type="button"
            variant={!simulation ? 'default' : 'outline'}
            size="sm"
            disabled={busy || !simulation}
            aria-pressed={!simulation}
            onClick={onTurnOff}
          >
            Live / Off
          </Button>
          {FOG_PRESETS.map((preset) => {
            const isActive =
              simulation &&
              activeVisibility === preset.visibilityMeters &&
              activeDelay === preset.delayMinutes;
            return (
              <Button
                key={preset.label}
                type="button"
                variant={isActive ? 'fog' : 'outline'}
                size="sm"
                disabled={busy}
                aria-pressed={isActive}
                onClick={() => onSelectPreset(preset)}
              >
                {preset.label}
              </Button>
            );
          })}
          <Button
            type="button"
            variant="ghost"
            size="icon"
            className="h-8 w-8"
            onClick={onToggleSound}
            aria-pressed={soundEnabled}
            aria-label={soundEnabled ? 'Mute alert chime' : 'Enable alert chime'}
            title={soundEnabled ? 'Alert chime on' : 'Alert chime muted'}
          >
            {soundEnabled ? <Volume2 className="h-4 w-4" aria-hidden="true" /> : <VolumeX className="h-4 w-4" aria-hidden="true" />}
          </Button>
        </div>
      </CardContent>
    </Card>
  );
}
