import { useState } from 'react';
import { ApiError, listJobs, stopJob } from './api';
import { usePolling } from './usePolling';

/** New Jobs can appear at any time, so the list is never settled. */
const never = () => false;

export function useJobs() {
  const { data, error, reload } = usePolling(listJobs, 'The Jobs could not be loaded.', never);
  // Ids stay here once their Job is gone, so a row not yet refreshed away cannot be stopped twice.
  const [stopping, setStopping] = useState<readonly string[]>([]);
  const [notice, setNotice] = useState<string | null>(null);
  const [stopError, setStopError] = useState<string | null>(null);

  async function stop(videoId: string) {
    setStopping((current) => [...current, videoId]);
    setNotice(null);
    setStopError(null);
    try {
      await stopJob(videoId);
    } catch (cause) {
      if (cause instanceof ApiError && cause.status === 404) {
        setNotice(`The Job for Video ${videoId} had already finished, so there was nothing to stop.`);
      } else {
        // The Job may still be running, so offer to Stop it again.
        setStopping((current) => current.filter((other) => other !== videoId));
        setStopError(cause instanceof ApiError ? cause.message : 'The Job could not be stopped.');
      }
    } finally {
      reload();
    }
  }

  return { jobs: data, error, stopping, notice, stopError, stop };
}
