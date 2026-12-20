import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { AlertCircle, AlertOctagon, CheckCircle2, CloudOff, Search, ShieldAlert } from 'lucide-react';
import { Alert, AlertDescription } from '../components/ui/alert';
import { Badge } from '../components/ui/badge';
import { Button } from '../components/ui/button';
import { Card, CardContent } from '../components/ui/card';
import { Input } from '../components/ui/input';
import { Label } from '../components/ui/label';
import { Separator } from '../components/ui/separator';
import { Skeleton } from '../components/ui/skeleton';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import { useVerifyPass } from '../hooks/useVerifyPass';
import { formatTime } from '../lib/format';
import type { VerificationStatus } from '../types/api';

function statusHeading(status: VerificationStatus): string {
  switch (status) {
    case 'VERIFIED_BY_LATE_PASS':
      return 'Record verified by Late Pass';
    case 'INTEGRITY_CHECK_FAILED':
      return 'Integrity check failed';
    case 'SOURCE_UNAVAILABLE':
      return 'Source temporarily unavailable';
    case 'INVALID':
      return 'Invalid or unknown pass';
  }
}

function StatusIcon({ status }: { status: VerificationStatus }) {
  switch (status) {
    case 'VERIFIED_BY_LATE_PASS':
      return <CheckCircle2 className="mt-0.5 h-6 w-6 shrink-0 text-teal-700" aria-hidden="true" />;
    case 'INTEGRITY_CHECK_FAILED':
      return <AlertOctagon className="mt-0.5 h-6 w-6 shrink-0 text-rose-700" aria-hidden="true" />;
    case 'SOURCE_UNAVAILABLE':
      return <CloudOff className="mt-0.5 h-6 w-6 shrink-0 text-amber-700" aria-hidden="true" />;
    case 'INVALID':
      return <ShieldAlert className="mt-0.5 h-6 w-6 shrink-0 text-amber-700" aria-hidden="true" />;
  }
}

export function VerifyPage() {
  const { passId } = useParams<{ passId?: string }>();
  const navigate = useNavigate();
  const [lookupId, setLookupId] = useState(passId ?? '');
  const { result, loading, error } = useVerifyPass(passId);

  useDocumentTitle(passId ? `Verify ${passId} · Late Pass` : 'Verify Late Pass Record · Late Pass');

  function handleLookup(e: React.FormEvent) {
    e.preventDefault();
    const cleaned = lookupId.trim().replace(/^lp-/i, 'LP-').toLowerCase().replace(/^lp-/, 'LP-');
    if (cleaned) {
      navigate(`/verify/${encodeURIComponent(cleaned)}`);
    }
  }

  return (
    <main id="main-content" className="mx-auto max-w-2xl px-4 py-8 sm:px-6">
      <h1 className="text-balance text-2xl font-bold tracking-tight text-foreground">Verify a Late Pass</h1>
      <p className="mt-1 text-sm text-muted-foreground">
        Confirm that a pass ID exists in Late Pass and has not been altered.
      </p>

      <form onSubmit={handleLookup} className="mt-5 flex flex-col gap-2 sm:flex-row">
        <Label htmlFor="pass-id-input" className="sr-only">
          Late Pass ID
        </Label>
        <Input
          id="pass-id-input"
          name="passId"
          autoComplete="off"
          spellCheck={false}
          value={lookupId}
          onChange={(e) => setLookupId(e.target.value)}
          placeholder="Enter Pass ID (e.g. LP-8f3a91c2…)…"
          className="flex-1 font-mono"
        />
        <Button type="submit" disabled={loading}>
          <Search className="h-4 w-4" aria-hidden="true" />
          Verify
        </Button>
      </form>

      {loading ? (
        <Card className="mt-6" aria-busy="true">
          <CardContent className="space-y-3 p-6">
            <Skeleton className="h-6 w-56" />
            <Skeleton className="h-4 w-full" />
            <Separator />
            <Skeleton className="h-4 w-3/4" />
            <Skeleton className="h-4 w-2/3" />
          </CardContent>
        </Card>
      ) : null}

      {error ? (
        <Alert variant="destructive" className="mt-6">
          <AlertCircle className="h-4 w-4" aria-hidden="true" />
          <AlertDescription className="text-sm">{error}</AlertDescription>
        </Alert>
      ) : null}

      {!passId && !loading ? (
        <Card className="mt-6">
          <CardContent className="p-5 text-sm text-muted-foreground">
            Scan the QR code on a Late Pass or paste a Pass ID above.
          </CardContent>
        </Card>
      ) : null}

      {result && !loading ? (
        <Card aria-live="polite" className="mt-6">
          <CardContent className="p-6">
            <div className="flex items-start gap-3">
              <StatusIcon status={result.verificationStatus} />
              <div>
                <h2 className="text-lg font-semibold text-foreground">{statusHeading(result.verificationStatus)}</h2>
                <p className="mt-1 text-sm text-muted-foreground">{result.message}</p>
                <div className="mt-2.5 flex flex-wrap gap-2">
                  {result.simulation ? <Badge variant="fog">Simulated data</Badge> : null}
                  {result.thirdPartySource ? <Badge variant="secondary">Third-party source</Badge> : null}
                </div>
              </div>
            </div>

            {result.pass ? (
              <>
                <Separator className="my-5" />
                <dl className="space-y-2.5 text-sm">
                  <div className="flex justify-between gap-4">
                    <dt className="text-muted-foreground">Pass ID</dt>
                    <dd className="font-mono font-medium text-foreground">{result.pass.passId}</dd>
                  </div>
                  <div className="flex justify-between gap-4">
                    <dt className="text-muted-foreground">Route</dt>
                    <dd className="text-right font-medium text-foreground">
                      {result.pass.origin} → {result.pass.transferStation} → {result.pass.destination}
                    </dd>
                  </div>
                  <div className="flex justify-between gap-4">
                    <dt className="text-muted-foreground">First service</dt>
                    <dd className="font-mono text-foreground">{result.pass.serviceNumber}</dd>
                  </div>
                  <div className="flex justify-between gap-4">
                    <dt className="text-muted-foreground">Reported delay</dt>
                    <dd className="font-mono font-semibold tabular-nums text-rose-700">
                      {result.pass.reportedDelayMinutes} min
                    </dd>
                  </div>
                  <div className="flex justify-between gap-4">
                    <dt className="text-muted-foreground">Data source</dt>
                    <dd className="text-right text-foreground">
                      {result.pass.source} ({result.pass.sourceType})
                    </dd>
                  </div>
                  <div className="flex justify-between gap-4">
                    <dt className="text-muted-foreground">Generated at</dt>
                    <dd className="font-mono text-xs tabular-nums text-muted-foreground">
                      {formatTime(result.pass.generatedAt)}
                    </dd>
                  </div>
                </dl>
              </>
            ) : null}

            <Alert variant="warning" className="mt-5">
              <AlertCircle className="h-4 w-4" aria-hidden="true" />
              <AlertDescription>{result.disclaimer}</AlertDescription>
            </Alert>

            <p className="mt-3 font-mono text-[11px] tabular-nums text-muted-foreground">
              Checked at {formatTime(result.checkedAt)}
            </p>
          </CardContent>
        </Card>
      ) : null}

      <div className="mt-6">
        <Button asChild variant="link" className="px-0">
          <Link to="/">Plan a connecting journey</Link>
        </Button>
      </div>
    </main>
  );
}

export default VerifyPage;
