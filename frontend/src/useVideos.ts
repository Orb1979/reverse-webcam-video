import { listVideos, type State, type Video } from './api';
import { usePolling } from './usePolling';

const TERMINAL: readonly State[] = ['COMPLETED', 'FAILED', 'CANCELLED'];

const allTerminal = (videos: Video[]) => videos.every((video) => TERMINAL.includes(video.state));

/** All Videos, refreshed for as long as any of them can still change. */
export function useVideos() {
  const { data, error } = usePolling(listVideos, 'The Videos could not be loaded.', allTerminal);
  return { videos: data, error };
}
