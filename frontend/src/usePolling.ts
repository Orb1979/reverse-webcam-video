import { useEffect, useState } from 'react';
import { ApiError } from './api';

const REFRESH_MS = 2000;

/**
 * Loads data and keeps refreshing it until it is settled. The functions passed in must be stable,
 * or every render would start over.
 */
export function usePolling<T>(load: () => Promise<T>, failure: string, isSettled: (data: T) => boolean) {
  const [data, setData] = useState<T | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [reloads, setReloads] = useState(0);

  useEffect(() => {
    let abandoned = false;
    let timer: ReturnType<typeof setTimeout>;

    // The next request is scheduled only after an answer, so slow answers never pile up.
    async function refresh() {
      try {
        const latest = await load();
        if (abandoned) return;
        setData(latest);
        setError(null);
        if (isSettled(latest)) return;
      } catch (cause) {
        if (abandoned) return;
        setError(cause instanceof ApiError ? cause.message : failure);
      }
      timer = setTimeout(refresh, REFRESH_MS);
    }

    refresh();
    return () => {
      abandoned = true;
      clearTimeout(timer);
    };
  }, [load, failure, isSettled, reloads]);

  /** Refreshes at once, discarding any answer still on its way, which may be out of date. */
  const reload = () => setReloads((count) => count + 1);

  return { data, error, reload };
}
