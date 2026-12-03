import { useState } from 'react';
import type { Video } from './api';
import { useVideos } from './useVideos';

export function VideosPage() {
  const { videos, error } = useVideos();
  const [onlyReversed, setOnlyReversed] = useState(false);
  // Filtered here rather than by the API, so unfinished Videos keep refreshing while hidden.
  const shown = videos?.filter((video) => !onlyReversed || video.state === 'COMPLETED');

  return (
    <>
      <h1>Videos</h1>
      <label>
        <input type="checkbox" checked={onlyReversed} onChange={(event) => setOnlyReversed(event.target.checked)} />
        Only Reversed Videos
      </label>
      {error && <p role="alert">{error}</p>}
      {!videos && !error && <p>Loading…</p>}
      {shown?.length === 0 && <p>{onlyReversed ? 'No Reversed Videos yet.' : 'No Videos yet.'}</p>}
      <ul className="videos">
        {shown?.map((video) => (
          <VideoItem key={video.id} video={video} />
        ))}
      </ul>
    </>
  );
}

function VideoItem({ video: { id, state, reversedUrl } }: { video: Video }) {
  return (
    <li aria-label={`Video ${id}`}>
      <code>{id}</code> <strong>{state}</strong>
      {reversedUrl && <video src={reversedUrl} aria-label={`Reversed Video ${id}`} controls preload="metadata" />}
      {state === 'FAILED' && <p>The Reversal failed. Record a new Take to try again.</p>}
      {state === 'CANCELLED' && <p>This Video was stopped, so there is no Reversed Video.</p>}
    </li>
  );
}
