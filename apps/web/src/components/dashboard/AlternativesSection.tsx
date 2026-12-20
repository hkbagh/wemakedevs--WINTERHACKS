import { formatClockOnly, formatTime } from '../../lib/format';
import type { AlternativesResponse, JourneyHistoryResponse, RiskStatus } from '../../types/api';
import { Badge } from '../ui/badge';
import { Card, CardContent } from '../ui/card';
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '../ui/table';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '../ui/tabs';

interface AlternativesSectionProps {
  transferStation: string;
  destination: string;
  riskStatus: RiskStatus;
  alternatives: AlternativesResponse | null;
  history: JourneyHistoryResponse | null;
}

export function AlternativesSection({
  transferStation,
  destination,
  riskStatus,
  alternatives,
  history,
}: AlternativesSectionProps) {
  const showRecommended = riskStatus === 'HIGH_RISK' || riskStatus === 'MISSED';

  return (
    <Card id="alternatives-section" className="scroll-mt-20">
      <CardContent className="pt-6">
        <Tabs defaultValue="alternatives">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <TabsList>
              <TabsTrigger value="alternatives">
                Next trains &amp; buses ({alternatives?.alternatives.length ?? 0})
              </TabsTrigger>
              <TabsTrigger value="history">Check history ({history?.updates.length ?? 0})</TabsTrigger>
            </TabsList>

            {showRecommended ? <Badge variant="danger">Backup options recommended</Badge> : null}
          </div>

          <TabsContent value="alternatives">
            <div className="mb-3">
              <h2 className="text-base font-semibold text-foreground">
                Options from {transferStation} to {destination}
              </h2>
              <p className="text-xs text-muted-foreground">
                {alternatives?.source} · Reference schedules only (seat availability not guaranteed).
              </p>
            </div>

            {alternatives && alternatives.alternatives.length > 0 ? (
              <>
                <div className="space-y-2.5 md:hidden">
                  {alternatives.alternatives.map((alt) => (
                    <div key={alt.id} className="rounded-lg border border-border bg-secondary/35 p-3.5 text-sm">
                      <div className="flex items-center justify-between gap-2">
                        <span className="font-semibold text-foreground">{alt.serviceName}</span>
                        <Badge variant="outline" className="font-mono">
                          Wait {alt.waitingMinutes}m
                        </Badge>
                      </div>
                      <p className="mt-1 font-mono text-xs text-muted-foreground">
                        {alt.transportType} {alt.serviceNumber} · {formatClockOnly(alt.departureTime)} →{' '}
                        {formatClockOnly(alt.estimatedArrival)}
                      </p>
                      <p className="mt-1 text-xs text-muted-foreground">{alt.availabilityNote}</p>
                    </div>
                  ))}
                </div>

                <div className="hidden md:block">
                  <Table>
                    <TableHeader>
                      <TableRow>
                        <TableHead>Service</TableHead>
                        <TableHead>Departs</TableHead>
                        <TableHead>Arrives</TableHead>
                        <TableHead>Wait</TableHead>
                        <TableHead>Note</TableHead>
                      </TableRow>
                    </TableHeader>
                    <TableBody>
                      {alternatives.alternatives.map((alt) => (
                        <TableRow key={alt.id}>
                          <TableCell>
                            <span className="font-medium text-foreground">{alt.serviceName}</span>
                            <span className="ml-2 font-mono text-xs text-muted-foreground">
                              {alt.transportType} {alt.serviceNumber}
                            </span>
                          </TableCell>
                          <TableCell className="font-mono text-xs tabular-nums text-foreground">
                            {formatClockOnly(alt.departureTime)}
                          </TableCell>
                          <TableCell className="font-mono text-xs tabular-nums text-muted-foreground">
                            {formatClockOnly(alt.estimatedArrival)}
                          </TableCell>
                          <TableCell className="font-mono text-xs font-semibold tabular-nums text-foreground">
                            {alt.waitingMinutes} min
                          </TableCell>
                          <TableCell className="text-xs text-muted-foreground">{alt.availabilityNote}</TableCell>
                        </TableRow>
                      ))}
                    </TableBody>
                  </Table>
                </div>
              </>
            ) : (
              <p className="text-sm text-muted-foreground">
                No sample alternatives listed for {transferStation} → {destination}.
              </p>
            )}
          </TabsContent>

          <TabsContent value="history">
            {history && history.updates.length > 0 ? (
              <ul className="divide-y divide-border text-xs">
                {history.updates.slice(0, 8).map((item, idx) => (
                  <li
                    key={`${item.updateTimestamp}-${idx}`}
                    className="flex flex-wrap items-center justify-between gap-2 py-2.5"
                  >
                    <div className="flex flex-wrap items-center gap-3">
                      <span className="font-mono tabular-nums text-muted-foreground">
                        {formatTime(item.updateTimestamp)}
                      </span>
                      <Badge variant="outline" className="font-mono text-[11px]">
                        {item.riskStatus}
                      </Badge>
                      <span className="text-muted-foreground">{item.source}</span>
                    </div>
                    <div className="font-mono tabular-nums text-foreground">
                      Delay {item.reportedDelayMinutes ?? '—'}m · Margin {item.remainingBufferMinutes ?? '—'}m
                      {item.simulation ? ' · Sim' : ''}
                    </div>
                  </li>
                ))}
              </ul>
            ) : (
              <p className="text-sm text-muted-foreground">No checks recorded yet.</p>
            )}
          </TabsContent>
        </Tabs>
      </CardContent>
    </Card>
  );
}
