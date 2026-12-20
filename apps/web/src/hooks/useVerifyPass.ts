import { useEffect, useState } from 'react';
import { verifyLatePass } from '../lib/api';
import type { VerifyPassResponse } from '../types/api';

export function useVerifyPass(passId: string | undefined) {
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

    const controller = new AbortController();
    setLoading(true);
    setError(null);

    verifyLatePass(passId, controller.signal)
      .then((res) => {
        if (!controller.signal.aborted) {
          setResult(res);
        }
      })
      .catch((err) => {
        if (err instanceof DOMException && err.name === 'AbortError') return;
        setError(err instanceof Error ? err.message : 'Unable to reach verification service.');
      })
      .finally(() => {
        if (!controller.signal.aborted) {
          setLoading(false);
        }
      });

    return () => controller.abort();
  }, [passId]);

  return { result, loading, error };
}
