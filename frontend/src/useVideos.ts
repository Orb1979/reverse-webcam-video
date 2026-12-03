import { useEffect, useState } from 'react';
import { ApiError, listVideos, type State, type Video } from './api';

const REFRESH_MS = 2000;
const TERMINAL: readonly State[] = ['COMPLETED', 'FAILED', 'CANCELLED'];

/** All Videos, refreshed for as long as any of them can still change. */
export function useVideos() {
  const [videos, setVideos] = useState<Video[] | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let left = false;
    let timer: ReturnType<typeof setTimeout>;

    // The next request is scheduled only after an answer, so slow answers never pile up.
    async function refresh() {
      try {
        const latest = await listVideos();
        if (left) return;
        setVideos(latest);
        setError(null);
        if (latest.every((video) => TERMINAL.includes(video.state))) return;
      } catch (cause) {
        if (left) return;
        setError(cause instanceof ApiError ? cause.message : 'The Videos could not be loaded.');
      }
      timer = setTimeout(refresh, REFRESH_MS);
    }

    refresh();
    return () => {
      left = true;
      clearTimeout(timer);
    };
  }, []);

  return { videos, error };
}
