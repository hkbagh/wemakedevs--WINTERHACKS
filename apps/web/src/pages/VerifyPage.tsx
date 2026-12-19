import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { AlertOctagon, CheckCircle2, Search, ShieldAlert } from 'lucide-react';
import { verifyLatePass } from '../lib/api';
import { formatTime } from '../lib/format';
import type { VerifyPassResponse } from '../types/api';

export function VerifyPage() {
  const { passId } = useParams<{ passId?: string }>();
  const navigate = useNavigate();
  const [lookupId, setLookupId] = useState(passId ?? '');
  const [result, setResult] = useState<VerifyPassResponse | null>(null);
  const [loading, setLoading] = useState(Boolean(passId));
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!passId) {
      setResult(null);
      setError(null);
      setLoading(false);
      return;
    }
    setLookupId(passId);
    setLoading(true);
    setError(null);
    verifyLatePass(passId)
      .then((res) => setResult(res))
      .catch((err) => setError(err instanceof Error ? err.message : 'Unable to reach verification service.'))
      .finally(() => setLoading(false));
  }, [passId]);

  function handleLookup(e: React.FormEvent) {
    e.preventDefault();
    const cleaned = lookupId.trim();
    if (cleaned) {
      navigate(`/verify/${encodeURIComponent(cleaned)}`);
    }
  }

  return (
    <main id="main-content" className="mx-auto max-w-2xl px-4 py-8 sm:px-6">
      <h1 className="text-balance text-2xl font-bold tracking-tight text-slate-900">Verify Late Pass Record</h1>
      <p className="mt-1 text-sm text-slate-600">
        Checks whether a Late Pass ID exists in Late Pass records and passes its HMAC integrity verification.
      </p>

      <form onSubmit={handleLookup} className="mt-5 flex flex-col gap-2 sm:flex-row">
        <label htmlFor="pass-id-input" className="sr-only">
          Late Pass ID
        </label>
        <input
          id="pass-id-input"
          name="passId"
          autoComplete="off"
          spellCheck={false}
          value={lookupId}
          onChange={(e) => setLookupId(e.target.value)}
          placeholder="Enter Pass ID (e.g. LP-8f3a91c2…)…"
          className="flex-1 rounded-lg border border-slate-300 bg-white px-3.5 py-2 font-mono text-sm focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-slate-900"
        />
        <button
          type="submit"
          className="inline-flex items-center justify-center gap-1.5 rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-800 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-slate-900"
        >
          <Search className="h-4 w-4" aria-hidden="true" />
          Verify
        </button>
      </form>

      {loading ? <p className="mt-6 text-sm text-slate-500">Checking stored Late Pass record…</p> : null}

      {error ? (
        <div role="alert" className="mt-6 rounded-xl border border-rose-200 bg-rose-50 p-4 text-sm text-rose-800">
          {error}
        </div>
      ) : null}

      {!passId && !loading ? (
        <div className="mt-6 rounded-xl border border-slate-200 bg-white p-5 text-sm text-slate-600">
          Scan a Late Pass QR code with a phone camera or paste a Pass ID above to verify its stored record.
        </div>
      ) : null}

      {result && !loading ? (
        <section aria-live="polite" className="mt-6 rounded-xl border border-slate-200 bg-white p-6 shadow-xs">
          <div className="flex items-start gap-3">
            {result.verificationStatus === 'VERIFIED_BY_LATE_PASS' ? (
              <CheckCircle2 className="mt-0.5 h-6 w-6 shrink-0 text-teal-700" aria-hidden="true" />
            ) : result.verificationStatus === 'INTEGRITY_CHECK_FAILED' ? (
              <AlertOctagon className="mt-0.5 h-6 w-6 shrink-0 text-rose-700" aria-hidden="true" />
            ) : (
              <ShieldAlert className="mt-0.5 h-6 w-6 shrink-0 text-amber-700" aria-hidden="true" />
            )}

            <div>
              <h2 className="text-lg font-semibold text-slate-900">
                {result.verificationStatus === 'VERIFIED_BY_LATE_PASS'
                  ? 'Record verified by Late Pass'
                  : result.verificationStatus === 'INTEGRITY_CHECK_FAILED'
                    ? 'Integrity check failed'
                    : 'Invalid or unknown pass'}
              </h2>
              <p className="mt-1 text-sm text-slate-700">{result.message}</p>
              <div className="mt-2.5 flex flex-wrap gap-2">
                {result.simulation ? (
                  <span className="rounded bg-indigo-50 px-2 py-0.5 text-xs font-semibold text-indigo-800">
                    Simulated data
                  </span>
                ) : null}
                {result.thirdPartySource ? (
                  <span className="rounded bg-slate-100 px-2 py-0.5 text-xs font-semibold text-slate-700">
                    Third-party source
                  </span>
                ) : null}
              </div>
            </div>
          </div>

          {result.pass ? (
            <dl className="mt-5 space-y-2 border-t border-slate-100 pt-4 text-sm">
              <div className="flex justify-between gap-4">
                <dt className="text-slate-500">Pass ID</dt>
                <dd className="font-mono font-medium text-slate-900">{result.pass.passId}</dd>
              </div>
              <div className="flex justify-between gap-4">
                <dt className="text-slate-500">Route</dt>
                <dd className="text-right font-medium text-slate-900">
                  {result.pass.origin} → {result.pass.transferStation} → {result.pass.destination}
                </dd>
              </div>
              <div className="flex justify-between gap-4">
                <dt className="text-slate-500">First service</dt>
                <dd className="font-mono text-slate-900">{result.pass.serviceNumber}</dd>
              </div>
              <div className="flex justify-between gap-4">
                <dt className="text-slate-500">Reported delay</dt>
                <dd className="font-mono font-semibold tabular-nums text-rose-700">
                  {result.pass.reportedDelayMinutes} min
                </dd>
              </div>
              <div className="flex justify-between gap-4">
                <dt className="text-slate-500">Data source</dt>
                <dd className="text-right text-slate-800">
                  {result.pass.source} ({result.pass.sourceType})
                </dd>
              </div>
              <div className="flex justify-between gap-4">
                <dt className="text-slate-500">Generated at</dt>
                <dd className="font-mono text-xs tabular-nums text-slate-700">{formatTime(result.pass.generatedAt)}</dd>
              </div>
            </dl>
          ) : null}

          <div className="mt-5 rounded-lg border border-amber-200 bg-amber-50 px-4 py-3 text-xs leading-relaxed text-amber-950">
            {result.disclaimer}
          </div>

          <p className="mt-3 font-mono text-[11px] tabular-nums text-slate-400">
            Checked at {formatTime(result.checkedAt)}
          </p>
        </section>
      ) : null}

      <div className="mt-6">
        <Link
          to="/"
          className="rounded text-sm font-medium text-slate-700 underline underline-offset-2 hover:text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-slate-900"
        >
          Plan a connecting journey
        </Link>
      </div>
    </main>
  );
}
